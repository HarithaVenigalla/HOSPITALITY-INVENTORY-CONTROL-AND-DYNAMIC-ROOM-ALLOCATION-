package com.grandvista.booking.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.grandvista.booking.dto.BookingRequest;
import com.grandvista.booking.dto.BookingResponse;
import com.grandvista.booking.entity.BookingStatus;
import com.grandvista.booking.exception.DuplicateBookingException;
import com.grandvista.booking.exception.GlobalExceptionHandler;
import com.grandvista.booking.exception.RoomNotFoundException;
import com.grandvista.booking.exception.RoomUnavailableException;
import com.grandvista.booking.service.BookingOrchestratorService;
import com.grandvista.booking.service.BookingService;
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
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// NEW: Automatic Booking Validation HTTP Status Code Verification
@WebMvcTest(BookingController.class)
@Import(GlobalExceptionHandler.class)
@TestPropertySource(locations = "classpath:application-test.properties")
class BookingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private BookingOrchestratorService orchestratorService;

    @MockBean
    private BookingService bookingService;

    @Test
    @DisplayName("POST /api/v1/bookings returns 201 Created on confirmed booking")
    void createBooking_Success_Returns201() throws Exception {
        LocalDate checkIn = LocalDate.now().plusDays(2);
        LocalDate checkOut = LocalDate.now().plusDays(4);
        BookingRequest req = new BookingRequest(1L, checkIn, checkOut, "KEY-201");

        BookingResponse resp = new BookingResponse(
                10L, 2L, 1L, "Grand Vista Oceanfront", "101",
                checkIn, checkOut, new BigDecimal("240.00"),
                BookingStatus.CONFIRMED, "KEY-201", "TXN-12345",
                "Booking successfully confirmed!", LocalDateTime.now()
        );
        when(orchestratorService.executeBookingWorkflow(any(BookingRequest.class), eq(2L))).thenReturn(resp);

        mockMvc.perform(post("/api/v1/bookings")
                        .header("X-User-Id", "2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookingStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentReference").value("TXN-12345"));
    }

    @Test
    @DisplayName("POST /api/v1/bookings returns 404 Not Found when room does not exist")
    void createBooking_RoomNotFound_Returns404() throws Exception {
        BookingRequest req = new BookingRequest(999L, LocalDate.now().plusDays(2), LocalDate.now().plusDays(4), "KEY-404");
        when(orchestratorService.executeBookingWorkflow(any(BookingRequest.class), eq(2L)))
                .thenThrow(new RoomNotFoundException("Room not found with ID: 999"));

        mockMvc.perform(post("/api/v1/bookings")
                        .header("X-User-Id", "2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("POST /api/v1/bookings returns 409 Conflict when room is unavailable")
    void createBooking_RoomUnavailable_Returns409() throws Exception {
        BookingRequest req = new BookingRequest(1L, LocalDate.now().plusDays(2), LocalDate.now().plusDays(4), "KEY-409");
        when(orchestratorService.executeBookingWorkflow(any(BookingRequest.class), eq(2L)))
                .thenThrow(new RoomUnavailableException("Room 101 is already booked for overlapping dates"));

        mockMvc.perform(post("/api/v1/bookings")
                        .header("X-User-Id", "2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("POST /api/v1/bookings returns 409 Conflict when idempotencyKey collides")
    void createBooking_DuplicateKeyMismatch_Returns409() throws Exception {
        BookingRequest req = new BookingRequest(1L, LocalDate.now().plusDays(2), LocalDate.now().plusDays(4), "KEY-DUP");
        when(orchestratorService.executeBookingWorkflow(any(BookingRequest.class), eq(2L)))
                .thenThrow(new DuplicateBookingException("Idempotency key already used"));

        mockMvc.perform(post("/api/v1/bookings")
                        .header("X-User-Id", "2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("POST /api/v1/bookings returns 400 Bad Request for past check-in date")
    void createBooking_PastDate_Returns400() throws Exception {
        BookingRequest req = new BookingRequest(1L, LocalDate.now().minusDays(2), LocalDate.now().plusDays(1), "KEY-PAST");

        mockMvc.perform(post("/api/v1/bookings")
                        .header("X-User-Id", "2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
