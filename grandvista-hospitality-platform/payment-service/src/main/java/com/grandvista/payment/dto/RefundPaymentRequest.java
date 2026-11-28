package com.grandvista.payment.dto;

// NEW: Payment Gateway Integration
public class RefundPaymentRequest {

    private String reason;

    public RefundPaymentRequest() {
    }

    public RefundPaymentRequest(String reason) {
        this.reason = reason;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
