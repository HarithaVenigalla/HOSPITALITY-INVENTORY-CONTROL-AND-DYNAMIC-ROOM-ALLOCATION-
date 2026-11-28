package com.grandvista.payment.repository;

import com.grandvista.payment.entity.Payment;
import com.grandvista.payment.entity.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByIdempotencyKey(String idempotencyKey);
    List<Payment> findByBookingId(Long bookingId);
    Optional<Payment> findByTransactionReference(String transactionReference);

    // NEW: Payment Gateway Integration
    Optional<Payment> findByGatewayOrderId(String gatewayOrderId);

    // NEW: Payment Gateway Integration
    boolean existsByBookingIdAndPaymentStatus(Long bookingId, PaymentStatus paymentStatus);

    // NEW: Payment Gateway Integration
    Optional<Payment> findFirstByBookingIdAndPaymentStatusOrderByTimestampDesc(Long bookingId, PaymentStatus paymentStatus);
}
