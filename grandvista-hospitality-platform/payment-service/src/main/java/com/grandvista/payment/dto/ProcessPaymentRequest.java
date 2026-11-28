package com.grandvista.payment.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public class ProcessPaymentRequest {

    @NotNull(message = "Booking ID is required")
    private Long bookingId;

    // NEW: Payment Gateway Integration
    private Long userId;

    @NotNull(message = "Payment amount is required")
    @DecimalMin(value = "0.01", message = "Payment amount must be greater than zero")
    private BigDecimal amount;

    @NotBlank(message = "Idempotency key is required")
    private String idempotencyKey;

    // NEW: Payment Gateway Integration
    private String paymentMethod = "CARD";

    // NEW: Payment Gateway Integration
    private String currency = "USD";

    // Optional simulation toggle for testing payment rejection
    private Boolean simulateFailure = false;

    public ProcessPaymentRequest() {
    }

    public ProcessPaymentRequest(Long bookingId, BigDecimal amount, String idempotencyKey, Boolean simulateFailure) {
        this.bookingId = bookingId;
        this.amount = amount;
        this.idempotencyKey = idempotencyKey;
        this.simulateFailure = simulateFailure != null ? simulateFailure : false;
    }

    // NEW: Payment Gateway Integration
    public ProcessPaymentRequest(Long bookingId, Long userId, BigDecimal amount, String idempotencyKey,
                                 String paymentMethod, String currency, Boolean simulateFailure) {
        this.bookingId = bookingId;
        this.userId = userId;
        this.amount = amount;
        this.idempotencyKey = idempotencyKey;
        this.paymentMethod = (paymentMethod != null && !paymentMethod.isBlank()) ? paymentMethod : "CARD";
        this.currency = (currency != null && !currency.isBlank()) ? currency : "USD";
        this.simulateFailure = simulateFailure != null ? simulateFailure : false;
    }

    public Long getBookingId() {
        return bookingId;
    }

    public void setBookingId(Long bookingId) {
        this.bookingId = bookingId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public Boolean getSimulateFailure() {
        return simulateFailure;
    }

    public void setSimulateFailure(Boolean simulateFailure) {
        this.simulateFailure = simulateFailure;
    }
}
