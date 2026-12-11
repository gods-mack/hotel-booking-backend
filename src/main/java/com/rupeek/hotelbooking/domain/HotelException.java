package com.rupeek.hotelbooking.domain;
import org.springframework.http.HttpStatus;
public class HotelException extends RuntimeException {
    private final HttpStatus status;
    public HotelException(HttpStatus status, String message) { super(message); this.status = status; }
    public HttpStatus status() { return status; }
}
