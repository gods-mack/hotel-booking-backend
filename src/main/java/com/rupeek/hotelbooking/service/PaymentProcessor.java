package com.rupeek.hotelbooking.service;
import com.rupeek.hotelbooking.domain.HotelModels.Payment;
import java.math.BigDecimal;
public interface PaymentProcessor { Payment charge(String bookingId, BigDecimal amount, String method); }
