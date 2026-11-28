package com.grandvista.booking.service;

import com.grandvista.booking.client.PaymentClient;
import com.grandvista.booking.client.RoomClient;
import com.grandvista.booking.dto.BookingRequest;
import com.grandvista.booking.dto.BookingResponse;
import com.grandvista.booking.dto.PaymentRequest;
import com.grandvista.booking.dto.PaymentResponse;
import com.grandvista.booking.dto.RoomDetailDto;
import com.grandvista.booking.dto.RoomHoldRequest;
import com.grandvista.booking.dto.RoomHoldResponse;
import com.grandvista.booking.entity.Booking;
import com.grandvista.booking.entity.BookingStatus;
import com.grandvista.booking.exception.DuplicateBookingException;
import com.grandvista.booking.exception.RoomNotFoundException;
import com.grandvista.booking.exception.RoomUnavailableException;
import com.grandvista.booking.exception.ServiceUnavailableException;
import com.grandvista.booking.repository.BookingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private RoomClient roomClient;

    @Mock
    private PaymentClient paymentClient;

    @InjectMocks
    private BookingOrchestratorService orchestratorService;

    private final LocalDate checkIn = LocalDate.now().plusDays(2);
    private final LocalDate checkOut = LocalDate.now().plusDays(5);
    private RoomDetailDto activeRoom;

    @BeforeEach
    void setUp() {
        activeRoom = new RoomDetailDto();
        activeRoom.setId(10L);
        activeRoom.setHotelName("Grand Vista Oceanfront");
        activeRoom.setRoomNumber("101");
        activeRoom.setActive(true);
    }

    @Test
    @DisplayName("Test Case 1: Complete booking workflow success -> booking CONFIRMED")
    void executeBookingWorkflow_Success() {
        BookingRequest request = new BookingRequest(10L, checkIn, checkOut, "IDEM-KEY-001");

        when(bookingRepository.findByIdempotencyKey("IDEM-KEY-001")).thenReturn(Optional.empty());
        when(roomClient.verifyRoomExists(10L)).thenReturn(activeRoom);
        when(bookingRepository.findOverlappingBookings(eq(10L), eq(checkIn), eq(checkOut), anyCollection()))
                .thenReturn(Collections.emptyList());

        RoomHoldResponse holdResponse = new RoomHoldResponse();
        holdResponse.setHoldToken("HOLD-TOKEN-123");
        holdResponse.setTotalPrice(new BigDecimal("300.00"));
        when(roomClient.createHold(any(RoomHoldRequest.class))).thenReturn(holdResponse);

        Booking pendingBooking = new Booking(1L, 10L, checkIn, checkOut, new BigDecimal("300.00"),
                BookingStatus.PENDING_PAYMENT, "IDEM-KEY-001", "HOLD-TOKEN-123");
        pendingBooking.setId(101L);
        when(bookingRepository.save(any(Booking.class))).thenReturn(pendingBooking);

        PaymentResponse paymentResponse = new PaymentResponse(
                501L, 101L, new BigDecimal("300.00"), "TXN-99999", "SUCCESS", "Approved", LocalDateTime.now()
        );
        when(paymentClient.processPayment(any(PaymentRequest.class))).thenReturn(paymentResponse);

        BookingResponse response = orchestratorService.executeBookingWorkflow(request, 1L);

        assertThat(response).isNotNull();
        assertThat(response.getBookingStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(response.getPaymentReference()).isEqualTo("TXN-99999");

        verify(roomClient, times(1)).verifyRoomExists(10L);
        verify(roomClient, times(1)).confirmHold("HOLD-TOKEN-123", 101L);
        verify(roomClient, never()).releaseHold(any());
    }

    @Test
    @DisplayName("Test Case 2: Overlapping dates for same room -> RoomUnavailableException")
    void executeBookingWorkflow_OverlappingBooking_ThrowsRoomUnavailable() {
        BookingRequest request = new BookingRequest(10L, checkIn, checkOut, "IDEM-OVERLAP-1");
        Booking existingOverlap = new Booking(2L, 10L, checkIn.minusDays(1), checkIn.plusDays(1),
                new BigDecimal("200.00"), BookingStatus.CONFIRMED, "OTHER-KEY", "HOLD-OTHER");

        when(bookingRepository.findByIdempotencyKey("IDEM-OVERLAP-1")).thenReturn(Optional.empty());
        when(roomClient.verifyRoomExists(10L)).thenReturn(activeRoom);
        when(bookingRepository.findOverlappingBookings(eq(10L), eq(checkIn), eq(checkOut), anyCollection()))
                .thenReturn(List.of(existingOverlap));

        assertThatThrownBy(() -> orchestratorService.executeBookingWorkflow(request, 1L))
                .isInstanceOf(RoomUnavailableException.class)
                .hasMessageContaining("already booked");

        verify(roomClient, never()).createHold(any());
        verify(paymentClient, never()).processPayment(any());
    }

    @Test
    @DisplayName("Test Case 2b: Non-existent room -> RoomNotFoundException")
    void executeBookingWorkflow_RoomNotFound_ThrowsException() {
        BookingRequest request = new BookingRequest(999L, checkIn, checkOut, "IDEM-MISSING-ROOM");

        when(bookingRepository.findByIdempotencyKey("IDEM-MISSING-ROOM")).thenReturn(Optional.empty());
        when(roomClient.verifyRoomExists(999L)).thenThrow(new RoomNotFoundException("Room not found with ID: 999"));

        assertThatThrownBy(() -> orchestratorService.executeBookingWorkflow(request, 1L))
                .isInstanceOf(RoomNotFoundException.class)
                .hasMessageContaining("999");

        verify(roomClient, never()).createHold(any());
        verify(paymentClient, never()).processPayment(any());
    }

    @Test
    @DisplayName("Test Case 3: Invalid dates (check-in >= check-out or in the past) -> IllegalArgumentException")
    void executeBookingWorkflow_InvalidDates_ThrowsException() {
        BookingRequest sameDayRequest = new BookingRequest(10L, checkIn, checkIn, "IDEM-BAD-DATE-1");
        when(bookingRepository.findByIdempotencyKey("IDEM-BAD-DATE-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orchestratorService.executeBookingWorkflow(sameDayRequest, 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("after check-in date");

        BookingRequest pastRequest = new BookingRequest(10L, LocalDate.now().minusDays(1), checkOut, "IDEM-BAD-DATE-2");
        when(bookingRepository.findByIdempotencyKey("IDEM-BAD-DATE-2")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orchestratorService.executeBookingWorkflow(pastRequest, 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("past");

        verify(roomClient, never()).verifyRoomExists(any());
    }

    @Test
    @DisplayName("Test Case 4: Payment failure compensation -> booking PAYMENT_FAILED -> hold RELEASED")
    void executeBookingWorkflow_PaymentFailure_TriggersCompensation() {
        BookingRequest request = new BookingRequest(10L, checkIn, checkOut, "IDEM-KEY-FAIL-001");

        when(bookingRepository.findByIdempotencyKey("IDEM-KEY-FAIL-001")).thenReturn(Optional.empty());
        when(roomClient.verifyRoomExists(10L)).thenReturn(activeRoom);
        when(bookingRepository.findOverlappingBookings(eq(10L), eq(checkIn), eq(checkOut), anyCollection()))
                .thenReturn(Collections.emptyList());

        RoomHoldResponse holdResponse = new RoomHoldResponse();
        holdResponse.setHoldToken("HOLD-TOKEN-FAIL");
        holdResponse.setTotalPrice(new BigDecimal("300.00"));
        when(roomClient.createHold(any(RoomHoldRequest.class))).thenReturn(holdResponse);

        Booking pendingBooking = new Booking(1L, 10L, checkIn, checkOut, new BigDecimal("300.00"),
                BookingStatus.PENDING_PAYMENT, "IDEM-KEY-FAIL-001", "HOLD-TOKEN-FAIL");
        pendingBooking.setId(102L);
        when(bookingRepository.save(any(Booking.class))).thenReturn(pendingBooking);

        PaymentResponse failedPayment = new PaymentResponse(
                null, 102L, new BigDecimal("300.00"), null, "FAILED", "Card declined: insufficient funds", LocalDateTime.now()
        );
        when(paymentClient.processPayment(any(PaymentRequest.class))).thenReturn(failedPayment);

        BookingResponse response = orchestratorService.executeBookingWorkflow(request, 1L);

        assertThat(response).isNotNull();
        assertThat(response.getBookingStatus()).isEqualTo(BookingStatus.PAYMENT_FAILED);

        verify(roomClient, times(1)).releaseHold("HOLD-TOKEN-FAIL");
        verify(roomClient, never()).confirmHold(any(), any());
    }

    @Test
    @DisplayName("Test Case 5: Idempotency -> duplicate request returns existing booking without re-running hold or payment")
    void executeBookingWorkflow_IdempotentDuplicateRequest() {
        BookingRequest request = new BookingRequest(10L, checkIn, checkOut, "EXISTING-IDEM-KEY");

        Booking existingBooking = new Booking(1L, 10L, checkIn, checkOut, new BigDecimal("300.00"),
                BookingStatus.CONFIRMED, "EXISTING-IDEM-KEY", "HOLD-111");
        existingBooking.setId(99L);
        existingBooking.setPaymentReference("TXN-ALREADY-DONE");

        when(bookingRepository.findByIdempotencyKey("EXISTING-IDEM-KEY")).thenReturn(Optional.of(existingBooking));

        BookingResponse response = orchestratorService.executeBookingWorkflow(request, 1L);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(99L);
        assertThat(response.getMessage()).contains("Idempotent response");

        verify(roomClient, never()).verifyRoomExists(any());
        verify(roomClient, never()).createHold(any());
        verify(paymentClient, never()).processPayment(any());
    }

    @Test
    @DisplayName("Test Case 5b: Reusing idempotencyKey for different booking parameters throws DuplicateBookingException")
    void executeBookingWorkflow_IdempotencyKeyMismatch_ThrowsConflict() {
        BookingRequest request = new BookingRequest(11L, checkIn, checkOut, "EXISTING-IDEM-KEY");

        Booking existingBooking = new Booking(1L, 10L, checkIn, checkOut, new BigDecimal("300.00"),
                BookingStatus.CONFIRMED, "EXISTING-IDEM-KEY", "HOLD-111");
        when(bookingRepository.findByIdempotencyKey("EXISTING-IDEM-KEY")).thenReturn(Optional.of(existingBooking));

        assertThatThrownBy(() -> orchestratorService.executeBookingWorkflow(request, 1L))
                .isInstanceOf(DuplicateBookingException.class);
    }

    @Test
    @DisplayName("Payment Service unavailable triggers compensation and rethrows ServiceUnavailableException")
    void executeBookingWorkflow_PaymentServiceUnavailable_Compensates() {
        BookingRequest request = new BookingRequest(10L, checkIn, checkOut, "IDEM-DOWN");

        when(bookingRepository.findByIdempotencyKey("IDEM-DOWN")).thenReturn(Optional.empty());
        when(roomClient.verifyRoomExists(10L)).thenReturn(activeRoom);
        when(bookingRepository.findOverlappingBookings(eq(10L), eq(checkIn), eq(checkOut), anyCollection()))
                .thenReturn(Collections.emptyList());

        RoomHoldResponse holdResponse = new RoomHoldResponse();
        holdResponse.setHoldToken("HOLD-DOWN");
        holdResponse.setTotalPrice(new BigDecimal("300.00"));
        when(roomClient.createHold(any(RoomHoldRequest.class))).thenReturn(holdResponse);

        Booking pendingBooking = new Booking(1L, 10L, checkIn, checkOut, new BigDecimal("300.00"),
                BookingStatus.PENDING_PAYMENT, "IDEM-DOWN", "HOLD-DOWN");
        pendingBooking.setId(105L);
        when(bookingRepository.save(any(Booking.class))).thenReturn(pendingBooking);

        when(paymentClient.processPayment(any(PaymentRequest.class)))
                .thenThrow(new ServiceUnavailableException("Payment service unavailable", new RuntimeException()));

        assertThatThrownBy(() -> orchestratorService.executeBookingWorkflow(request, 1L))
                .isInstanceOf(ServiceUnavailableException.class);

        verify(roomClient, times(1)).releaseHold("HOLD-DOWN");
    }
}
