package com.rupeek.hotelbooking.service;
import com.rupeek.hotelbooking.domain.HotelModels.Booking;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
@Component
public class FullRefundPolicy implements CancellationPolicy { public BigDecimal refundFor(Booking booking) { return booking.amount(); } }
