package com.grandvista.payment.service;

import com.grandvista.payment.dto.PaymentResponse;
import com.grandvista.payment.dto.ProcessPaymentRequest;
import com.grandvista.payment.entity.Payment;
import com.grandvista.payment.entity.PaymentStatus;
import com.grandvista.payment.exception.DuplicatePaymentException;
import com.grandvista.payment.exception.PaymentNotFoundException;
import com.grandvista.payment.exception.PaymentProcessingException;
import com.grandvista.payment.gateway.GatewayChargeRequest;
import com.grandvista.payment.gateway.GatewayChargeResponse;
import com.grandvista.payment.gateway.GatewayOrderRequest;
import com.grandvista.payment.gateway.GatewayOrderResponse;
import com.grandvista.payment.gateway.GatewayRefundRequest;
import com.grandvista.payment.gateway.GatewayRefundResponse;
import com.grandvista.payment.gateway.PaymentGateway;
import com.grandvista.payment.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentGateway paymentGateway;

    @InjectMocks
    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
    }

    @Test
    @DisplayName("Should initiate gateway order, charge via gateway, and return SUCCESS status with transaction reference")
    void processPayment_Success() {
        ProcessPaymentRequest request = new ProcessPaymentRequest(101L, 5L, new BigDecimal("250.00"), "IDEM-PAY-1", "CARD", "USD", false);

        when(paymentRepository.findByIdempotencyKey("IDEM-PAY-1")).thenReturn(Optional.empty());
        when(paymentRepository.existsByBookingIdAndPaymentStatus(101L, PaymentStatus.SUCCESS)).thenReturn(false);

        when(paymentGateway.createOrder(any(GatewayOrderRequest.class))).thenReturn(
                new GatewayOrderResponse("ORD-SBX-1001", "SANDBOX", "CREATED", new BigDecimal("250.00"), "USD", LocalDateTime.now())
        );

        Payment pendingPayment = new Payment(101L, new BigDecimal("250.00"), null, PaymentStatus.PENDING, "IDEM-PAY-1", null);
        pendingPayment.setId(1L);
        pendingPayment.setUserId(5L);
        pendingPayment.setPaymentMethod("CARD");
        pendingPayment.setCurrency("USD");
        pendingPayment.setGatewayOrderId("ORD-SBX-1001");
        pendingPayment.setGatewayProvider("SANDBOX");

        Payment successPayment = new Payment(101L, new BigDecimal("250.00"), "TXN-TEST-1234", PaymentStatus.SUCCESS, "IDEM-PAY-1", null);
        successPayment.setId(1L);
        successPayment.setUserId(5L);
        successPayment.setPaymentMethod("CARD");
        successPayment.setCurrency("USD");
        successPayment.setGatewayOrderId("ORD-SBX-1001");
        successPayment.setGatewayProvider("SANDBOX");

        when(paymentRepository.save(any(Payment.class))).thenReturn(pendingPayment, successPayment);

        when(paymentGateway.charge(any(GatewayChargeRequest.class))).thenReturn(
                new GatewayChargeResponse(true, "TXN-TEST-1234", "ORD-SBX-1001", "SANDBOX", "APPROVED", "Approved", LocalDateTime.now())
        );

        PaymentResponse response = paymentService.processPayment(request);

        assertThat(response).isNotNull();
        assertThat(response.getPaymentStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(response.getTransactionReference()).isEqualTo("TXN-TEST-1234");
        assertThat(response.getTransactionId()).isEqualTo("TXN-TEST-1234");
        assertThat(response.getGatewayOrderId()).isEqualTo("ORD-SBX-1001");
        assertThat(response.getUserId()).isEqualTo(5L);
        assertThat(response.getAmount()).isEqualByComparingTo("250.00");
        verify(paymentGateway, times(1)).createOrder(any(GatewayOrderRequest.class));
        verify(paymentGateway, times(1)).charge(any(GatewayChargeRequest.class));
        verify(paymentRepository, times(2)).save(any(Payment.class));
    }

    @Test
    @DisplayName("Should process simulated payment failure through gateway and persist FAILED status")
    void processPayment_SimulatedFailure() {
        ProcessPaymentRequest request = new ProcessPaymentRequest(102L, new BigDecimal("150.00"), "IDEM-PAY-FAIL", true);

        when(paymentRepository.findByIdempotencyKey("IDEM-PAY-FAIL")).thenReturn(Optional.empty());
        when(paymentRepository.existsByBookingIdAndPaymentStatus(102L, PaymentStatus.SUCCESS)).thenReturn(false);

        when(paymentGateway.createOrder(any(GatewayOrderRequest.class))).thenReturn(
                new GatewayOrderResponse("ORD-SBX-FAIL", "SANDBOX", "CREATED", new BigDecimal("150.00"), "USD", LocalDateTime.now())
        );

        Payment pendingPayment = new Payment(102L, new BigDecimal("150.00"), null, PaymentStatus.PENDING, "IDEM-PAY-FAIL", null);
        pendingPayment.setId(2L);
        pendingPayment.setGatewayOrderId("ORD-SBX-FAIL");

        Payment failedPayment = new Payment(102L, new BigDecimal("150.00"), null, PaymentStatus.FAILED, "IDEM-PAY-FAIL", "Card declined: simulated failure");
        failedPayment.setId(2L);
        failedPayment.setGatewayOrderId("ORD-SBX-FAIL");

        when(paymentRepository.save(any(Payment.class))).thenReturn(pendingPayment, failedPayment);

        when(paymentGateway.charge(any(GatewayChargeRequest.class))).thenReturn(
                new GatewayChargeResponse(false, null, "ORD-SBX-FAIL", "SANDBOX", "CARD_DECLINED", "Card declined: simulated failure", LocalDateTime.now())
        );

        PaymentResponse response = paymentService.processPayment(request);

        assertThat(response).isNotNull();
        assertThat(response.getPaymentStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(response.getTransactionReference()).isNull();
        verify(paymentRepository, times(2)).save(any(Payment.class));
    }

    @Test
    @DisplayName("Idempotency: duplicate request with same idempotency key returns existing payment without re-processing")
    void processPayment_IdempotentDuplicate() {
        ProcessPaymentRequest request = new ProcessPaymentRequest(101L, new BigDecimal("250.00"), "ALREADY-PROCESSED-KEY", false);

        Payment existingPayment = new Payment(101L, new BigDecimal("250.00"), "TXN-EXISTING", PaymentStatus.SUCCESS, "ALREADY-PROCESSED-KEY", null);
        existingPayment.setId(55L);
        when(paymentRepository.findByIdempotencyKey("ALREADY-PROCESSED-KEY")).thenReturn(Optional.of(existingPayment));

        PaymentResponse response = paymentService.processPayment(request);

        assertThat(response).isNotNull();
        assertThat(response.getPaymentId()).isEqualTo(55L);
        assertThat(response.getTransactionReference()).isEqualTo("TXN-EXISTING");
        assertThat(response.getMessage()).contains("Idempotent payment response");

        verify(paymentRepository, never()).save(any(Payment.class));
        verify(paymentGateway, never()).createOrder(any());
        verify(paymentGateway, never()).charge(any());
    }

    @Test
    @DisplayName("Duplicate payment for an already paid booking throws DuplicatePaymentException")
    void processPayment_DuplicatePaidBooking_ThrowsConflict() {
        ProcessPaymentRequest request = new ProcessPaymentRequest(101L, new BigDecimal("250.00"), "NEW-KEY-FOR-PAID-BOOKING", false);

        when(paymentRepository.findByIdempotencyKey("NEW-KEY-FOR-PAID-BOOKING")).thenReturn(Optional.empty());
        when(paymentRepository.existsByBookingIdAndPaymentStatus(101L, PaymentStatus.SUCCESS)).thenReturn(true);

        assertThatThrownBy(() -> paymentService.processPayment(request))
                .isInstanceOf(DuplicatePaymentException.class)
                .hasMessageContaining("already paid");

        verify(paymentGateway, never()).createOrder(any());
    }

    @Test
    @DisplayName("Should throw PaymentProcessingException when amount is zero or negative")
    void processPayment_InvalidAmount_ThrowsException() {
        ProcessPaymentRequest request = new ProcessPaymentRequest(101L, BigDecimal.ZERO, "KEY-ZERO", false);

        assertThatThrownBy(() -> paymentService.processPayment(request))
                .isInstanceOf(PaymentProcessingException.class)
                .hasMessageContaining("greater than zero");

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    @DisplayName("Should refund a successful payment via payment gateway")
    void refundPayment_Success() {
        Payment paid = new Payment(101L, new BigDecimal("250.00"), "TXN-REFUND-1", PaymentStatus.SUCCESS, "IDEM-REF", null);
        paid.setId(10L);
        paid.setUserId(5L);
        paid.setCurrency("USD");

        Payment refunded = new Payment(101L, new BigDecimal("250.00"), "TXN-REFUND-1", PaymentStatus.REFUNDED, "IDEM-REF", "Refunded");
        refunded.setId(10L);
        refunded.setUserId(5L);

        when(paymentRepository.findById(10L)).thenReturn(Optional.of(paid));
        when(paymentGateway.refund(any(GatewayRefundRequest.class))).thenReturn(
                new GatewayRefundResponse(true, "REF-123", "TXN-REFUND-1", "SANDBOX", "Refund processed", LocalDateTime.now())
        );
        when(paymentRepository.save(any(Payment.class))).thenReturn(refunded);

        PaymentResponse response = paymentService.refundPayment(10L, "Guest cancelled", 5L, "GUEST");

        assertThat(response.getPaymentStatus()).isEqualTo(PaymentStatus.REFUNDED);
        verify(paymentGateway, times(1)).refund(any(GatewayRefundRequest.class));
    }

    @Test
    @DisplayName("Should throw PaymentNotFoundException when payment ID does not exist")
    void getPaymentById_NotFound() {
        when(paymentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> paymentService.getPaymentById(999L, 1L, "GUEST"))
                .isInstanceOf(PaymentNotFoundException.class);
    }
}
