package com.rupeek.hotelbooking.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

public final class HotelModels {
    private HotelModels() {}
    public record Location(String city, String locality) {}
    public record RoomType(String id, String name, int capacity, int inventory, BigDecimal nightlyRate) {}
    public record Property(String id, String ownerId, String name, Location location, int stars, Set<String> amenities, List<RoomType> roomTypes) {}
    public record OwnerGroup(String id, String name, List<String> propertyIds) {}
    public enum BookingStatus { PENDING_PAYMENT, CONFIRMED, CANCELLED, PAYMENT_FAILED }
    public record Booking(String id, String propertyId, String roomTypeId, LocalDate checkIn, LocalDate checkOut, int guests, BigDecimal amount, BookingStatus status, String paymentIdempotencyKey, Payment lastPayment) {
        public Booking withStatus(BookingStatus next) { return new Booking(id, propertyId, roomTypeId, checkIn, checkOut, guests, amount, next, paymentIdempotencyKey, lastPayment); }
        public Booking withPayment(String key, Payment payment, BookingStatus next) { return new Booking(id, propertyId, roomTypeId, checkIn, checkOut, guests, amount, next, key, payment); }
    }
    public record Payment(String bookingId, String method, boolean successful, String reference) {}
}
