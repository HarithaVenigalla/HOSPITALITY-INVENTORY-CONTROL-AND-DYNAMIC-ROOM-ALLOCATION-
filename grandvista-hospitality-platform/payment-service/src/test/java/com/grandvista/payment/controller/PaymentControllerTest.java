package com.grandvista.payment.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.grandvista.payment.dto.PaymentResponse;
import com.grandvista.payment.dto.ProcessPaymentRequest;
import com.grandvista.payment.entity.PaymentStatus;
import com.grandvista.payment.exception.DuplicatePaymentException;
import com.grandvista.payment.exception.GlobalExceptionHandler;
import com.grandvista.payment.exception.PaymentNotFoundException;
import com.grandvista.payment.service.PaymentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// NEW: Payment Gateway Integration Controller Tests
@WebMvcTest(PaymentController.class)
@Import(GlobalExceptionHandler.class)
@TestPropertySource(locations = "classpath:application-test.properties")
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private PaymentService paymentService;

    @Test
    @DisplayName("POST /api/v1/payments processes payment and returns 201 Created")
    void createPayment_Success_Returns201() throws Exception {
        ProcessPaymentRequest req = new ProcessPaymentRequest(10L, 2L, new BigDecimal("250.00"), "PAY-KEY-1", "CARD", "USD", false);

        PaymentResponse resp = new PaymentResponse(
                1L, 10L, 2L, new BigDecimal("250.00"), "TXN-1001",
                PaymentStatus.SUCCESS, "CARD", "USD", "ORD-SBX-1001",
                "SANDBOX", "Payment authorized", LocalDateTime.now(), LocalDateTime.now()
        );
        when(paymentService.processPayment(any(ProcessPaymentRequest.class))).thenReturn(resp);

        mockMvc.perform(post("/api/v1/payments")
                        .header("X-User-Id", "2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentId").value(1))
                .andExpect(jsonPath("$.paymentStatus").value("SUCCESS"))
                .andExpect(jsonPath("$.gatewayOrderId").value("ORD-SBX-1001"))
                .andExpect(jsonPath("$.transactionId").value("TXN-1001"));
    }

    @Test
    @DisplayName("GET /api/v1/payments/{id} returns 404 Not Found when payment does not exist")
    void getPaymentById_NotFound_Returns404() throws Exception {
        when(paymentService.getPaymentById(eq(999L), eq(2L), eq("GUEST")))
                .thenThrow(new PaymentNotFoundException("Payment not found with ID: 999"));

        mockMvc.perform(get("/api/v1/payments/999")
                        .header("X-User-Id", "2")
                        .header("X-User-Role", "GUEST"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("POST /api/v1/payments returns 409 Conflict for duplicate payment on paid booking")
    void createPayment_Duplicate_Returns409() throws Exception {
        ProcessPaymentRequest req = new ProcessPaymentRequest(10L, 2L, new BigDecimal("250.00"), "PAY-KEY-DUP", "CARD", "USD", false);
        when(paymentService.processPayment(any(ProcessPaymentRequest.class)))
                .thenThrow(new DuplicatePaymentException("Booking ID 10 is already paid"));

        mockMvc.perform(post("/api/v1/payments")
                        .header("X-User-Id", "2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("POST /api/v1/payments returns 400 Bad Request for invalid payment amount")
    void createPayment_InvalidAmount_Returns400() throws Exception {
        ProcessPaymentRequest req = new ProcessPaymentRequest(10L, 2L, new BigDecimal("0.00"), "PAY-KEY-ZERO", "CARD", "USD", false);

        mockMvc.perform(post("/api/v1/payments")
                        .header("X-User-Id", "2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
