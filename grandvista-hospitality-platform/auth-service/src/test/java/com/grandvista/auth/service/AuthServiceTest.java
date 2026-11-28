package com.grandvista.auth.service;

import com.grandvista.auth.dto.AuthResponse;
import com.grandvista.auth.dto.LoginRequest;
import com.grandvista.auth.dto.RegisterRequest;
import com.grandvista.auth.dto.UserResponse;
import com.grandvista.auth.entity.Role;
import com.grandvista.auth.entity.User;
import com.grandvista.auth.exception.InvalidCredentialsException;
import com.grandvista.auth.exception.UserAlreadyExistsException;
import com.grandvista.auth.repository.UserRepository;
import com.grandvista.auth.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtil jwtUtil;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, jwtUtil);
    }

    @Test
    @DisplayName("Should successfully register a new guest user")
    void register_Success() {
        RegisterRequest request = new RegisterRequest("Test User", "test@test.com", "Password@123", Role.GUEST);

        when(userRepository.existsByEmail("test@test.com")).thenReturn(false);
        when(passwordEncoder.encode("Password@123")).thenReturn("encodedPassword");

        User savedUser = new User(1L, "Test User", "test@test.com", "encodedPassword", Role.GUEST);
        when(userRepository.save(any(User.class))).thenReturn(savedUser);

        UserResponse response = authService.register(request);

        assertThat(response).isNotNull();
        assertThat(response.getEmail()).isEqualTo("test@test.com");
        assertThat(response.getRole()).isEqualTo(Role.GUEST);
        verify(userRepository, times(1)).save(any(User.class));
    }

    @Test
    @DisplayName("Should throw exception when registering existing email")
    void register_DuplicateEmail_ThrowsException() {
        RegisterRequest request = new RegisterRequest("Test User", "test@test.com", "Password@123", Role.GUEST);
        when(userRepository.existsByEmail("test@test.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(UserAlreadyExistsException.class)
                .hasMessageContaining("already exists");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should successfully authenticate valid credentials and generate JWT")
    void login_Success() {
        LoginRequest request = new LoginRequest("test@test.com", "Password@123");
        User user = new User(1L, "Test User", "test@test.com", "encodedPassword", Role.GUEST);

        when(userRepository.findByEmail("test@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Password@123", "encodedPassword")).thenReturn(true);
        when(jwtUtil.generateToken(user)).thenReturn("mocked.jwt.token");
        when(jwtUtil.getExpirationMs()).thenReturn(86400000L);

        AuthResponse response = authService.login(request);

        assertThat(response).isNotNull();
        assertThat(response.getAccessToken()).isEqualTo("mocked.jwt.token");
        assertThat(response.getEmail()).isEqualTo("test@test.com");
        assertThat(response.getRole()).isEqualTo(Role.GUEST);
    }

    @Test
    @DisplayName("Should throw InvalidCredentialsException when password does not match")
    void login_WrongPassword_ThrowsException() {
        LoginRequest request = new LoginRequest("test@test.com", "WrongPassword");
        User user = new User(1L, "Test User", "test@test.com", "encodedPassword", Role.GUEST);

        when(userRepository.findByEmail("test@test.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("WrongPassword", "encodedPassword")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessageContaining("Invalid email or password");
    }

    @Test
    @DisplayName("Should throw InvalidCredentialsException when email is not found")
    void login_UnknownEmail_ThrowsException() {
        LoginRequest request = new LoginRequest("unknown@test.com", "Password@123");
        when(userRepository.findByEmail("unknown@test.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessageContaining("Invalid email or password");
    }
}

