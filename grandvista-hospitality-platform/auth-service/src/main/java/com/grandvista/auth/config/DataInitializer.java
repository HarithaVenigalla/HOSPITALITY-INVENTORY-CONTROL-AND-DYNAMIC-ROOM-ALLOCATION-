package com.grandvista.auth.config;

import com.grandvista.auth.entity.Role;
import com.grandvista.auth.entity.User;
import com.grandvista.auth.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        // Seed default administrator if not present
        if (!userRepository.existsByEmail("admin@grandvista.com")) {
            User admin = new User();
            admin.setFullName("Platform Administrator");
            admin.setEmail("admin@grandvista.com");
            admin.setPassword(passwordEncoder.encode("Admin@123"));
            admin.setRole(Role.ADMIN);
            userRepository.save(admin);
            logger.info("Initialized default administrator account: admin@grandvista.com / Admin@123");
        }

        // Seed default guest user for quick demonstration
        if (!userRepository.existsByEmail("guest@grandvista.com")) {
            User guest = new User();
            guest.setFullName("John Guest");
            guest.setEmail("guest@grandvista.com");
            guest.setPassword(passwordEncoder.encode("Guest@123"));
            guest.setRole(Role.GUEST);
            userRepository.save(guest);
            logger.info("Initialized default guest account: guest@grandvista.com / Guest@123");
        }
    }
}

