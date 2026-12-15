package com.example.ClientPulse.auth;

import com.example.ClientPulse.common.DuplicateEmailException;
import com.example.ClientPulse.security.JwtService;
import com.example.ClientPulse.user.User;
import com.example.ClientPulse.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthServiceRaceTest {

    @Test
    void uniqueConstraintViolationIsTranslatedToDuplicateEmail() {
        UserRepository userRepository = mock(UserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        JwtService jwtService = mock(JwtService.class);

        when(passwordEncoder.encode(anyString())).thenReturn("$2a$10$stub-hash");
        when(userRepository.existsByEmailIgnoreCase("race@example.com")).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));

        AuthService authService = new AuthService(userRepository, passwordEncoder, jwtService);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("race@example.com", "password123")))
                .isInstanceOf(DuplicateEmailException.class)
                .hasMessage("Email already registered");
    }
}
