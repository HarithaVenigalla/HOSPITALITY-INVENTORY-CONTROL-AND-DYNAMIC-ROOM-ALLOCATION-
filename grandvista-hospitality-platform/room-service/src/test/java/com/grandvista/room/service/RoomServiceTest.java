package com.grandvista.room.service;

import com.grandvista.room.dto.AvailabilityRequest;
import com.grandvista.room.dto.HoldRequest;
import com.grandvista.room.dto.HoldResponse;
import com.grandvista.room.dto.RoomDto;
import com.grandvista.room.entity.Room;
import com.grandvista.room.entity.RoomType;
import com.grandvista.room.exception.RoomUnavailableException;
import com.grandvista.room.repository.RoomHoldRepository;
import com.grandvista.room.repository.RoomRepository;
import com.grandvista.room.repository.RoomReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoomServiceTest {

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private RoomHoldRepository holdRepository;

    @Mock
    private RoomReservationRepository reservationRepository;

    @Mock
    private DynamicPricingService dynamicPricingService;

    @InjectMocks
    private RoomService roomService;

    private Room room1;
    private final LocalDate checkIn = LocalDate.now().plusDays(2);
    private final LocalDate checkOut = LocalDate.now().plusDays(5);

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(roomService, "holdDurationMinutes", 10);
        room1 = new Room(1L, "Grand Vista Oceanfront", "101", RoomType.STANDARD, 2, new BigDecimal("100.00"), new BigDecimal("100.00"), true);
    }

    @Test
    @DisplayName("Should find available rooms when no reservations or holds exist")
    void searchAvailableRooms_Success() {
        AvailabilityRequest request = new AvailabilityRequest(checkIn, checkOut, "Grand Vista Oceanfront", 2, null);

        when(roomRepository.findByActiveTrue()).thenReturn(List.of(room1));
        when(reservationRepository.countOverlappingReservations(eq(1L), eq(checkIn), eq(checkOut))).thenReturn(0L);
        when(holdRepository.countOverlappingActiveHolds(eq(1L), eq(checkIn), eq(checkOut), any())).thenReturn(0L);
        when(dynamicPricingService.calculateDynamicPrice(eq(room1), eq(checkIn), eq(checkOut))).thenReturn(new BigDecimal("100.00"));

        List<RoomDto> available = roomService.searchAvailableRooms(request);

        assertThat(available).hasSize(1);
        assertThat(available.get(0).getRoomNumber()).isEqualTo("101");
    }

    @Test
    @DisplayName("Should exclude room from search if overlapping reservation exists")
    void searchAvailableRooms_ExcludesOverlappingReservation() {
        AvailabilityRequest request = new AvailabilityRequest(checkIn, checkOut, null, null, null);

        when(roomRepository.findByActiveTrue()).thenReturn(List.of(room1));
        when(reservationRepository.countOverlappingReservations(eq(1L), eq(checkIn), eq(checkOut))).thenReturn(1L);

        List<RoomDto> available = roomService.searchAvailableRooms(request);

        assertThat(available).isEmpty();
    }

    @Test
    @DisplayName("Should create temporary hold when room is available")
    void createRoomHold_Success() {
        HoldRequest request = new HoldRequest(1L, checkIn, checkOut);

        when(roomRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(room1));
        when(reservationRepository.countOverlappingReservations(eq(1L), eq(checkIn), eq(checkOut))).thenReturn(0L);
        when(holdRepository.countOverlappingActiveHolds(eq(1L), eq(checkIn), eq(checkOut), any())).thenReturn(0L);
        when(dynamicPricingService.calculateDynamicPrice(eq(room1), eq(checkIn), eq(checkOut))).thenReturn(new BigDecimal("100.00"));

        HoldResponse response = roomService.createRoomHold(request);

        assertThat(response).isNotNull();
        assertThat(response.getHoldToken()).isNotBlank();
        assertThat(response.getRoomNumber()).isEqualTo("101");
        assertThat(response.getNumberOfNights()).isEqualTo(3);
        assertThat(response.getTotalPrice()).isEqualByComparingTo("300.00");
        verify(holdRepository, times(1)).save(any());
    }

    @Test
    @DisplayName("Should reject hold when overlapping reservation exists")
    void createRoomHold_ConflictingReservation_ThrowsException() {
        HoldRequest request = new HoldRequest(1L, checkIn, checkOut);

        when(roomRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(room1));
        when(reservationRepository.countOverlappingReservations(eq(1L), eq(checkIn), eq(checkOut))).thenReturn(1L);

        assertThatThrownBy(() -> roomService.createRoomHold(request))
                .isInstanceOf(RoomUnavailableException.class)
                .hasMessageContaining("already booked");

        verify(holdRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should reject hold when overlapping active hold exists")
    void createRoomHold_ConflictingHold_ThrowsException() {
        HoldRequest request = new HoldRequest(1L, checkIn, checkOut);

        when(roomRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(room1));
        when(reservationRepository.countOverlappingReservations(eq(1L), eq(checkIn), eq(checkOut))).thenReturn(0L);
        when(holdRepository.countOverlappingActiveHolds(eq(1L), eq(checkIn), eq(checkOut), any())).thenReturn(1L);

        assertThatThrownBy(() -> roomService.createRoomHold(request))
                .isInstanceOf(RoomUnavailableException.class)
                .hasMessageContaining("currently on hold");

        verify(holdRepository, never()).save(any());
    }
}

