package com.grandvista.booking.exception;

// NEW: Automatic Room Existence Validation
public class RoomNotFoundException extends RuntimeException {
    public RoomNotFoundException(String message) {
        super(message);
    }
}
