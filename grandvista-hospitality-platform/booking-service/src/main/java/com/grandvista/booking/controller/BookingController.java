package com.grandvista.booking.controller;

import com.grandvista.booking.dto.BookingRequest;
import com.grandvista.booking.dto.BookingResponse;
import com.grandvista.booking.service.BookingOrchestratorService;
import com.grandvista.booking.service.BookingService;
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

import java.util.List;

@RestController
@RequestMapping("/api/v1/bookings")
public class BookingController {

    private final BookingOrchestratorService orchestratorService;
    private final BookingService bookingService;

    public BookingController(BookingOrchestratorService orchestratorService, BookingService bookingService) {
        this.orchestratorService = orchestratorService;
        this.bookingService = bookingService;
    }

    @PostMapping
    public ResponseEntity<BookingResponse> createBooking(
            @Valid @RequestBody BookingRequest request,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader
    ) {
        Long guestId = (userIdHeader != null && !userIdHeader.isBlank())
                ? Long.parseLong(userIdHeader)
                : 1L; // Fallback for direct testing if header not set

        BookingResponse response = orchestratorService.executeBookingWorkflow(request, guestId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/my-bookings")
    public ResponseEntity<List<BookingResponse>> getMyBookings(
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader
    ) {
        Long guestId = (userIdHeader != null && !userIdHeader.isBlank())
                ? Long.parseLong(userIdHeader)
                : 1L;

        return ResponseEntity.ok(bookingService.getBookingsByGuest(guestId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<BookingResponse> getBookingById(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @RequestHeader(value = "X-User-Role", required = false) String userRoleHeader
    ) {
        Long requesterId = (userIdHeader != null && !userIdHeader.isBlank()) ? Long.parseLong(userIdHeader) : null;
        return ResponseEntity.ok(bookingService.getBookingById(id, requesterId, userRoleHeader));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<BookingResponse> cancelBooking(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) String userIdHeader,
            @RequestHeader(value = "X-User-Role", required = false) String userRoleHeader
    ) {
        Long requesterId = (userIdHeader != null && !userIdHeader.isBlank()) ? Long.parseLong(userIdHeader) : null;
        return ResponseEntity.ok(bookingService.cancelBooking(id, requesterId, userRoleHeader));
    }

    @GetMapping("/admin/all")
    public ResponseEntity<List<BookingResponse>> getAllBookingsAdmin() {
        return ResponseEntity.ok(bookingService.getAllBookings());
    }
}

