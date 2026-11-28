package com.grandvista.payment.service;

import com.grandvista.payment.dto.PaymentResponse;
import com.grandvista.payment.dto.ProcessPaymentRequest;
import com.grandvista.payment.entity.Payment;
import com.grandvista.payment.entity.PaymentStatus;
import com.grandvista.payment.exception.DuplicatePaymentException;
import com.grandvista.payment.exception.PaymentNotFoundException;
import com.grandvista.payment.exception.PaymentProcessingException;
import com.grandvista.payment.exception.UnauthorizedPaymentAccessException;
import com.grandvista.payment.gateway.GatewayChargeRequest;
import com.grandvista.payment.gateway.GatewayChargeResponse;
import com.grandvista.payment.gateway.GatewayOrderRequest;
import com.grandvista.payment.gateway.GatewayOrderResponse;
import com.grandvista.payment.gateway.GatewayRefundRequest;
import com.grandvista.payment.gateway.GatewayRefundResponse;
import com.grandvista.payment.gateway.PaymentGateway;
import com.grandvista.payment.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Service
public class PaymentService {

    private static final Logger logger = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository paymentRepository;
    // NEW: Payment Gateway Integration - Business logic depends on the PaymentGateway interface
    private final PaymentGateway paymentGateway;

    public PaymentService(PaymentRepository paymentRepository, PaymentGateway paymentGateway) {
        this.paymentRepository = paymentRepository;
        this.paymentGateway = paymentGateway;
    }

    /**
     * Initiates a payment order with the payment gateway and persists it in PENDING state.
     */
    // NEW: Payment Gateway Integration
    @Transactional
    public PaymentResponse initiatePayment(ProcessPaymentRequest request) {
        Optional<PaymentResponse> idempotentHit = checkIdempotency(request);
        if (idempotentHit.isPresent()) {
            return idempotentHit.get();
        }

        validateAmount(request.getAmount());
        ensureBookingNotAlreadyPaid(request.getBookingId());

        Payment pendingPayment = createPendingPaymentWithOrder(request);
        return toResponse(pendingPayment, "Payment order initiated and awaiting confirmation");
    }

    /**
     * Complete payment flow:
     * 1. Idempotency check & duplicate payment validation
     * 2. Gateway order creation (PENDING)
     * 3. Gateway charge execution (SUCCESS / FAILED)
     */
    @Transactional
    public PaymentResponse processPayment(ProcessPaymentRequest request) {
        // Idempotency check: return existing transaction if key was previously processed
        Optional<PaymentResponse> idempotentHit = checkIdempotency(request);
        if (idempotentHit.isPresent()) {
            return idempotentHit.get();
        }

        validateAmount(request.getAmount());
        ensureBookingNotAlreadyPaid(request.getBookingId());

        // NEW: Payment Gateway Integration - Step 1: Create gateway order & persist PENDING payment
        Payment payment = createPendingPaymentWithOrder(request);

        // NEW: Payment Gateway Integration - Step 2: Execute payment via PaymentGateway abstraction
        boolean simulateFailure = Boolean.TRUE.equals(request.getSimulateFailure());
        return executeChargeAndUpdate(payment, simulateFailure);
    }

    /**
     * Confirms/captures a previously initiated PENDING payment via the payment gateway.
     */
    // NEW: Payment Gateway Integration
    @Transactional
    public PaymentResponse confirmPayment(Long paymentId, boolean simulateFailure, String paymentMethod,
                                          Long requesterId, String requesterRole) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found with ID: " + paymentId));

        verifyAccess(payment, requesterId, requesterRole);

        if (payment.getPaymentStatus() == PaymentStatus.SUCCESS) {
            return toResponse(payment, "Payment already completed (Idempotent response)");
        }
        if (payment.getPaymentStatus() != PaymentStatus.PENDING) {
            throw new PaymentProcessingException("Payment ID " + paymentId + " cannot be confirmed from status: " + payment.getPaymentStatus());
        }

        if (paymentMethod != null && !paymentMethod.isBlank()) {
            payment.setPaymentMethod(paymentMethod.trim().toUpperCase());
        }

