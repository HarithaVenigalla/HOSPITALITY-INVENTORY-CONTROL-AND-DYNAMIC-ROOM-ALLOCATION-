package com.grandvista.booking.exception;

// NEW: Automatic Room Availability Validation
public class RoomUnavailableException extends RuntimeException {
    public RoomUnavailableException(String message) {
        super(message);
    }
}
