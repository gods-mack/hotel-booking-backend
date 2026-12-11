package com.rupeek.hotelbooking.service;

import com.rupeek.hotelbooking.domain.HotelModels.Property;
import com.rupeek.hotelbooking.domain.HotelModels.RoomType;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Computes the booking total for a room and stay. */
public interface PricingStrategy {
    BigDecimal totalPrice(Property property, RoomType room, LocalDate checkIn, LocalDate checkOut);
}
