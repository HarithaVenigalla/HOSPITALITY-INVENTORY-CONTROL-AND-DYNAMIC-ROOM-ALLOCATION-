package com.grandvista.room.controller;

import com.grandvista.room.dto.AvailabilityRequest;
import com.grandvista.room.dto.HoldRequest;
import com.grandvista.room.dto.HoldResponse;
import com.grandvista.room.dto.RoomDto;
import com.grandvista.room.dto.RoomPricingRequest;
import com.grandvista.room.dto.RoomRequest;
import com.grandvista.room.entity.RoomType;
import com.grandvista.room.service.RoomService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/rooms")
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    // ==========================================
    // Public / Guest Endpoints
    // ==========================================

    @GetMapping
    public ResponseEntity<List<RoomDto>> getAllRooms() {
        return ResponseEntity.ok(roomService.getAllRooms());
    }

    @GetMapping("/{id}")
    public ResponseEntity<RoomDto> getRoomById(@PathVariable Long id) {
        return ResponseEntity.ok(roomService.getRoomById(id));
    }

    @GetMapping("/search")
    public ResponseEntity<List<RoomDto>> searchAvailableRooms(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkInDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOutDate,
            @RequestParam(required = false) String hotelName,
            @RequestParam(required = false) Integer guests,
            @RequestParam(required = false) RoomType roomType
    ) {
        AvailabilityRequest request = new AvailabilityRequest(checkInDate, checkOutDate, hotelName, guests, roomType);
        return ResponseEntity.ok(roomService.searchAvailableRooms(request));
    }

    // ==========================================
    // Admin Endpoints
    // ==========================================

    @PostMapping("/admin")
    public ResponseEntity<RoomDto> createRoom(@Valid @RequestBody RoomRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(roomService.createRoom(request));
    }

    @PutMapping("/admin/{id}")
    public ResponseEntity<RoomDto> updateRoom(@PathVariable Long id, @Valid @RequestBody RoomRequest request) {
        return ResponseEntity.ok(roomService.updateRoom(id, request));
    }

    @PutMapping("/admin/{id}/price")
    public ResponseEntity<RoomDto> updatePrice(@PathVariable Long id, @Valid @RequestBody RoomPricingRequest request) {
        return ResponseEntity.ok(roomService.updatePrice(id, request.getPrice()));
    }

    @DeleteMapping("/admin/{id}")
    public ResponseEntity<Map<String, String>> deactivateRoom(@PathVariable Long id) {
        roomService.deactivateRoom(id);
        return ResponseEntity.ok(Map.of("message", "Room deactivated successfully", "roomId", id.toString()));
    }

    // ==========================================
    // Internal Service-to-Service Endpoints
    // ==========================================

    @PostMapping("/internal/hold")
    public ResponseEntity<HoldResponse> createRoomHold(@Valid @RequestBody HoldRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(roomService.createRoomHold(request));
    }

    @PostMapping("/internal/hold/{holdToken}/confirm")
    public ResponseEntity<Map<String, String>> confirmHold(
            @PathVariable String holdToken,
            @RequestParam Long bookingId
    ) {
        roomService.confirmHold(holdToken, bookingId);
        return ResponseEntity.ok(Map.of("message", "Hold confirmed into reservation", "holdToken", holdToken));
    }

    @PostMapping("/internal/hold/{holdToken}/release")
    public ResponseEntity<Map<String, String>> releaseHold(@PathVariable String holdToken) {
        roomService.releaseHold(holdToken);
        return ResponseEntity.ok(Map.of("message", "Hold released successfully", "holdToken", holdToken));
    }

    // NEW: Automatic Room Availability Validation - Cancel confirmed reservation on booking cancel
    @PostMapping("/internal/reservation/{bookingId}/cancel")
    public ResponseEntity<Map<String, String>> cancelReservation(@PathVariable Long bookingId) {
        roomService.cancelReservationByBookingId(bookingId);
        return ResponseEntity.ok(Map.of("message", "Reservation cancelled successfully", "bookingId", bookingId.toString()));
    }
}

