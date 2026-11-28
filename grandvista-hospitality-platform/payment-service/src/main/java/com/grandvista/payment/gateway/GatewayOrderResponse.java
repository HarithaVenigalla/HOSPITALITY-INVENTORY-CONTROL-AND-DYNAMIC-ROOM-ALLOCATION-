package com.grandvista.payment.gateway;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// NEW: Payment Gateway Integration
public class GatewayOrderResponse {

    private String gatewayOrderId;
    private String provider;
    private String status;
    private BigDecimal amount;
    private String currency;
    private LocalDateTime createdAt;

    public GatewayOrderResponse() {
    }

    public GatewayOrderResponse(String gatewayOrderId, String provider, String status,
                                BigDecimal amount, String currency, LocalDateTime createdAt) {
        this.gatewayOrderId = gatewayOrderId;
        this.provider = provider;
        this.status = status;
        this.amount = amount;
        this.currency = currency;
        this.createdAt = createdAt;
    }

    public String getGatewayOrderId() {
        return gatewayOrderId;
    }

    public void setGatewayOrderId(String gatewayOrderId) {
        this.gatewayOrderId = gatewayOrderId;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
