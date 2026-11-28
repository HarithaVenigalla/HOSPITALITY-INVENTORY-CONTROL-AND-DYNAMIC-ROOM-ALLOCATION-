package com.grandvista.payment.exception;

// NEW: Payment Gateway Integration
public class PaymentNotFoundException extends RuntimeException {
    public PaymentNotFoundException(String message) {
        super(message);
    }
}
