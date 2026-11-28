package com.grandvista.payment.gateway;

import java.math.BigDecimal;

// NEW: Payment Gateway Integration
public class GatewayRefundRequest {

    private String transactionId;
    private BigDecimal amount;
    private String currency;
    private String reason;

    public GatewayRefundRequest() {
    }

    public GatewayRefundRequest(String transactionId, BigDecimal amount, String currency, String reason) {
        this.transactionId = transactionId;
        this.amount = amount;
        this.currency = currency;
        this.reason = reason;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
