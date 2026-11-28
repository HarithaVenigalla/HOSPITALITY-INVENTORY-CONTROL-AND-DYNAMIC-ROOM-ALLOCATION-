package com.grandvista.room.service;

import com.grandvista.room.dto.AvailabilityRequest;
import com.grandvista.room.dto.HoldRequest;
import com.grandvista.room.dto.HoldResponse;
import com.grandvista.room.dto.RoomDto;
import com.grandvista.room.dto.RoomRequest;
import com.grandvista.room.entity.Room;
import com.grandvista.room.entity.RoomHold;
import com.grandvista.room.entity.RoomReservation;
import com.grandvista.room.exception.RoomNotFoundException;
import com.grandvista.room.exception.RoomUnavailableException;
import com.grandvista.room.repository.RoomHoldRepository;
import com.grandvista.room.repository.RoomRepository;
import com.grandvista.room.repository.RoomReservationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class RoomService {

    private static final Logger logger = LoggerFactory.getLogger(RoomService.class);

    private final RoomRepository roomRepository;
    private final RoomHoldRepository holdRepository;
    private final RoomReservationRepository reservationRepository;
    private final DynamicPricingService dynamicPricingService;

    @Value("${grandvista.room.hold-duration-minutes:10}")
    private int holdDurationMinutes;

    public RoomService(RoomRepository roomRepository,
                       RoomHoldRepository holdRepository,
                       RoomReservationRepository reservationRepository,
                       DynamicPricingService dynamicPricingService) {
        this.roomRepository = roomRepository;
        this.holdRepository = holdRepository;
        this.reservationRepository = reservationRepository;
        this.dynamicPricingService = dynamicPricingService;
    }

    @Transactional(readOnly = true)
    public List<RoomDto> getAllRooms() {
        return roomRepository.findByActiveTrue().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public RoomDto getRoomById(Long id) {
        Room room = roomRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new RoomNotFoundException("Room not found with ID: " + id));
        return toDto(room);
    }

    @Transactional
    public RoomDto createRoom(RoomRequest request) {
        if (roomRepository.findByRoomNumber(request.getRoomNumber()).isPresent()) {
            throw new IllegalArgumentException("Room number " + request.getRoomNumber() + " already exists");
        }

        Room room = new Room();
        room.setHotelName(request.getHotelName().trim());
        room.setRoomNumber(request.getRoomNumber().trim());
        room.setRoomType(request.getRoomType());
        room.setCapacity(request.getCapacity());
        room.setBasePrice(request.getBasePrice());
        room.setCurrentPrice(request.getBasePrice());
        room.setActive(true);

        Room saved = roomRepository.save(room);
        logger.info("Created new room: {} ({}) at {}", saved.getRoomNumber(), saved.getRoomType(), saved.getHotelName());
        return toDto(saved);
    }

    @Transactional
    public RoomDto updateRoom(Long id, RoomRequest request) {
        Room room = roomRepository.findById(id)
                .orElseThrow(() -> new RoomNotFoundException("Room not found with ID: " + id));

        room.setHotelName(request.getHotelName().trim());
        room.setRoomType(request.getRoomType());
        room.setCapacity(request.getCapacity());
        room.setBasePrice(request.getBasePrice());

        Room updated = roomRepository.save(room);
        return toDto(updated);
    }

    @Transactional
    public RoomDto updatePrice(Long id, BigDecimal newPrice) {
        Room room = roomRepository.findById(id)
                .orElseThrow(() -> new RoomNotFoundException("Room not found with ID: " + id));

        room.setCurrentPrice(newPrice);
        Room updated = roomRepository.save(room);
        logger.info("Updated room {} price to {}", room.getRoomNumber(), newPrice);
        return toDto(updated);
    }

    @Transactional
    public void deactivateRoom(Long id) {
        Room room = roomRepository.findById(id)
                .orElseThrow(() -> new RoomNotFoundException("Room not found with ID: " + id));
        room.setActive(false);
        roomRepository.save(room);
        logger.info("Deactivated room with ID: {}", id);
    }

    @Transactional(readOnly = true)
    public List<RoomDto> searchAvailableRooms(AvailabilityRequest request) {
        validateDateRange(request.getCheckInDate(), request.getCheckOutDate());

        List<Room> allRooms = roomRepository.findByActiveTrue();
        List<RoomDto> availableRooms = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        for (Room room : allRooms) {
            // Apply optional filters
            if (request.getHotelName() != null && !request.getHotelName().isBlank()) {
                if (!room.getHotelName().equalsIgnoreCase(request.getHotelName().trim())) {
                    continue;
                }
            }
            if (request.getGuests() != null && room.getCapacity() < request.getGuests()) {
                continue;
            }
            if (request.getRoomType() != null && !room.getRoomType().equals(request.getRoomType())) {
                continue;
            }

            // Check confirmed reservations overlap
            long confirmedCount = reservationRepository.countOverlappingReservations(
                    room.getId(), request.getCheckInDate(), request.getCheckOutDate());
            if (confirmedCount > 0) {
                continue;
            }

            // Check active holds overlap
            long activeHoldCount = holdRepository.countOverlappingActiveHolds(
                    room.getId(), request.getCheckInDate(), request.getCheckOutDate(), now);
            if (activeHoldCount > 0) {
                continue;
            }

            // Room is available -> calculate dynamic price
            BigDecimal dynamicPrice = dynamicPricingService.calculateDynamicPrice(
                    room, request.getCheckInDate(), request.getCheckOutDate());

            RoomDto dto = toDto(room);
            dto.setCurrentPrice(dynamicPrice);
            availableRooms.add(dto);
        }

        return availableRooms;
    }

    @Transactional
    public synchronized HoldResponse createRoomHold(HoldRequest request) {
        validateDateRange(request.getCheckInDate(), request.getCheckOutDate());

        Room room = roomRepository.findByIdAndActiveTrue(request.getRoomId())
                .orElseThrow(() -> new RoomNotFoundException("Room not found or inactive with ID: " + request.getRoomId()));

        LocalDateTime now = LocalDateTime.now();

        // Concurrency Check: verify no overlapping reservations or active holds
        long confirmedOverlaps = reservationRepository.countOverlappingReservations(
                room.getId(), request.getCheckInDate(), request.getCheckOutDate());
        if (confirmedOverlaps > 0) {
            throw new RoomUnavailableException("Room " + room.getRoomNumber() + " is already booked for the selected dates.");
        }

        long holdOverlaps = holdRepository.countOverlappingActiveHolds(
                room.getId(), request.getCheckInDate(), request.getCheckOutDate(), now);
        if (holdOverlaps > 0) {
            throw new RoomUnavailableException("Room " + room.getRoomNumber() + " is currently on hold by another customer. Please try again shortly.");
        }

        // Calculate nights and dynamic price
        long nights = ChronoUnit.DAYS.between(request.getCheckInDate(), request.getCheckOutDate());
        BigDecimal pricePerNight = dynamicPricingService.calculateDynamicPrice(
                room, request.getCheckInDate(), request.getCheckOutDate());
        BigDecimal totalPrice = pricePerNight.multiply(BigDecimal.valueOf(nights));

        String holdToken = UUID.randomUUID().toString();
        LocalDateTime expiresAt = now.plusMinutes(holdDurationMinutes);

        RoomHold hold = new RoomHold(
                holdToken,
                room.getId(),
                request.getCheckInDate(),
                request.getCheckOutDate(),
                pricePerNight,
                totalPrice,
                expiresAt
        );

        holdRepository.save(hold);
        logger.info("Created temporary hold [{}] on room {} for dates {} to {} expiring at {}",
                holdToken, room.getRoomNumber(), request.getCheckInDate(), request.getCheckOutDate(), expiresAt);

        return new HoldResponse(
                holdToken,
                room.getId(),
                room.getHotelName(),
                room.getRoomNumber(),
                request.getCheckInDate(),
                request.getCheckOutDate(),
                pricePerNight,
                totalPrice,
                nights,
                expiresAt,
                "ACTIVE"
        );
    }

    @Transactional
    public void confirmHold(String holdToken, Long bookingId) {
        RoomHold hold = holdRepository.findByHoldToken(holdToken)
                .orElseThrow(() -> new RoomUnavailableException("Hold token not found: " + holdToken));

        if (!"ACTIVE".equals(hold.getStatus())) {
            throw new RoomUnavailableException("Hold is not active. Current status: " + hold.getStatus());
        }

        if (hold.isExpired()) {
            hold.setStatus("EXPIRED");
            holdRepository.save(hold);
            throw new RoomUnavailableException("Room hold expired at " + hold.getExpiresAt());
        }

        // Create confirmed reservation
        RoomReservation reservation = new RoomReservation(
                hold.getRoomId(),
                bookingId,
                hold.getCheckInDate(),
                hold.getCheckOutDate(),
                hold.getTotalPrice()
        );
        reservationRepository.save(reservation);

        hold.setStatus("CONFIRMED");
        holdRepository.save(hold);

        logger.info("Successfully confirmed hold [{}] into booking reservation id {}", holdToken, bookingId);
    }

    @Transactional
    public void releaseHold(String holdToken) {
        holdRepository.findByHoldToken(holdToken).ifPresent(hold -> {
            if ("ACTIVE".equals(hold.getStatus())) {
                hold.setStatus("RELEASED");
                holdRepository.save(hold);
                logger.info("Released room hold: {}", holdToken);
            }
        });
    }

    // NEW: Automatic Room Availability Validation - Free confirmed reservation dates on booking cancellation
    @Transactional
    public void cancelReservationByBookingId(Long bookingId) {
        reservationRepository.findByBookingId(bookingId).ifPresent(reservation -> {
            if ("CONFIRMED".equals(reservation.getStatus())) {
                reservation.setStatus("CANCELLED");
                reservationRepository.save(reservation);
                logger.info("Cancelled confirmed room reservation for booking ID: {}", bookingId);
            }
        });
    }

    private void validateDateRange(LocalDate checkInDate, LocalDate checkOutDate) {
        if (checkInDate == null || checkOutDate == null) {
            throw new IllegalArgumentException("Check-in and check-out dates are mandatory");
        }
        if (!checkOutDate.isAfter(checkInDate)) {
            throw new IllegalArgumentException("Check-out date must be strictly after check-in date");
        }
        if (checkInDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Check-in date cannot be in the past");
        }
    }

    private RoomDto toDto(Room room) {
        return new RoomDto(
                room.getId(),
                room.getHotelName(),
                room.getRoomNumber(),
                room.getRoomType(),
                room.getCapacity(),
                room.getBasePrice(),
                room.getCurrentPrice(),
                room.getActive()
        );
    }
}

