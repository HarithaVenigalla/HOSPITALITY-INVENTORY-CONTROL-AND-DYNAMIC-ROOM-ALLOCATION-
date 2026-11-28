package com.grandvista.room.service;

import com.grandvista.room.entity.Room;
import com.grandvista.room.entity.RoomType;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DynamicPricingServiceTest {

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private RoomReservationRepository reservationRepository;

    @InjectMocks
    private DynamicPricingService pricingService;

    private Room sampleRoom;
    private final LocalDate checkIn = LocalDate.now().plusDays(1);
    private final LocalDate checkOut = LocalDate.now().plusDays(4);

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(pricingService, "minMultiplier", 0.80);
        ReflectionTestUtils.setField(pricingService, "maxMultiplier", 2.50);
        ReflectionTestUtils.setField(pricingService, "demandFactor", 0.50);

        sampleRoom = new Room(1L, "Grand Vista Oceanfront", "101", RoomType.STANDARD, 2, new BigDecimal("100.00"), new BigDecimal("100.00"), true);
    }

    @Test
    @DisplayName("When occupancy is 0%, dynamic price should equal base price (multiplier 1.0)")
    void calculateDynamicPrice_ZeroOccupancy() {
        when(roomRepository.countByHotelNameIgnoreCaseAndActiveTrue("Grand Vista Oceanfront")).thenReturn(10L);
        when(reservationRepository.countDistinctBookedRoomsInHotel(eq("Grand Vista Oceanfront"), any(), any())).thenReturn(0L);

        BigDecimal price = pricingService.calculateDynamicPrice(sampleRoom, checkIn, checkOut);

        // 100 * (1 + 0 * 0.5) = 100.00
        assertThat(price).isEqualByComparingTo("100.00");
    }

    @Test
    @DisplayName("When occupancy is 50%, dynamic price should increase by 25%")
    void calculateDynamicPrice_FiftyPercentOccupancy() {
        when(roomRepository.countByHotelNameIgnoreCaseAndActiveTrue("Grand Vista Oceanfront")).thenReturn(10L);
        when(reservationRepository.countDistinctBookedRoomsInHotel(eq("Grand Vista Oceanfront"), any(), any())).thenReturn(5L);

        BigDecimal price = pricingService.calculateDynamicPrice(sampleRoom, checkIn, checkOut);

        // 100 * (1 + 0.50 * 0.50) = 100 * 1.25 = 125.00
        assertThat(price).isEqualByComparingTo("125.00");
    }

    @Test
    @DisplayName("When occupancy is 100%, dynamic price should increase by 50%")
    void calculateDynamicPrice_HundredPercentOccupancy() {
        when(roomRepository.countByHotelNameIgnoreCaseAndActiveTrue("Grand Vista Oceanfront")).thenReturn(10L);
        when(reservationRepository.countDistinctBookedRoomsInHotel(eq("Grand Vista Oceanfront"), any(), any())).thenReturn(10L);

        BigDecimal price = pricingService.calculateDynamicPrice(sampleRoom, checkIn, checkOut);

        // 100 * (1 + 1.00 * 0.50) = 100 * 1.50 = 150.00
        assertThat(price).isEqualByComparingTo("150.00");
    }

    @Test
    @DisplayName("Price calculation should never exceed max multiplier boundary")
    void calculateDynamicPrice_EnforcesMaxMultiplier() {
        ReflectionTestUtils.setField(pricingService, "demandFactor", 3.00); // artificially high
        ReflectionTestUtils.setField(pricingService, "maxMultiplier", 2.00);

        when(roomRepository.countByHotelNameIgnoreCaseAndActiveTrue("Grand Vista Oceanfront")).thenReturn(10L);
        when(reservationRepository.countDistinctBookedRoomsInHotel(eq("Grand Vista Oceanfront"), any(), any())).thenReturn(10L);

        BigDecimal price = pricingService.calculateDynamicPrice(sampleRoom, checkIn, checkOut);

        // 100 * 2.00 (max cap) = 200.00
        assertThat(price).isEqualByComparingTo("200.00");
    }
}

