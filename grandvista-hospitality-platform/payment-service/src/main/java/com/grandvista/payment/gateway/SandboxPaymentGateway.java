package com.grandvista.payment.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Safe sandbox/mock payment gateway implementation for local development and demos.
 * Uses externalized gateway configuration without hardcoding secret keys in source code.
 */
// NEW: Payment Gateway Integration
@Component
public class SandboxPaymentGateway implements PaymentGateway {

    private static final Logger logger = LoggerFactory.getLogger(SandboxPaymentGateway.class);

    private final PaymentGatewayProperties properties;

    public SandboxPaymentGateway(PaymentGatewayProperties properties) {
        this.properties = properties;
    }

    @Override
    public String getProviderName() {
        return (properties.getProvider() != null && !properties.getProvider().isBlank())
                ? properties.getProvider()
                : "SANDBOX";
    }

    @Override
    public GatewayOrderResponse createOrder(GatewayOrderRequest request) {
        validateGatewayConfiguration();
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Order amount must be greater than zero");
        }

        String currency = resolveCurrency(request.getCurrency());
        String orderId = "ORD-SBX-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();

        logger.info("Sandbox gateway created order [{}] for booking={}, amount={} {}, method={}",
                orderId, request.getBookingId(), request.getAmount(), currency, request.getPaymentMethod());

        return new GatewayOrderResponse(
                orderId,
                getProviderName(),
                "CREATED",
                request.getAmount(),
                currency,
                LocalDateTime.now()
        );
    }

    @Override
    public GatewayChargeResponse charge(GatewayChargeRequest request) {
        validateGatewayConfiguration();
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            return new GatewayChargeResponse(
                    false,
                    null,
                    request.getGatewayOrderId(),
                    getProviderName(),
                    "INVALID_AMOUNT",
                    "Payment amount must be greater than zero",
                    LocalDateTime.now()
            );
        }

        if (request.isSimulateFailure()) {
            logger.warn("Sandbox gateway declined payment for order [{}], booking={}",
                    request.getGatewayOrderId(), request.getBookingId());
            return new GatewayChargeResponse(
                    false,
                    null,
                    request.getGatewayOrderId(),
                    getProviderName(),
                    "CARD_DECLINED",
                    "Card declined by sandbox gateway (simulated payment failure)",
                    LocalDateTime.now()
            );
        }

        String txnId = "TXN-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        logger.info("Sandbox gateway approved payment for order [{}], booking={}, txnId={}",
                request.getGatewayOrderId(), request.getBookingId(), txnId);

        return new GatewayChargeResponse(
                true,
                txnId,
                request.getGatewayOrderId(),
                getProviderName(),
                "APPROVED",
                "Payment authorized and captured via " + getProviderName() + " gateway",
                LocalDateTime.now()
        );
    }

    @Override
    public GatewayRefundResponse refund(GatewayRefundRequest request) {
        validateGatewayConfiguration();
        if (request.getTransactionId() == null || request.getTransactionId().isBlank()) {
            return new GatewayRefundResponse(
                    false,
                    null,
                    request.getTransactionId(),
                    getProviderName(),
                    "Transaction ID is required for refund",
                    LocalDateTime.now()
            );
        }

        String refundId = "REF-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        logger.info("Sandbox gateway processed refund [{}] for txnId={}, amount={}",
                refundId, request.getTransactionId(), request.getAmount());

        return new GatewayRefundResponse(
                true,
                refundId,
                request.getTransactionId(),
                getProviderName(),
                "Refund processed successfully via " + getProviderName() + " gateway",
                LocalDateTime.now()
        );
    }

    private String resolveCurrency(String requestedCurrency) {
        if (requestedCurrency != null && !requestedCurrency.isBlank()) {
            return requestedCurrency.trim().toUpperCase();
        }
        return (properties.getCurrency() != null && !properties.getCurrency().isBlank())
                ? properties.getCurrency().trim().toUpperCase()
                : "USD";
    }

    private void validateGatewayConfiguration() {
        // Ensures gateway credentials are supplied via environment/config rather than hardcoded
        if (properties.getApiKey() == null || properties.getApiKey().isBlank()
                || properties.getSecretKey() == null || properties.getSecretKey().isBlank()) {
            logger.debug("Sandbox gateway running without external credentials; using local test mode.");
        }
    }
}
