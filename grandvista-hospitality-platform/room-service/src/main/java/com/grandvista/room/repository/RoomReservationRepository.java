package com.grandvista.room.repository;

import com.grandvista.room.entity.RoomReservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface RoomReservationRepository extends JpaRepository<RoomReservation, Long> {

        Optional<RoomReservation> findByBookingId(Long bookingId);

        @Query("SELECT r FROM RoomReservation r WHERE r.roomId = :roomId " +
                        "AND r.status = 'CONFIRMED' " +
                        "AND r.checkInDate < :checkOutDate " +
                        "AND r.checkOutDate > :checkInDate")
        List<RoomReservation> findOverlappingReservations(
                        @Param("roomId") Long roomId,
                        @Param("checkInDate") LocalDate checkInDate,
                        @Param("checkOutDate") LocalDate checkOutDate);

        @Query("SELECT COUNT(r) FROM RoomReservation r WHERE r.roomId = :roomId " +
                        "AND r.status = 'CONFIRMED' " +
                        "AND r.checkInDate < :checkOutDate " +
                        "AND r.checkOutDate > :checkInDate")
        long countOverlappingReservations(
                        @Param("roomId") Long roomId,
                        @Param("checkInDate") LocalDate checkInDate,
                        @Param("checkOutDate") LocalDate checkOutDate);

        @Query("SELECT COUNT(DISTINCT r.roomId) FROM RoomReservation r " +
                        "JOIN Room room ON r.roomId = room.id " +
                        "WHERE room.hotelName = :hotelName " +
                        "AND r.status = 'CONFIRMED' " +
                        "AND r.checkInDate < :checkOutDate " +
                        "AND r.checkOutDate > :checkInDate")
        long countDistinctBookedRoomsInHotel(
                        @Param("hotelName") String hotelName,
                        @Param("checkInDate") LocalDate checkInDate,
                        @Param("checkOutDate") LocalDate checkOutDate);
}
