package com.rupeek.hotelbooking.repository;

import com.rupeek.hotelbooking.domain.HotelModels.*;
import com.rupeek.hotelbooking.entity.*;
import com.rupeek.hotelbooking.repository.jpa.*;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.time.LocalDate;

@Repository
@Primary
public class JpaBookingRepository implements BookingRepository {
    private final BookingJpaRepository bookings;
    private final RoomTypeJpaRepository rooms;

    public JpaBookingRepository(BookingJpaRepository bookings, RoomTypeJpaRepository rooms) {
        this.bookings = bookings;
        this.rooms = rooms;
    }

    @Override
    @Transactional
    public void save(Booking booking) {
        RoomTypeEntity room = rooms.findByPropertyIdAndCode(booking.propertyId(), booking.roomTypeId())
                .orElseThrow(() -> new IllegalArgumentException("Room type not found"));
        Payment payment = booking.lastPayment();
        BookingEntity entity = new BookingEntity(booking.id(), room, booking.checkIn(), booking.checkOut(),
                booking.guests(), booking.amount(), booking.status(), booking.paymentIdempotencyKey(),
                payment == null ? null : payment.method(), payment == null ? null : payment.successful(),
                payment == null ? null : payment.reference());
        bookings.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Booking> find(String id) {
        return bookings.findById(id).map(JpaBookingRepository::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Booking> all() {
        return bookings.findAll().stream().map(JpaBookingRepository::toDomain).toList();
    }

    @Override
    @Transactional
    public boolean hasCapacity(String propertyId, String roomTypeId, LocalDate checkIn,
                               LocalDate checkOut, int inventory) {
        RoomTypeEntity room = rooms.findForUpdate(propertyId, roomTypeId)
                .orElseThrow(() -> new IllegalArgumentException("Room type not found"));
        long occupied = bookings.countOverlapping(room.getId(), checkIn, checkOut, BookingStatus.CANCELLED);
        return occupied < Math.min(inventory, room.getInventory());
    }

    @Override
    public boolean supportsDatabaseInventoryLock() {
        return true;
    }

    private static Booking toDomain(BookingEntity entity) {
        RoomTypeEntity room = entity.getRoomType();
        Payment payment = entity.getPaymentIdempotencyKey() == null ? null
                : new Payment(entity.getId(), entity.getPaymentMethod(), Boolean.TRUE.equals(entity.getPaymentSuccessful()), entity.getPaymentReference());
        return new Booking(entity.getId(), room.getProperty().getId(), room.getCode(), entity.getCheckIn(),
                entity.getCheckOut(), entity.getGuests(), entity.getAmount(), entity.getStatus(),
                entity.getPaymentIdempotencyKey(), payment);
    }
}
