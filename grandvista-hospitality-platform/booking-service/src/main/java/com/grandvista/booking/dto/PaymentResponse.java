package com.grandvista.booking.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PaymentResponse {

    private Long paymentId;
    private Long bookingId;
    // NEW: Payment Gateway Integration
    private Long userId;
    private BigDecimal amount;
    private String transactionReference;
    // NEW: Payment Gateway Integration
    private String transactionId;
    private String paymentStatus; // PENDING, SUCCESS, FAILED, REFUNDED
    // NEW: Payment Gateway Integration
    private String paymentMethod;
    // NEW: Payment Gateway Integration
    private String currency;
    // NEW: Payment Gateway Integration
    private String gatewayOrderId;
    // NEW: Payment Gateway Integration
    private String gatewayProvider;
    private String message;
    private LocalDateTime timestamp;
    // NEW: Payment Gateway Integration
    private LocalDateTime updatedAt;

    public PaymentResponse() {
    }

    public PaymentResponse(Long paymentId, Long bookingId, BigDecimal amount, String transactionReference, String paymentStatus, String message, LocalDateTime timestamp) {
        this.paymentId = paymentId;
        this.bookingId = bookingId;
        this.amount = amount;
        this.transactionReference = transactionReference;
        this.transactionId = transactionReference;
        this.paymentStatus = paymentStatus;
        this.message = message;
        this.timestamp = timestamp;
    }

    public Long getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(Long paymentId) {
        this.paymentId = paymentId;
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

    public String getTransactionReference() {
        return transactionReference;
    }

    public void setTransactionReference(String transactionReference) {
        this.transactionReference = transactionReference;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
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

    public String getGatewayOrderId() {
        return gatewayOrderId;
    }

    public void setGatewayOrderId(String gatewayOrderId) {
        this.gatewayOrderId = gatewayOrderId;
    }

    public String getGatewayProvider() {
        return gatewayProvider;
    }

    public void setGatewayProvider(String gatewayProvider) {
        this.gatewayProvider = gatewayProvider;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
