package com.grandvista.booking.exception;

// NEW: Strengthened Idempotent Booking Protection
public class DuplicateBookingException extends RuntimeException {
    public DuplicateBookingException(String message) {
        super(message);
    }
}
