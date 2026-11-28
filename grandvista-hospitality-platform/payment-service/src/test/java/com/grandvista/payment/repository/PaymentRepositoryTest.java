package com.grandvista.payment.repository;

import com.grandvista.payment.entity.Payment;
import com.grandvista.payment.entity.PaymentStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@TestPropertySource(locations = "classpath:application-test.properties")
class PaymentRepositoryTest {

    @Autowired
    private PaymentRepository paymentRepository;

    @Test
    @DisplayName("Should save and find payment by transaction reference")
    void saveAndFindByTransactionReference() {
        Payment payment = new Payment(10L, new BigDecimal("199.99"), "TXN-TEST-REF-1",
                PaymentStatus.SUCCESS, "IDEM-REF-1", null);
        paymentRepository.save(payment);

        Optional<Payment> found = paymentRepository.findByTransactionReference("TXN-TEST-REF-1");
        assertThat(found).isPresent();
        assertThat(found.get().getBookingId()).isEqualTo(10L);
        assertThat(found.get().getAmount()).isEqualByComparingTo("199.99");
    }

    @Test
    @DisplayName("Should find payments by booking ID")
    void findByBookingId() {
        Payment p1 = new Payment(25L, new BigDecimal("100.00"), null, PaymentStatus.FAILED, "KEY-F1", "Declined");
        Payment p2 = new Payment(25L, new BigDecimal("100.00"), "TXN-S1", PaymentStatus.SUCCESS, "KEY-S1", null);
        paymentRepository.saveAll(List.of(p1, p2));

        List<Payment> payments = paymentRepository.findByBookingId(25L);
        assertThat(payments).hasSize(2);
    }
}

