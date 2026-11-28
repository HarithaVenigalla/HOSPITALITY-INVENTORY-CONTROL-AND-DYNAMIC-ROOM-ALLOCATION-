package com.grandvista.payment.dto;

// NEW: Payment Gateway Integration
public class ConfirmPaymentRequest {

    private Boolean simulateFailure = false;
    private String paymentMethod;

    public ConfirmPaymentRequest() {
    }

    public Boolean getSimulateFailure() {
        return simulateFailure;
    }

    public void setSimulateFailure(Boolean simulateFailure) {
        this.simulateFailure = simulateFailure;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }
}
