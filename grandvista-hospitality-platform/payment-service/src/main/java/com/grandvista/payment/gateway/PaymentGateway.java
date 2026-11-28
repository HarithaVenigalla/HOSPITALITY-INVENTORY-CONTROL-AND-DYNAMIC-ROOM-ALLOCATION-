package com.grandvista.payment.gateway;

/**
 * Payment gateway abstraction so business logic depends on an interface
 * rather than a concrete provider (e.g., Sandbox, Stripe, Razorpay).
 */
// NEW: Payment Gateway Integration
public interface PaymentGateway {

    String getProviderName();

    GatewayOrderResponse createOrder(GatewayOrderRequest request);

    GatewayChargeResponse charge(GatewayChargeRequest request);

    GatewayRefundResponse refund(GatewayRefundRequest request);
}
