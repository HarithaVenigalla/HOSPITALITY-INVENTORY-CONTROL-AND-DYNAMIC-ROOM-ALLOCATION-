package com.grandvista.booking.service;

import com.grandvista.booking.client.PaymentClient;
import com.grandvista.booking.client.RoomClient;
import com.grandvista.booking.dto.BookingResponse;
import com.grandvista.booking.entity.Booking;
import com.grandvista.booking.entity.BookingStatus;
import com.grandvista.booking.exception.BookingException;
import com.grandvista.booking.exception.ForbiddenAccessException;
import com.grandvista.booking.exception.ResourceNotFoundException;
import com.grandvista.booking.repository.BookingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final BookingOrchestratorService orchestratorService;
    private final RoomClient roomClient;
    // NEW: Payment Gateway Integration - Support refund on booking cancellation
    private final PaymentClient paymentClient;

    public BookingService(BookingRepository bookingRepository,
                          BookingOrchestratorService orchestratorService,
                          RoomClient roomClient,
                          PaymentClient paymentClient) {
        this.bookingRepository = bookingRepository;
        this.orchestratorService = orchestratorService;
        this.roomClient = roomClient;
        this.paymentClient = paymentClient;
    }

    @Transactional(readOnly = true)
    public BookingResponse getBookingById(Long id, Long requesterId, String requesterRole) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with ID: " + id));

        boolean isAdmin = "ADMIN".equalsIgnoreCase(requesterRole) || "ROLE_ADMIN".equalsIgnoreCase(requesterRole);
        if (!isAdmin && requesterId != null && !requesterId.equals(booking.getGuestId())) {
            throw new ForbiddenAccessException("Access denied: You are not authorized to view this booking.");
        }

        return orchestratorService.toResponse(booking, "Booking retrieved successfully");
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getBookingsByGuest(Long guestId) {
        return bookingRepository.findByGuestIdOrderByCreatedAtDesc(guestId).stream()
                .map(b -> orchestratorService.toResponse(b, null))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getAllBookings() {
        return bookingRepository.findAll().stream()
                .map(b -> orchestratorService.toResponse(b, null))
                .collect(Collectors.toList());
    }

    @Transactional
    public BookingResponse cancelBooking(Long id, Long requesterId, String requesterRole) {
        Booking booking = bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with ID: " + id));

        boolean isAdmin = "ADMIN".equalsIgnoreCase(requesterRole) || "ROLE_ADMIN".equalsIgnoreCase(requesterRole);
        if (!isAdmin && requesterId != null && !requesterId.equals(booking.getGuestId())) {
            throw new ForbiddenAccessException("Access denied: You cannot cancel another guest's booking.");
        }

        if (booking.getBookingStatus() == BookingStatus.CANCELLED) {
            throw new BookingException("Booking is already cancelled.");
        }

        BookingStatus previousStatus = booking.getBookingStatus();
        booking.setBookingStatus(BookingStatus.CANCELLED);
        Booking updated = bookingRepository.save(booking);

        // Release active hold if present, and cancel confirmed reservation + refund payment if previously confirmed
        if (booking.getHoldToken() != null) {
            roomClient.releaseHold(booking.getHoldToken());
        }
        if (previousStatus == BookingStatus.CONFIRMED) {
            // NEW: Automatic Room Availability Validation - Free confirmed room inventory
            roomClient.cancelReservation(booking.getId());
            // NEW: Payment Gateway Integration - Refund payment on cancellation
            paymentClient.refundPaymentByBooking(booking.getId(), "Booking cancelled");
        }

        return orchestratorService.toResponse(updated, "Booking cancelled successfully.");
    }
}
