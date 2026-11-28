package com.grandvista.booking.exception;

// NEW: Automatic Booking Validation & Error Handling
public class ServiceUnavailableException extends RuntimeException {
    public ServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
