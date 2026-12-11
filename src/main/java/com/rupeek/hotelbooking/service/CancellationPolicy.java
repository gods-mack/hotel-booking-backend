package com.rupeek.hotelbooking.service;
import com.rupeek.hotelbooking.domain.HotelModels.Booking;
import java.math.BigDecimal;
public interface CancellationPolicy { BigDecimal refundFor(Booking booking); }
