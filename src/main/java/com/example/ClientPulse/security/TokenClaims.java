package com.example.ClientPulse.security;

import com.example.ClientPulse.user.Role;

import java.time.Instant;
import java.util.UUID;

/**
 * Verified claims extracted from a bearer token.
 */
public record TokenClaims(UUID userId, String email, Role role, Instant issuedAt, Instant expiresAt) {
}
