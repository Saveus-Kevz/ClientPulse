package com.example.ClientPulse.security;

import com.example.ClientPulse.user.Role;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.security.WeakKeyException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET =
            "TestSecretKeyThatIsAtLeast32BytesLongForHS256UnitTesting!";

    @Test
    void roundTripsIdentityAndExpiryClaims() {
        JwtService jwtService = new JwtService(SECRET, Duration.ofHours(1));
        UUID userId = UUID.randomUUID();

        String token = jwtService.generateToken(userId, "jane@example.com", Role.ADMIN);
        TokenClaims claims = jwtService.parseToken(token);

        assertThat(claims.userId()).isEqualTo(userId);
        assertThat(claims.email()).isEqualTo("jane@example.com");
        assertThat(claims.role()).isEqualTo(Role.ADMIN);
        assertThat(claims.issuedAt()).isNotNull();
        assertThat(claims.expiresAt()).isAfter(claims.issuedAt());
        assertThat(Duration.between(claims.issuedAt(), claims.expiresAt()))
                .isBetween(Duration.ofMinutes(59), Duration.ofMinutes(61));
    }

    @Test
    void rejectsExpiredToken() {
        JwtService expiredIssuer = new JwtService(SECRET, Duration.ofSeconds(-1));
        String token = expiredIssuer.generateToken(UUID.randomUUID(), "jane@example.com", Role.USER);

        JwtService verifier = new JwtService(SECRET, Duration.ofHours(1));

        assertThatThrownBy(() -> verifier.parseToken(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void rejectsTokenWithTamperedSignature() {
        JwtService jwtService = new JwtService(SECRET, Duration.ofHours(1));
        String token = jwtService.generateToken(UUID.randomUUID(), "jane@example.com", Role.USER);

        int signatureStart = token.lastIndexOf('.') + 1;
        char original = token.charAt(signatureStart);
        char replacement = original == 'A' ? 'B' : 'A';
        String tampered = token.substring(0, signatureStart)
                + replacement
                + token.substring(signatureStart + 1);

        assertThatThrownBy(() -> jwtService.parseToken(tampered))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsSecretShorterThan256Bits() {
        assertThatThrownBy(() -> new JwtService("too-short-for-hs256", Duration.ofHours(1)))
                .isInstanceOf(WeakKeyException.class)
                .hasMessageContaining("32");
    }
}
