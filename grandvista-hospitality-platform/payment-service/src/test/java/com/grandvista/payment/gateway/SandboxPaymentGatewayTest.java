package com.grandvista.payment.gateway;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// NEW: Payment Gateway Integration
class SandboxPaymentGatewayTest {

    private SandboxPaymentGateway gateway;

    @BeforeEach
    void setUp() {
        PaymentGatewayProperties properties = new PaymentGatewayProperties();
        properties.setProvider("SANDBOX");
        properties.setApiKey("test_api_key");
        properties.setSecretKey("test_secret_key");
        properties.setCurrency("USD");
        gateway = new SandboxPaymentGateway(properties);
    }

    @Test
    @DisplayName("Should create sandbox gateway order with ORD-SBX prefix")
    void createOrder_Success() {
        GatewayOrderRequest request = new GatewayOrderRequest(10L, 2L, new BigDecimal("240.00"), "USD", "CARD", "IDEM-1");

        GatewayOrderResponse response = gateway.createOrder(request);

        assertThat(response.getGatewayOrderId()).startsWith("ORD-SBX-");
        assertThat(response.getProvider()).isEqualTo("SANDBOX");
        assertThat(response.getStatus()).isEqualTo("CREATED");
        assertThat(response.getCurrency()).isEqualTo("USD");
    }

    @Test
    @DisplayName("Should reject order creation with non-positive amount")
    void createOrder_InvalidAmount_ThrowsException() {
        GatewayOrderRequest request = new GatewayOrderRequest(10L, 2L, BigDecimal.ZERO, "USD", "CARD", "IDEM-2");

        assertThatThrownBy(() -> gateway.createOrder(request))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Should charge successfully and return transaction ID without exposing secrets")
    void charge_Success() {
        GatewayChargeRequest request = new GatewayChargeRequest(
                "ORD-SBX-123", 10L, 2L, new BigDecimal("240.00"), "USD", "CARD", "IDEM-1", false);

        GatewayChargeResponse response = gateway.charge(request);

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getTransactionId()).startsWith("TXN-");
        assertThat(response.getGatewayCode()).isEqualTo("APPROVED");
        assertThat(response.getMessage()).doesNotContain("test_secret_key").doesNotContain("test_api_key");
    }

    @Test
    @DisplayName("Should decline payment when simulateFailure is true")
    void charge_SimulatedFailure() {
        GatewayChargeRequest request = new GatewayChargeRequest(
                "ORD-SBX-123", 10L, 2L, new BigDecimal("240.00"), "USD", "CARD", "IDEM-1", true);

        GatewayChargeResponse response = gateway.charge(request);

        assertThat(response.isSuccess()).isFalse();
        assertThat(response.getTransactionId()).isNull();
        assertThat(response.getGatewayCode()).isEqualTo("CARD_DECLINED");
    }

    @Test
    @DisplayName("Should process refund and generate REF- reference")
    void refund_Success() {
        GatewayRefundResponse response = gateway.refund(
                new GatewayRefundRequest("TXN-123", new BigDecimal("240.00"), "USD", "Booking cancelled"));

        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getRefundId()).startsWith("REF-");
    }
}
