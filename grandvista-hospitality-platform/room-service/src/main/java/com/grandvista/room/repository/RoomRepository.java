package com.grandvista.room.repository;

import com.grandvista.room.entity.Room;
import com.grandvista.room.entity.RoomType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RoomRepository extends JpaRepository<Room, Long> {
    List<Room> findByActiveTrue();
    Optional<Room> findByIdAndActiveTrue(Long id);
    Optional<Room> findByRoomNumber(String roomNumber);
    List<Room> findByHotelNameIgnoreCaseAndActiveTrue(String hotelName);
    List<Room> findByRoomTypeAndActiveTrue(RoomType roomType);
    long countByHotelNameIgnoreCaseAndActiveTrue(String hotelName);
}

