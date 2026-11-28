package com.grandvista.payment.gateway;

import java.time.LocalDateTime;

// NEW: Payment Gateway Integration
public class GatewayRefundResponse {

    private boolean success;
    private String refundId;
    private String transactionId;
    private String provider;
    private String message;
    private LocalDateTime refundedAt;

    public GatewayRefundResponse() {
    }

    public GatewayRefundResponse(boolean success, String refundId, String transactionId,
                                 String provider, String message, LocalDateTime refundedAt) {
        this.success = success;
        this.refundId = refundId;
        this.transactionId = transactionId;
        this.provider = provider;
        this.message = message;
        this.refundedAt = refundedAt;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getRefundId() {
        return refundId;
    }

    public void setRefundId(String refundId) {
        this.refundId = refundId;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public LocalDateTime getRefundedAt() {
        return refundedAt;
    }

    public void setRefundedAt(LocalDateTime refundedAt) {
        this.refundedAt = refundedAt;
    }
}