        return executeChargeAndUpdate(payment, simulateFailure);
    }

    /**
     * Refunds a previously successful payment through the payment gateway.
     */
    // NEW: Payment Gateway Integration
    @Transactional
    public PaymentResponse refundPayment(Long paymentId, String reason, Long requesterId, String requesterRole) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found with ID: " + paymentId));

        verifyAccess(payment, requesterId, requesterRole);
        return executeRefund(payment, reason);
    }

    // NEW: Payment Gateway Integration
    @Transactional
    public PaymentResponse refundByBookingId(Long bookingId, String reason) {
        Payment payment = paymentRepository.findFirstByBookingIdAndPaymentStatusOrderByTimestampDesc(bookingId, PaymentStatus.SUCCESS)
                .orElseThrow(() -> new PaymentNotFoundException("No successful payment found to refund for booking ID: " + bookingId));
        return executeRefund(payment, reason);
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentById(Long id, Long requesterId, String requesterRole) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found with ID: " + id));
        verifyAccess(payment, requesterId, requesterRole);
        return toResponse(payment, "Payment details retrieved");
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentByBookingId(Long bookingId) {
        return getPaymentByBookingId(bookingId, null, null);
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentByBookingId(Long bookingId, Long requesterId, String requesterRole) {
        List<Payment> payments = paymentRepository.findByBookingId(bookingId);
        if (payments.isEmpty()) {
            throw new PaymentNotFoundException("No payment found for booking ID: " + bookingId);
        }
        // Return latest payment for booking
        Payment latest = payments.get(payments.size() - 1);
        verifyAccess(latest, requesterId, requesterRole);
        return toResponse(latest, "Payment details retrieved");
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentByReference(String reference) {
        Payment payment = paymentRepository.findByTransactionReference(reference)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found for reference: " + reference));
        return toResponse(payment, "Payment details retrieved");
    }

    // NEW: Payment Gateway Integration - Helper methods
    private Optional<PaymentResponse> checkIdempotency(ProcessPaymentRequest request) {
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<Payment> existing = paymentRepository.findByIdempotencyKey(request.getIdempotencyKey());
            if (existing.isPresent()) {
                Payment payment = existing.get();
                if (request.getBookingId() != null && !request.getBookingId().equals(payment.getBookingId())) {
                    throw new DuplicatePaymentException("Idempotency key has already been used for a different booking");
                }
                if (request.getAmount() != null && payment.getAmount() != null
                        && request.getAmount().compareTo(payment.getAmount()) != 0) {
                    throw new DuplicatePaymentException("Idempotency key has already been used with a different amount");
                }
                logger.info("Idempotent payment hit for key [{}]: returning existing payment ID {}",
                        request.getIdempotencyKey(), payment.getId());
                return Optional.of(toResponse(payment, "Idempotent payment response (Transaction already recorded)"));
            }
        }
        return Optional.empty();
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentProcessingException("Payment amount must be greater than zero");
        }
    }

    private void ensureBookingNotAlreadyPaid(Long bookingId) {
        if (bookingId != null && paymentRepository.existsByBookingIdAndPaymentStatus(bookingId, PaymentStatus.SUCCESS)) {
            throw new DuplicatePaymentException("Duplicate payment request: Booking ID " + bookingId + " is already paid");
        }
    }

    private Payment createPendingPaymentWithOrder(ProcessPaymentRequest request) {
        String method = (request.getPaymentMethod() != null && !request.getPaymentMethod().isBlank())
                ? request.getPaymentMethod().trim().toUpperCase()
                : "CARD";
        String currency = (request.getCurrency() != null && !request.getCurrency().isBlank())
                ? request.getCurrency().trim().toUpperCase()
                : "USD";

        GatewayOrderResponse order = paymentGateway.createOrder(new GatewayOrderRequest(
                request.getBookingId(),
                request.getUserId(),
                request.getAmount(),
                currency,
                method,
                request.getIdempotencyKey()
        ));

        Payment payment = new Payment(
                request.getBookingId(),
                request.getAmount(),
                null,
                PaymentStatus.PENDING,
                request.getIdempotencyKey(),
                null
        );
        payment.setUserId(request.getUserId());
        payment.setPaymentMethod(method);
        payment.setCurrency(order.getCurrency());
        payment.setGatewayOrderId(order.getGatewayOrderId());
        payment.setGatewayProvider(order.getProvider());

        try {
            return paymentRepository.save(payment);
        } catch (DataIntegrityViolationException ex) {
            if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
                return paymentRepository.findByIdempotencyKey(request.getIdempotencyKey())
                        .orElseThrow(() -> new DuplicatePaymentException("Duplicate payment request detected"));
            }
            throw new DuplicatePaymentException("Duplicate payment request detected");
        }
    }

    private PaymentResponse executeChargeAndUpdate(Payment payment, boolean simulateFailure) {
        GatewayChargeResponse chargeResponse = paymentGateway.charge(new GatewayChargeRequest(
                payment.getGatewayOrderId(),
                payment.getBookingId(),
                payment.getUserId(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getPaymentMethod(),
                payment.getIdempotencyKey(),
                simulateFailure
        ));

        if (chargeResponse.isSuccess()) {
            payment.setPaymentStatus(PaymentStatus.SUCCESS);
            payment.setTransactionReference(chargeResponse.getTransactionId());
            payment.setFailureReason(null);
            Payment saved = paymentRepository.save(payment);
            logger.info("Payment SUCCESS: booking={}, user={}, amount={}, txnRef={}, orderId={}",
                    saved.getBookingId(), saved.getUserId(), saved.getAmount(),
                    saved.getTransactionReference(), saved.getGatewayOrderId());
            return toResponse(saved, chargeResponse.getMessage());
        } else {
            payment.setPaymentStatus(PaymentStatus.FAILED);
            payment.setFailureReason(chargeResponse.getMessage());
            Payment saved = paymentRepository.save(payment);
            logger.warn("Payment FAILED: booking={}, orderId={}, reason={}",
                    saved.getBookingId(), saved.getGatewayOrderId(), saved.getFailureReason());
            return toResponse(saved, chargeResponse.getMessage());
        }
    }

    private PaymentResponse executeRefund(Payment payment, String reason) {
        if (payment.getPaymentStatus() == PaymentStatus.REFUNDED) {
            return toResponse(payment, "Payment already refunded (Idempotent response)");
        }
        if (payment.getPaymentStatus() != PaymentStatus.SUCCESS) {
            throw new PaymentProcessingException("Only successful payments can be refunded. Current status: " + payment.getPaymentStatus());
        }

        String refundReason = (reason != null && !reason.isBlank()) ? reason : "Booking cancelled / customer refund";
        GatewayRefundResponse refundResponse = paymentGateway.refund(new GatewayRefundRequest(
                payment.getTransactionReference(),
                payment.getAmount(),
                payment.getCurrency(),
                refundReason
        ));

        if (!refundResponse.isSuccess()) {
            throw new PaymentProcessingException("Refund failed at gateway: " + refundResponse.getMessage());
        }

        payment.setPaymentStatus(PaymentStatus.REFUNDED);
        payment.setFailureReason("Refunded (" + refundResponse.getRefundId() + "): " + refundReason);
        Payment saved = paymentRepository.save(payment);
        logger.info("Payment REFUNDED: paymentId={}, bookingId={}, refundId={}",
                saved.getId(), saved.getBookingId(), refundResponse.getRefundId());
        return toResponse(saved, refundResponse.getMessage());
    }

    private void verifyAccess(Payment payment, Long requesterId, String requesterRole) {
        if (requesterId == null) {
            return;
        }
        boolean isAdmin = "ADMIN".equalsIgnoreCase(requesterRole) || "ROLE_ADMIN".equalsIgnoreCase(requesterRole);
        if (!isAdmin && payment.getUserId() != null && !payment.getUserId().equals(requesterId)) {
            throw new UnauthorizedPaymentAccessException("Access denied: You are not authorized to access this payment.");
        }
    }

    private PaymentResponse toResponse(Payment payment, String message) {
        String effectiveMessage = (payment.getPaymentStatus() == PaymentStatus.FAILED && payment.getFailureReason() != null)
                ? payment.getFailureReason()
                : message;
        return new PaymentResponse(
                payment.getId(),
                payment.getBookingId(),
                payment.getUserId(),
                payment.getAmount(),
                payment.getTransactionReference(),
                payment.getPaymentStatus(),
                payment.getPaymentMethod(),
                payment.getCurrency(),
                payment.getGatewayOrderId(),
                payment.getGatewayProvider(),
                effectiveMessage,
                payment.getTimestamp(),
                payment.getUpdatedAt()
        );
    }
}
