package com.grandvista.room.config;

import com.grandvista.room.entity.Room;
import com.grandvista.room.entity.RoomType;
import com.grandvista.room.repository.RoomRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DataInitializer.class);

    private final RoomRepository roomRepository;

    public DataInitializer(RoomRepository roomRepository) {
        this.roomRepository = roomRepository;
    }

    @Override
    public void run(String... args) {
        if (roomRepository.count() == 0) {
            List<Room> sampleRooms = List.of(
                    new Room(null, "Grand Vista Oceanfront", "101", RoomType.STANDARD, 2, new BigDecimal("120.00"), new BigDecimal("120.00"), true),
                    new Room(null, "Grand Vista Oceanfront", "102", RoomType.STANDARD, 2, new BigDecimal("120.00"), new BigDecimal("120.00"), true),
                    new Room(null, "Grand Vista Oceanfront", "201", RoomType.DELUXE, 3, new BigDecimal("200.00"), new BigDecimal("200.00"), true),
                    new Room(null, "Grand Vista Oceanfront", "202", RoomType.DELUXE, 3, new BigDecimal("200.00"), new BigDecimal("200.00"), true),
                    new Room(null, "Grand Vista Oceanfront", "301", RoomType.SUITE, 4, new BigDecimal("350.00"), new BigDecimal("350.00"), true),
                    new Room(null, "Grand Vista Mountain Lodge", "M101", RoomType.STANDARD, 2, new BigDecimal("110.00"), new BigDecimal("110.00"), true),
                    new Room(null, "Grand Vista Mountain Lodge", "M201", RoomType.DELUXE, 3, new BigDecimal("180.00"), new BigDecimal("180.00"), true)
            );

            roomRepository.saveAll(sampleRooms);
            logger.info("Initialized {} sample rooms across Grand Vista properties.", sampleRooms.size());
        }
    }
}

