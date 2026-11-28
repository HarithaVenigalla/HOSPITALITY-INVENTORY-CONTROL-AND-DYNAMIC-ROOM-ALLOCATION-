package com.grandvista.room.service;

import com.grandvista.room.entity.Room;
import com.grandvista.room.repository.RoomRepository;
import com.grandvista.room.repository.RoomReservationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

@Service
public class DynamicPricingService {

    private static final Logger logger = LoggerFactory.getLogger(DynamicPricingService.class);

    private final RoomRepository roomRepository;
    private final RoomReservationRepository reservationRepository;

    @Value("${grandvista.pricing.min-multiplier:0.80}")
    private double minMultiplier;

    @Value("${grandvista.pricing.max-multiplier:2.50}")
    private double maxMultiplier;

    @Value("${grandvista.pricing.demand-factor:0.50}")
    private double demandFactor;

    public DynamicPricingService(RoomRepository roomRepository, RoomReservationRepository reservationRepository) {
        this.roomRepository = roomRepository;
        this.reservationRepository = reservationRepository;
    }

    /**
     * Calculates the dynamic price for a room based on hotel occupancy across a date window.
     * Formula:
     *   OccupancyRate = BookedRooms / TotalRooms
     *   Multiplier = 1.0 + (OccupancyRate * DemandFactor)
     *   EffectiveMultiplier = clamp(Multiplier, MinMultiplier, MaxMultiplier)
     *   DynamicPrice = BasePrice * EffectiveMultiplier
     */
    public BigDecimal calculateDynamicPrice(Room room, LocalDate checkInDate, LocalDate checkOutDate) {
        if (room == null || room.getBasePrice() == null) {
            return BigDecimal.ZERO;
        }

        long totalRoomsInHotel = roomRepository.countByHotelNameIgnoreCaseAndActiveTrue(room.getHotelName());
        if (totalRoomsInHotel <= 0) {
            return room.getBasePrice();
        }

        long bookedRooms = reservationRepository.countDistinctBookedRoomsInHotel(
                room.getHotelName(),
                checkInDate,
                checkOutDate
        );

        double occupancyRate = (double) bookedRooms / (double) totalRoomsInHotel;
        double multiplier = 1.0 + (occupancyRate * demandFactor);

        // Enforce sensible boundary limits
        if (multiplier < minMultiplier) {
            multiplier = minMultiplier;
        } else if (multiplier > maxMultiplier) {
            multiplier = maxMultiplier;
        }

        BigDecimal dynamicPrice = room.getBasePrice()
                .multiply(BigDecimal.valueOf(multiplier))
                .setScale(2, RoundingMode.HALF_UP);

        logger.debug("Room {}: BasePrice={}, OccupancyRate={}% ({}/{}), Multiplier={}, FinalPrice={}",
                room.getRoomNumber(), room.getBasePrice(), (occupancyRate * 100),
                bookedRooms, totalRoomsInHotel, multiplier, dynamicPrice);

        return dynamicPrice;
    }

    public double getMinMultiplier() {
        return minMultiplier;
    }

    public double getMaxMultiplier() {
        return maxMultiplier;
    }

    public double getDemandFactor() {
        return demandFactor;
    }
}

