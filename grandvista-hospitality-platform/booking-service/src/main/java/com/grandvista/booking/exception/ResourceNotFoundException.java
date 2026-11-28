package com.grandvista.booking.exception;

// NEW: Automatic Booking Validation & Error Handling
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
