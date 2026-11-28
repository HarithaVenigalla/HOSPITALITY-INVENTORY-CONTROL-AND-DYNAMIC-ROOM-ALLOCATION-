package com.grandvista.payment.controller;

import com.grandvista.payment.dto.ConfirmPaymentRequest;
import com.grandvista.payment.dto.PaymentResponse;
import com.grandvista.payment.dto.ProcessPaymentRequest;
import com.grandvista.payment.dto.RefundPaymentRequest;
import com.grandvista.payment.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    // NEW: Payment Gateway Integration - Standard REST endpoint for payment creation & processing
    @PostMapping
    public ResponseEntity<PaymentResponse> createPayment(
            @Valid @RequestBody ProcessPaymentRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader
    ) {
        populateUserIdIfMissing(request, userIdHeader);
        PaymentResponse response = paymentService.processPayment(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/process")
    public ResponseEntity<PaymentResponse> processPayment(
            @Valid @RequestBody ProcessPaymentRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader
    ) {
        populateUserIdIfMissing(request, userIdHeader);
        PaymentResponse response = paymentService.processPayment(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // NEW: Payment Gateway Integration - Initiate payment order in PENDING status
    @PostMapping("/initiate")
    public ResponseEntity<PaymentResponse> initiatePayment(
            @Valid @RequestBody ProcessPaymentRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader
    ) {
        populateUserIdIfMissing(request, userIdHeader);
        PaymentResponse response = paymentService.initiatePayment(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // NEW: Payment Gateway Integration - Confirm/capture a pending payment
    @PostMapping("/{id}/confirm")
    public ResponseEntity<PaymentResponse> confirmPayment(
            @PathVariable Long id,
            @RequestBody(required = false) ConfirmPaymentRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @RequestHeader(value = "X-User-Role", required = false) String userRoleHeader
    ) {
        boolean simulateFailure = request != null && Boolean.TRUE.equals(request.getSimulateFailure());
        String paymentMethod = request != null ? request.getPaymentMethod() : null;
        Long requesterId = parseUserId(userIdHeader);
        return ResponseEntity.ok(paymentService.confirmPayment(id, simulateFailure, paymentMethod, requesterId, userRoleHeader));
    }

    // NEW: Payment Gateway Integration - Refund a completed payment
    @PostMapping("/{id}/refund")
    public ResponseEntity<PaymentResponse> refundPayment(
            @PathVariable Long id,
            @RequestBody(required = false) RefundPaymentRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @RequestHeader(value = "X-User-Role", required = false) String userRoleHeader
    ) {
        String reason = request != null ? request.getReason() : null;
        Long requesterId = parseUserId(userIdHeader);
        return ResponseEntity.ok(paymentService.refundPayment(id, reason, requesterId, userRoleHeader));
    }

    // NEW: Payment Gateway Integration - Internal/booking-triggered refund by bookingId
    @PostMapping("/booking/{bookingId}/refund")
    public ResponseEntity<PaymentResponse> refundByBookingId(
            @PathVariable Long bookingId,
            @RequestBody(required = false) RefundPaymentRequest request
    ) {
        String reason = request != null ? request.getReason() : null;
        return ResponseEntity.ok(paymentService.refundByBookingId(bookingId, reason));
    }

    // NEW: Payment Gateway Integration - Get payment by payment ID
    @GetMapping("/{id}")
    public ResponseEntity<PaymentResponse> getPaymentById(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @RequestHeader(value = "X-User-Role", required = false) String userRoleHeader
    ) {
        Long requesterId = parseUserId(userIdHeader);
        return ResponseEntity.ok(paymentService.getPaymentById(id, requesterId, userRoleHeader));
    }

    @GetMapping("/booking/{bookingId}")
    public ResponseEntity<PaymentResponse> getPaymentByBooking(
            @PathVariable Long bookingId,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @RequestHeader(value = "X-User-Role", required = false) String userRoleHeader
    ) {
        Long requesterId = parseUserId(userIdHeader);
        return ResponseEntity.ok(paymentService.getPaymentByBookingId(bookingId, requesterId, userRoleHeader));
    }

    @GetMapping("/reference/{reference}")
    public ResponseEntity<PaymentResponse> getPaymentByReference(@PathVariable String reference) {
        return ResponseEntity.ok(paymentService.getPaymentByReference(reference));
    }

    private void populateUserIdIfMissing(ProcessPaymentRequest request, String userIdHeader) {
        if (request.getUserId() == null) {
            request.setUserId(parseUserId(userIdHeader));
        }
    }

    private Long parseUserId(String userIdHeader) {
        if (userIdHeader != null && !userIdHeader.isBlank()) {
            return Long.parseLong(userIdHeader.trim());
        }
        return null;
    }
}
