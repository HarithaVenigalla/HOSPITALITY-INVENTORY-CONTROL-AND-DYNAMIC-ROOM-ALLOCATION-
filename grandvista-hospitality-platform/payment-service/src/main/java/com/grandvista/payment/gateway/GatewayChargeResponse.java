package com.grandvista.payment.gateway;

import java.time.LocalDateTime;

// NEW: Payment Gateway Integration
public class GatewayChargeResponse {

    private boolean success;
    private String transactionId;
    private String gatewayOrderId;
    private String provider;
    private String gatewayCode;
    private String message;
    private LocalDateTime processedAt;

    public GatewayChargeResponse() {
    }

    public GatewayChargeResponse(boolean success, String transactionId, String gatewayOrderId,
                                 String provider, String gatewayCode, String message, LocalDateTime processedAt) {
        this.success = success;
        this.transactionId = transactionId;
        this.gatewayOrderId = gatewayOrderId;
        this.provider = provider;
        this.gatewayCode = gatewayCode;
        this.message = message;
        this.processedAt = processedAt;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(String transactionId) {
        this.transactionId = transactionId;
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

    public String getGatewayCode() {
        return gatewayCode;
    }

    public void setGatewayCode(String gatewayCode) {
        this.gatewayCode = gatewayCode;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public LocalDateTime getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(LocalDateTime processedAt) {
        this.processedAt = processedAt;
    }
}
