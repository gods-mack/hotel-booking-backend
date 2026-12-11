package com.rupeek.hotelbooking.service;
import com.rupeek.hotelbooking.domain.HotelModels.Payment;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.util.UUID;
@Component
public class MockPaymentProcessor implements PaymentProcessor {
    public Payment charge(String bookingId, BigDecimal amount, String method) {
        boolean success = method != null && !method.isBlank() && !"FAIL".equalsIgnoreCase(method);
        return new Payment(bookingId, method, success, UUID.randomUUID().toString());
    }
}
