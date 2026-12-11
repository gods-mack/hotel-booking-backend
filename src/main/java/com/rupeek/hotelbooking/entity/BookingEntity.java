package com.rupeek.hotelbooking.entity;

import com.rupeek.hotelbooking.domain.HotelModels.BookingStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "bookings", indexes = {
        @Index(name = "idx_booking_room_dates", columnList = "room_type_id, check_in, check_out"),
        @Index(name = "idx_booking_payment_key", columnList = "payment_idempotency_key")
})
public class BookingEntity {
    @Id
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_type_id", nullable = false)
    private RoomTypeEntity roomType;

    @Column(name = "check_in", nullable = false)
    private LocalDate checkIn;

    @Column(name = "check_out", nullable = false)
    private LocalDate checkOut;

    @Column(nullable = false)
    private int guests;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status;

    @Column(name = "payment_idempotency_key")
    private String paymentIdempotencyKey;

    private String paymentMethod;
    private Boolean paymentSuccessful;
    private String paymentReference;

    protected BookingEntity() { }

    public BookingEntity(String id, RoomTypeEntity roomType, LocalDate checkIn, LocalDate checkOut,
                         int guests, BigDecimal amount, BookingStatus status, String paymentIdempotencyKey,
                         String paymentMethod, Boolean paymentSuccessful, String paymentReference) {
        this.id = id;
        this.roomType = roomType;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
        this.guests = guests;
        this.amount = amount;
        this.status = status;
        this.paymentIdempotencyKey = paymentIdempotencyKey;
        this.paymentMethod = paymentMethod;
        this.paymentSuccessful = paymentSuccessful;
        this.paymentReference = paymentReference;
    }

    public String getId() { return id; }
    public RoomTypeEntity getRoomType() { return roomType; }
    public LocalDate getCheckIn() { return checkIn; }
    public LocalDate getCheckOut() { return checkOut; }
    public int getGuests() { return guests; }
    public BigDecimal getAmount() { return amount; }
    public BookingStatus getStatus() { return status; }
    public String getPaymentIdempotencyKey() { return paymentIdempotencyKey; }
    public String getPaymentMethod() { return paymentMethod; }
    public Boolean getPaymentSuccessful() { return paymentSuccessful; }
    public String getPaymentReference() { return paymentReference; }
}
