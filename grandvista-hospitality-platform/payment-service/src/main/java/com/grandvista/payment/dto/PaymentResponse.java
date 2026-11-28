package com.grandvista.payment.dto;

import com.grandvista.payment.entity.PaymentStatus;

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
    private PaymentStatus paymentStatus;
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

    public PaymentResponse(Long paymentId, Long bookingId, BigDecimal amount, String transactionReference,
                           PaymentStatus paymentStatus, String message, LocalDateTime timestamp) {
        this.paymentId = paymentId;
        this.bookingId = bookingId;
        this.amount = amount;
        this.transactionReference = transactionReference;
        this.transactionId = transactionReference;
        this.paymentStatus = paymentStatus;
        this.message = message;
        this.timestamp = timestamp;
    }

    // NEW: Payment Gateway Integration
    public PaymentResponse(Long paymentId, Long bookingId, Long userId, BigDecimal amount,
                           String transactionReference, PaymentStatus paymentStatus,
                           String paymentMethod, String currency, String gatewayOrderId,
                           String gatewayProvider, String message, LocalDateTime timestamp, LocalDateTime updatedAt) {
        this.paymentId = paymentId;
        this.bookingId = bookingId;
        this.userId = userId;
        this.amount = amount;
        this.transactionReference = transactionReference;
        this.transactionId = transactionReference;
        this.paymentStatus = paymentStatus;
        this.paymentMethod = paymentMethod;
        this.currency = currency;
        this.gatewayOrderId = gatewayOrderId;
        this.gatewayProvider = gatewayProvider;
        this.message = message;
        this.timestamp = timestamp;
        this.updatedAt = updatedAt;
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
        this.transactionId = transactionReference;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(PaymentStatus paymentStatus) {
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
