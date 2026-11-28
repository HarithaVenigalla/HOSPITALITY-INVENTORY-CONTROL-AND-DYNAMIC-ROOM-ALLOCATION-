package com.grandvista.payment.entity;

public enum PaymentStatus {
    PENDING,
    SUCCESS,
    FAILED,
    // NEW: Payment Gateway Integration
    REFUNDED
}
