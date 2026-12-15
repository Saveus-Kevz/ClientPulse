package com.example.ClientPulse.auth;

import com.example.ClientPulse.common.DuplicateEmailException;
import com.example.ClientPulse.security.JwtService;
import com.example.ClientPulse.security.TokenClaims;
import com.example.ClientPulse.user.Role;
import com.example.ClientPulse.user.User;
import com.example.ClientPulse.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuthServiceTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtService jwtService;

    @Test
    void registerPersistsUserWithHashedPasswordAndReturnsToken() {
        AuthResponse response = authService.register(
                new RegisterRequest("  Jane.Doe@Example.COM ", "password123"));

        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresInSeconds()).isEqualTo(3600);
        assertThat(response.user().id()).isNotNull();
        assertThat(response.user().email()).isEqualTo("jane.doe@example.com");
        assertThat(response.user().role()).isEqualTo(Role.USER);

        TokenClaims claims = jwtService.parseToken(response.accessToken());
        assertThat(claims.userId()).isEqualTo(response.user().id());
        assertThat(claims.email()).isEqualTo("jane.doe@example.com");
        assertThat(claims.role()).isEqualTo(Role.USER);

        User stored = userRepository.findByEmailIgnoreCase("JANE.DOE@EXAMPLE.COM").orElseThrow();
        assertThat(stored.getId()).isEqualTo(response.user().id());
        assertThat(stored.getPasswordHash()).isNotEqualTo("password123");
        assertThat(stored.getPasswordHash()).startsWith("$2");
    }

    @Test
    void duplicateEmailIgnoringCaseIsRejected() {
        authService.register(new RegisterRequest("duplicate@example.com", "password123"));

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("DUPLICATE@example.com", "password456")))
                .isInstanceOf(DuplicateEmailException.class)
                .hasMessage("Email already registered");
    }

    @Test
    void loginReturnsTokenForValidCredentials() {
        authService.register(new RegisterRequest("login@example.com", "password123"));

        AuthResponse response = authService.login(
                new LoginRequest("  LOGIN@example.com ", "password123"));

        assertThat(response.accessToken()).isNotBlank();
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.user().email()).isEqualTo("login@example.com");
        assertThat(response.user().role()).isEqualTo(Role.USER);
    }

    @Test
    void loginWithWrongPasswordUsesGenericError() {
        authService.register(new RegisterRequest("wrong@example.com", "password123"));

        assertThatThrownBy(() -> authService.login(
                new LoginRequest("wrong@example.com", "wrong-password")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Invalid email or password");
    }

    @Test
    void loginWithUnknownEmailUsesGenericError() {
        assertThatThrownBy(() -> authService.login(
                new LoginRequest("nobody@example.com", "password123")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Invalid email or password");
    }
}
