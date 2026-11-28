package com.grandvista.room.repository;

import com.grandvista.room.entity.Room;
import com.grandvista.room.entity.RoomType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@TestPropertySource(locations = "classpath:application-test.properties")
class RoomRepositoryTest {

    @Autowired
    private RoomRepository roomRepository;

    @Test
    @DisplayName("Should save and find room by room number")
    void saveAndFindByRoomNumber() {
        Room room = new Room(null, "Grand Vista Oceanfront", "TEST-101", RoomType.DELUXE, 3, new BigDecimal("150.00"), new BigDecimal("150.00"), true);
        roomRepository.save(room);

        Optional<Room> found = roomRepository.findByRoomNumber("TEST-101");
        assertThat(found).isPresent();
        assertThat(found.get().getHotelName()).isEqualTo("Grand Vista Oceanfront");
        assertThat(found.get().getRoomType()).isEqualTo(RoomType.DELUXE);
    }

    @Test
    @DisplayName("Should find only active rooms")
    void findByActiveTrue() {
        Room r1 = new Room(null, "Hotel A", "A1", RoomType.STANDARD, 2, new BigDecimal("100.00"), new BigDecimal("100.00"), true);
        Room r2 = new Room(null, "Hotel A", "A2", RoomType.STANDARD, 2, new BigDecimal("100.00"), new BigDecimal("100.00"), false);
        roomRepository.saveAll(List.of(r1, r2));

        List<Room> activeRooms = roomRepository.findByActiveTrue();
        assertThat(activeRooms).extracting(Room::getRoomNumber).contains("A1").doesNotContain("A2");
    }
}

