package com.grandvista.booking.repository;

import com.grandvista.booking.entity.Booking;
import com.grandvista.booking.entity.BookingStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@TestPropertySource(locations = "classpath:application-test.properties")
class BookingRepositoryTest {

    @Autowired
    private BookingRepository bookingRepository;

    @Test
    @DisplayName("Should save and find booking by idempotency key")
    void saveAndFindByIdempotencyKey() {
        Booking booking = new Booking(1L, 10L, LocalDate.now().plusDays(1), LocalDate.now().plusDays(3),
                new BigDecimal("200.00"), BookingStatus.CONFIRMED, "KEY-12345", "HOLD-TOKEN-1");
        bookingRepository.save(booking);

        Optional<Booking> found = bookingRepository.findByIdempotencyKey("KEY-12345");
        assertThat(found).isPresent();
        assertThat(found.get().getGuestId()).isEqualTo(1L);
        assertThat(found.get().getBookingStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    @DisplayName("Should find bookings by guest ID")
    void findByGuestId() {
        Booking b1 = new Booking(5L, 10L, LocalDate.now().plusDays(1), LocalDate.now().plusDays(3),
                new BigDecimal("200.00"), BookingStatus.CONFIRMED, "KEY-A", "HOLD-A");
        Booking b2 = new Booking(5L, 12L, LocalDate.now().plusDays(5), LocalDate.now().plusDays(7),
                new BigDecimal("400.00"), BookingStatus.CONFIRMED, "KEY-B", "HOLD-B");
        Booking b3 = new Booking(9L, 10L, LocalDate.now().plusDays(10), LocalDate.now().plusDays(12),
                new BigDecimal("150.00"), BookingStatus.CONFIRMED, "KEY-C", "HOLD-C");

        bookingRepository.saveAll(List.of(b1, b2, b3));

        List<Booking> guestBookings = bookingRepository.findByGuestIdOrderByCreatedAtDesc(5L);
        assertThat(guestBookings).hasSize(2);
    }
}

