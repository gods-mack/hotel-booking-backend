package com.rupeek.hotelbooking.service;

import com.rupeek.hotelbooking.domain.HotelModels.Property;
import com.rupeek.hotelbooking.domain.HotelModels.RoomType;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Default pricing: configured nightly rate multiplied by the number of nights. */
@Component
public class NightlyRatePricingStrategy implements PricingStrategy {
    @Override
    public BigDecimal totalPrice(Property property, RoomType room, LocalDate checkIn, LocalDate checkOut) {
        long nights = ChronoUnit.DAYS.between(checkIn, checkOut);
        return room.nightlyRate().multiply(BigDecimal.valueOf(nights));
    }
}
