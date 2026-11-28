package com.grandvista.room.repository;

import com.grandvista.room.entity.RoomHold;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface RoomHoldRepository extends JpaRepository<RoomHold, Long> {

        Optional<RoomHold> findByHoldToken(String holdToken);

        @Query("SELECT h FROM RoomHold h WHERE h.roomId = :roomId " +
                        "AND h.status = 'ACTIVE' " +
                        "AND h.expiresAt > :now " +
                        "AND h.checkInDate < :checkOutDate " +
                        "AND h.checkOutDate > :checkInDate")
        List<RoomHold> findOverlappingActiveHolds(
                        @Param("roomId") Long roomId,
                        @Param("checkInDate") LocalDate checkInDate,
                        @Param("checkOutDate") LocalDate checkOutDate,
                        @Param("now") LocalDateTime now);

        @Query("SELECT COUNT(h) FROM RoomHold h WHERE h.roomId = :roomId " +
                        "AND h.status = 'ACTIVE' " +
                        "AND h.expiresAt > :now " +
                        "AND h.checkInDate < :checkOutDate " +
                        "AND h.checkOutDate > :checkInDate")
        long countOverlappingActiveHolds(
                        @Param("roomId") Long roomId,
                        @Param("checkInDate") LocalDate checkInDate,
                        @Param("checkOutDate") LocalDate checkOutDate,
                        @Param("now") LocalDateTime now);
}
