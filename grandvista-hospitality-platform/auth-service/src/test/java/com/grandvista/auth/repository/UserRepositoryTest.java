package com.grandvista.auth.repository;

import com.grandvista.auth.entity.Role;
import com.grandvista.auth.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.TestPropertySource;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@TestPropertySource(locations = "classpath:application-test.properties")
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("Should save and find user by email")
    void saveAndFindByEmail() {
        User user = new User(null, "Alice Smith", "alice@test.com", "secretHash", Role.GUEST);
        userRepository.save(user);

        Optional<User> found = userRepository.findByEmail("alice@test.com");
        assertThat(found).isPresent();
        assertThat(found.get().getFullName()).isEqualTo("Alice Smith");
        assertThat(found.get().getRole()).isEqualTo(Role.GUEST);
    }

    @Test
    @DisplayName("existsByEmail should return true for existing user and false otherwise")
    void existsByEmail() {
        User user = new User(null, "Bob Admin", "bob@test.com", "secretHash", Role.ADMIN);
        userRepository.save(user);

        assertThat(userRepository.existsByEmail("bob@test.com")).isTrue();
        assertThat(userRepository.existsByEmail("nonexistent@test.com")).isFalse();
    }
}

