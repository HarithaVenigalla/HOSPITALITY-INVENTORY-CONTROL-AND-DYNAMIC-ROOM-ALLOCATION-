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
import com.grandvista.booking.exception.BookingException;
import com.grandvista.booking.exception.DuplicateBookingException;
import com.grandvista.booking.exception.RoomUnavailableException;
import com.grandvista.booking.exception.ServiceUnavailableException;
import com.grandvista.booking.repository.BookingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
public class BookingOrchestratorService {

    private static final Logger logger = LoggerFactory.getLogger(BookingOrchestratorService.class);

    private final BookingRepository bookingRepository;
    private final RoomClient roomClient;
    private final PaymentClient paymentClient;

    public BookingOrchestratorService(BookingRepository bookingRepository,
                                      RoomClient roomClient,
                                      PaymentClient paymentClient) {
        this.bookingRepository = bookingRepository;
        this.roomClient = roomClient;
        this.paymentClient = paymentClient;
    }

    /**
     * Executes the end-to-end distributed booking saga workflow:
     * 1. Idempotency safety check
     * 2. Date validation (valid, non-past, check-in < check-out)
     * 3. Room existence check via Room Service
     * 4. Room availability & date-overlap validation
     * 5. Room hold acquisition (temporary hold with expiry)
     * 6. Booking creation in PENDING_PAYMENT status
     * 7. Payment processing through Payment Service -> Payment Gateway
     * 8. Confirmation or Compensation (release room hold on payment failure)
     */
    public BookingResponse executeBookingWorkflow(BookingRequest request, Long guestId) {
        // Step 1: Strengthened Idempotency safety check
        // NEW: Strengthened Idempotent Booking Protection
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<Booking> existing = bookingRepository.findByIdempotencyKey(request.getIdempotencyKey());
            if (existing.isPresent()) {
                Booking existingBooking = existing.get();
                if (!matchesIdempotentRequest(existingBooking, request, guestId)) {
                    throw new DuplicateBookingException("Idempotency key [" + request.getIdempotencyKey()
                            + "] has already been used for a different booking request.");
                }
                logger.info("Duplicate booking request detected for key [{}]. Returning existing booking {}.",
                        request.getIdempotencyKey(), existingBooking.getId());
                return toResponse(existingBooking, "Existing booking returned (Idempotent response)");
            }
        }

        // Step 2: Automatic Date Validation
        // NEW: Automatic Date Validation
        validateDates(request.getCheckInDate(), request.getCheckOutDate());

        // Step 3: Automatic Room Existence Validation
        // NEW: Automatic Room Existence Validation
        RoomDetailDto verifiedRoom = roomClient.verifyRoomExists(request.getRoomId());

        // Step 4: Automatic Room Availability & Date-Overlap Validation
        // NEW: Automatic Room Availability Validation
        List<Booking> overlappingBookings = bookingRepository.findOverlappingBookings(
                request.getRoomId(),
                request.getCheckInDate(),
                request.getCheckOutDate(),
                List.of(BookingStatus.CONFIRMED, BookingStatus.PENDING_PAYMENT)
        );
        if (!overlappingBookings.isEmpty()) {
            String roomLabel = (verifiedRoom != null && verifiedRoom.getRoomNumber() != null)
                    ? verifiedRoom.getRoomNumber()
                    : String.valueOf(request.getRoomId());
            logger.warn("Room {} is unavailable for dates {} to {} due to {} overlapping booking(s)",
                    request.getRoomId(), request.getCheckInDate(), request.getCheckOutDate(), overlappingBookings.size());
            throw new RoomUnavailableException("Room " + roomLabel + " is already booked for overlapping dates ("
                    + request.getCheckInDate() + " to " + request.getCheckOutDate() + ").");
        }

        // Step 5: Acquire temporary room hold from Room Service
        logger.info("Step 5: Requesting room hold for room {} by guest {}", request.getRoomId(), guestId);
        RoomHoldRequest holdRequest = new RoomHoldRequest(request.getRoomId(), request.getCheckInDate(), request.getCheckOutDate());
        RoomHoldResponse holdResponse = roomClient.createHold(holdRequest);

        if (holdResponse == null || holdResponse.getHoldToken() == null) {
            throw new RoomUnavailableException("Unable to acquire hold on room. Please select another room or dates.");
        }

        String holdToken = holdResponse.getHoldToken();

        // Step 6: Create Booking record with PENDING_PAYMENT
        Booking booking = new Booking(
                guestId,
                request.getRoomId(),
                request.getCheckInDate(),
                request.getCheckOutDate(),
                holdResponse.getTotalPrice(),
                BookingStatus.PENDING_PAYMENT,
                request.getIdempotencyKey(),
                holdToken
        );

