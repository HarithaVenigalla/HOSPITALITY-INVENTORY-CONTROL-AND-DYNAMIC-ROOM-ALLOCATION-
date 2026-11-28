package com.grandvista.payment.exception;

// NEW: Payment Gateway Integration
public class UnauthorizedPaymentAccessException extends RuntimeException {
    public UnauthorizedPaymentAccessException(String message) {
        super(message);
    }
}
