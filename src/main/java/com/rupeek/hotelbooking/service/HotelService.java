package com.rupeek.hotelbooking.service;

import com.rupeek.hotelbooking.domain.HotelException;
import com.rupeek.hotelbooking.domain.HotelModels.*;
import com.rupeek.hotelbooking.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class HotelService {
    private final HotelRepository hotels;
    private final BookingRepository bookings;
    private final PaymentProcessor payments;
    private final CancellationPolicy cancellationPolicy;
    private final PricingStrategy pricingStrategy;
    private final Map<String, Object> inventoryLocks = new ConcurrentHashMap<>();
    private final Map<String, Object> paymentLocks = new ConcurrentHashMap<>();

    public HotelService(HotelRepository hotels, BookingRepository bookings, PaymentProcessor payments,
                        CancellationPolicy cancellationPolicy, PricingStrategy pricingStrategy) {
        this.hotels = hotels;
        this.bookings = bookings;
        this.payments = payments;
        this.cancellationPolicy = cancellationPolicy;
        this.pricingStrategy = pricingStrategy;
    }

    public OwnerGroup createOwner(String name) {
        OwnerGroup owner = new OwnerGroup(UUID.randomUUID().toString(), required(name, "owner name"), List.of());
        hotels.saveOwner(owner);
        return owner;
    }

    public Property addProperty(String ownerId, String name, Location location, int stars, Set<String> amenities, List<RoomType> rooms) {
        OwnerGroup owner = hotels.owner(ownerId)
                .orElseThrow(() -> notFound("Owner not found"));
        validateProperty(location, stars, rooms);

        Property p = new Property(
                UUID.randomUUID().toString(),
                ownerId,
                required(name, "property name"),
                location,
                stars,
                amenities == null ? Set.of() : Set.copyOf(amenities),
                List.copyOf(rooms));
        hotels.saveProperty(p);

        List<String> ids = new ArrayList<>(owner.propertyIds()); ids.add(p.id());
        hotels.saveOwner(new OwnerGroup(owner.id(), owner.name(), List.copyOf(ids)));
        return p;
    }

    public List<Property> search(String city, String locality, LocalDate in, LocalDate out, Integer guests, BigDecimal minPrice, BigDecimal maxPrice, Integer minStars, Set<String> amenities) {
        if ((in == null) != (out == null)) {
            throw bad("Both check-in and check-out are required");
        }
        if (in != null) {
            validateDates(in, out);
        }
        if (guests != null && guests < 1) {
            throw bad("Guests must be positive");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw bad("Minimum price cannot exceed maximum price");
        }

        return hotels.properties().stream()
                .filter(property -> matchesLocation(property, city, locality))
                .filter(property -> minStars == null || property.stars() >= minStars)
                .filter(property -> amenities == null || property.amenities().containsAll(amenities))
                .filter(property -> hasMatchingRoom(property, in, out, guests, minPrice, maxPrice))
                .toList();
    }

    @Transactional
    public Booking book(String propertyId, String roomTypeId, LocalDate in, LocalDate out, int guests) {
        validateDates(in, out);
        if (guests < 1) {
            throw bad("Guests must be positive");
        }

        Property property = hotels.property(propertyId)
                .orElseThrow(() -> notFound("Property not found"));
        RoomType room = property.roomTypes().stream()
                .filter(candidate -> candidate.id().equals(roomTypeId))
                .findFirst()
                .orElseThrow(() -> notFound("Room type not found"));
        if (guests > room.capacity()) {
            throw bad("Guest count exceeds room capacity");
        }

        String inventoryKey = propertyId + ":" + roomTypeId;
        if (bookings.supportsDatabaseInventoryLock()) {
            return createBookingIfAvailable(property, room, in, out, guests, propertyId, roomTypeId);
        }

        synchronized (inventoryLocks.computeIfAbsent(inventoryKey, ignored -> new Object())) {
            return createBookingIfAvailable(property, room, in, out, guests, propertyId, roomTypeId);
        }
    }

    private Booking createBookingIfAvailable(Property property, RoomType room, LocalDate in,
                                             LocalDate out, int guests, String propertyId,
                                             String roomTypeId) {
        if (!available(property, room, in, out)) {
            throw new HotelException(HttpStatus.CONFLICT, "No inventory available for requested dates");
        }

        BigDecimal amount = pricingStrategy.totalPrice(property, room, in, out);
        Booking booking = new Booking(
                UUID.randomUUID().toString(), propertyId, roomTypeId, in, out,
                guests, amount, BookingStatus.PENDING_PAYMENT, null, null);
        bookings.save(booking);
        return booking;
    }

    public Payment pay(String bookingId, String method, String idempotencyKey) {
        String key = required(idempotencyKey, "Idempotency-Key");
        synchronized (paymentLocks.computeIfAbsent(bookingId, ignored -> new Object())) {
            Booking booking = booking(bookingId);
            if (key.equals(booking.paymentIdempotencyKey())) {
                return booking.lastPayment();
            }
            if (booking.status() != BookingStatus.PENDING_PAYMENT && booking.status() != BookingStatus.PAYMENT_FAILED) {
                throw conflict("Booking cannot be paid in state " + booking.status());
            }

            Payment payment = payments.charge(booking.id(), booking.amount(), method);
            BookingStatus nextStatus = payment.successful()
                    ? BookingStatus.CONFIRMED
                    : BookingStatus.PAYMENT_FAILED;
            bookings.save(booking.withPayment(key, payment, nextStatus));
            return payment;
        }
    }

    public Map<String,Object> cancel(String bookingId) {
        Booking booking = booking(bookingId);
        if (booking.status() != BookingStatus.CONFIRMED
                && booking.status() != BookingStatus.PENDING_PAYMENT
                && booking.status() != BookingStatus.PAYMENT_FAILED) {
            throw conflict("Booking cannot be cancelled in state " + booking.status());
        }

        BigDecimal refund = booking.status() == BookingStatus.CONFIRMED
                ? cancellationPolicy.refundFor(booking)
                : BigDecimal.ZERO;
        Booking cancelled = booking.withStatus(BookingStatus.CANCELLED);
        bookings.save(cancelled);
        return Map.of("booking", cancelled, "refundAmount", refund);
    }

    public Booking booking(String id) {
        return bookings.find(id).orElseThrow(() -> notFound("Booking not found"));
    }

    public List<Booking> bookings() {
        return bookings.all();
    }

    private boolean available(Property p, RoomType r, LocalDate in, LocalDate out) {
        if (!bookings.hasCapacity(p.id(), r.id(), in, out, r.inventory())) {
            return false;
        }
        long occupiedRooms = bookings.all().stream()
                .filter(booking -> booking.propertyId().equals(p.id()))
                .filter(booking -> booking.roomTypeId().equals(r.id()))
                .filter(booking -> booking.status() != BookingStatus.CANCELLED)
                .filter(booking -> booking.checkIn().isBefore(out) && in.isBefore(booking.checkOut()))
                .count();
        return occupiedRooms < r.inventory();
    }

    private boolean hasMatchingRoom(Property property, LocalDate in, LocalDate out, Integer guests,
                                    BigDecimal minPrice, BigDecimal maxPrice) {
        return property.roomTypes().stream()
                .filter(room -> guests == null || room.capacity() >= guests)
                .filter(room -> minPrice == null || room.nightlyRate().compareTo(minPrice) >= 0)
                .filter(room -> maxPrice == null || room.nightlyRate().compareTo(maxPrice) <= 0)
                .anyMatch(room -> in == null || available(property, room, in, out));
    }

    private static boolean matchesLocation(Property property, String city, String locality) {
        boolean cityMatches = city == null || property.location().city().equalsIgnoreCase(city);
        boolean localityMatches = locality == null
                || (property.location().locality() != null
                    && property.location().locality().equalsIgnoreCase(locality));
        return cityMatches && localityMatches;
    }

    private static void validateProperty(Location location, int stars, List<RoomType> rooms) {
        if (location == null || location.city() == null || location.city().isBlank()) {
            throw bad("City is required");
        }
        if (stars < 1 || stars > 5 || rooms == null || rooms.isEmpty()) {
            throw bad("Property needs 1-5 stars and at least one room type");
        }
        for (RoomType room : rooms) {
            if (room.capacity() < 1 || room.inventory() < 1 || room.nightlyRate() == null
                    || room.nightlyRate().signum() < 0) {
                throw bad("Invalid room type");
            }
        }
    }

    private static void validateDates(LocalDate in, LocalDate out) {
        if (in == null || out == null || !in.isBefore(out) || in.isBefore(LocalDate.now())) {
            throw bad("Dates must be future dates with check-in before check-out");
        }
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) {
            throw bad(field + " is required");
        }
        return value.trim();
    }

    private static HotelException bad(String message) {
        return new HotelException(HttpStatus.BAD_REQUEST, message);
    }

    private static HotelException notFound(String message) {
        return new HotelException(HttpStatus.NOT_FOUND, message);
    }

    private static HotelException conflict(String message) {
        return new HotelException(HttpStatus.CONFLICT, message);
    }
}