        try {
            booking = bookingRepository.save(booking);
        } catch (DataIntegrityViolationException ex) {
            // Concurrent request with the same idempotencyKey raced past the initial lookup
            roomClient.releaseHold(holdToken);
            if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
                Optional<Booking> raced = bookingRepository.findByIdempotencyKey(request.getIdempotencyKey());
                if (raced.isPresent() && matchesIdempotentRequest(raced.get(), request, guestId)) {
                    return toResponse(raced.get(), "Existing booking returned (Idempotent response)");
                }
            }
            throw new DuplicateBookingException("Duplicate booking request detected for idempotency key: " + request.getIdempotencyKey());
        }

        logger.info("Step 6: Created booking ID {} in PENDING_PAYMENT status", booking.getId());

        // Step 7: Initiate payment through Payment Service -> Payment Gateway
        try {
            logger.info("Step 7: Initiating payment of ${} for booking ID {}",
                    booking.getTotalPrice(), booking.getId());

            String paymentMethod = (request.getPaymentMethod() != null && !request.getPaymentMethod().isBlank())
                    ? request.getPaymentMethod().trim().toUpperCase()
                    : "CARD";

            PaymentRequest paymentRequest = new PaymentRequest(
                    booking.getId(),
                    guestId,
                    booking.getTotalPrice(),
                    request.getIdempotencyKey(),
                    paymentMethod,
                    "USD",
                    request.getSimulatePaymentFailure()
            );

            PaymentResponse paymentResponse = paymentClient.processPayment(paymentRequest);

            // Step 8: Evaluate payment outcome and finalize or compensate
            if (paymentResponse != null && "SUCCESS".equalsIgnoreCase(paymentResponse.getPaymentStatus())) {
                logger.info("Step 8A: Payment SUCCESS for booking ID {}. Confirming reservation.", booking.getId());
                booking.setBookingStatus(BookingStatus.CONFIRMED);
                booking.setPaymentReference(paymentResponse.getTransactionReference());
                booking = bookingRepository.save(booking);

                // Confirm hold in Room Service
                roomClient.confirmHold(holdToken, booking.getId());

                return toResponse(booking, "Booking successfully confirmed! Payment processed.", verifiedRoom);
            } else {
                String failureReason = paymentResponse != null ? paymentResponse.getMessage() : "Payment rejected";
                logger.warn("Step 8B: Payment FAILED for booking ID {}. Initiating compensation: {}",
                        booking.getId(), failureReason);

                booking.setBookingStatus(BookingStatus.PAYMENT_FAILED);
                booking = bookingRepository.save(booking);

                // Compensation: release temporary room hold
                roomClient.releaseHold(holdToken);

                return toResponse(booking, "Booking failed: Payment was declined (" + failureReason + "). Room hold released.", verifiedRoom);
            }

        } catch (ServiceUnavailableException | DuplicateBookingException ex) {
            logger.error("Step 8C: Payment error for booking ID {}: {}", booking.getId(), ex.getMessage());
            booking.setBookingStatus(BookingStatus.PAYMENT_FAILED);
            bookingRepository.save(booking);
            roomClient.releaseHold(holdToken);
            throw ex;
        } catch (Exception ex) {
            logger.error("Step 8D: Unexpected exception during payment processing for booking ID {}: {}",
                    booking.getId(), ex.getMessage(), ex);

            booking.setBookingStatus(BookingStatus.PAYMENT_FAILED);
            bookingRepository.save(booking);

            // Compensation: release hold
            roomClient.releaseHold(holdToken);

            throw new BookingException("Payment processing encountered an error: " + ex.getMessage() + ". Room hold has been released.", ex);
        }
    }

    private boolean matchesIdempotentRequest(Booking existing, BookingRequest request, Long guestId) {
        return Objects.equals(existing.getGuestId(), guestId)
                && Objects.equals(existing.getRoomId(), request.getRoomId())
                && Objects.equals(existing.getCheckInDate(), request.getCheckInDate())
                && Objects.equals(existing.getCheckOutDate(), request.getCheckOutDate());
    }

    private void validateDates(LocalDate checkInDate, LocalDate checkOutDate) {
        if (checkInDate == null || checkOutDate == null) {
            throw new IllegalArgumentException("Check-in and check-out dates cannot be null");
        }
        if (!checkOutDate.isAfter(checkInDate)) {
            throw new IllegalArgumentException("Check-out date must be after check-in date");
        }
        if (checkInDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Check-in date cannot be in the past");
        }
    }

    public BookingResponse toResponse(Booking booking, String message) {
        RoomDetailDto room = roomClient.getRoom(booking.getRoomId());
        return toResponse(booking, message, room);
    }

    private BookingResponse toResponse(Booking booking, String message, RoomDetailDto room) {
        String hotelName = room != null ? room.getHotelName() : "Grand Vista Property";
        String roomNumber = room != null ? room.getRoomNumber() : "Room #" + booking.getRoomId();

        return new BookingResponse(
                booking.getId(),
                booking.getGuestId(),
                booking.getRoomId(),
                hotelName,
                roomNumber,
                booking.getCheckInDate(),
                booking.getCheckOutDate(),
                booking.getTotalPrice(),
                booking.getBookingStatus(),
                booking.getIdempotencyKey(),
                booking.getPaymentReference(),
                message,
                booking.getCreatedAt()
        );
    }
}
