package com.grandvista.payment.exception;

// NEW: Payment Gateway Integration
public class DuplicatePaymentException extends RuntimeException {
    public DuplicatePaymentException(String message) {
        super(message);
    }
}
