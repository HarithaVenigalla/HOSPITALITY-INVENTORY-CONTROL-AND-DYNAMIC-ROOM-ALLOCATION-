package com.grandvista.booking.exception;

// NEW: Automatic Booking Validation & Error Handling
public class ForbiddenAccessException extends RuntimeException {
    public ForbiddenAccessException(String message) {
        super(message);
    }
}
