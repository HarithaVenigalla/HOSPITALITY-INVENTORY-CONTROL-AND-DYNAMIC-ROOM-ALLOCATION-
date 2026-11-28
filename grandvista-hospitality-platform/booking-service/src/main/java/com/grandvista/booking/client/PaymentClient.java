package com.grandvista.booking.client;

import com.grandvista.booking.dto.PaymentRequest;
import com.grandvista.booking.dto.PaymentResponse;
import com.grandvista.booking.exception.BookingException;
import com.grandvista.booking.exception.DuplicateBookingException;
import com.grandvista.booking.exception.ServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Component
public class PaymentClient {

    private static final Logger logger = LoggerFactory.getLogger(PaymentClient.class);

    private final RestTemplate restTemplate;

    @Value("${services.payment.url:http://payment-service}")
    private String paymentServiceUrl;

    public PaymentClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public PaymentResponse processPayment(PaymentRequest request) {
        String url = paymentServiceUrl + "/api/v1/payments/process";
        try {
            logger.info("Initiating payment for booking ID {}: user={}, amount={}, method={}, key={}",
                    request.getBookingId(), request.getUserId(), request.getAmount(),
                    request.getPaymentMethod(), request.getIdempotencyKey());
            ResponseEntity<PaymentResponse> response = restTemplate.postForEntity(url, request, PaymentResponse.class);
            return response.getBody();
        } catch (HttpStatusCodeException ex) {
            logger.error("Payment service returned status {}: {}", ex.getStatusCode(), ex.getResponseBodyAsString());
            if (ex.getStatusCode() == HttpStatus.CONFLICT) {
                throw new DuplicateBookingException("Duplicate payment request: " + ex.getResponseBodyAsString());
            }
            if (ex.getStatusCode() == HttpStatus.BAD_REQUEST) {
                throw new BookingException("Invalid payment request: " + ex.getResponseBodyAsString(), ex);
            }
            return new PaymentResponse(null, request.getBookingId(), request.getAmount(), null, "FAILED",
                    "Payment rejected: " + ex.getResponseBodyAsString(), java.time.LocalDateTime.now());
        } catch (ResourceAccessException ex) {
            logger.error("Payment Service unavailable: {}", ex.getMessage());
            throw new ServiceUnavailableException("Payment service is currently unavailable: " + ex.getMessage(), ex);
        } catch (Exception ex) {
            logger.error("Network / communication error with Payment Service: {}", ex.getMessage());
            throw new ServiceUnavailableException("Payment service is currently unavailable: " + ex.getMessage(), ex);
        }
    }

    public PaymentResponse getPaymentByBooking(Long bookingId) {
        String url = paymentServiceUrl + "/api/v1/payments/booking/" + bookingId;
        try {
            return restTemplate.getForObject(url, PaymentResponse.class);
        } catch (Exception ex) {
            logger.warn("Could not retrieve payment info for booking {}: {}", bookingId, ex.getMessage());
            return null;
        }
    }

    // NEW: Payment Gateway Integration - Trigger refund when a confirmed booking is cancelled
    public void refundPaymentByBooking(Long bookingId, String reason) {
        if (bookingId == null) {
            return;
        }
        String url = paymentServiceUrl + "/api/v1/payments/booking/" + bookingId + "/refund";
        try {
            logger.info("Requesting payment refund for cancelled booking ID {}", bookingId);
            restTemplate.postForEntity(url, Map.of("reason", reason != null ? reason : "Booking cancelled"), PaymentResponse.class);
        } catch (Exception ex) {
            logger.warn("Could not refund payment for booking ID {}: {}", bookingId, ex.getMessage());
        }
    }
}
