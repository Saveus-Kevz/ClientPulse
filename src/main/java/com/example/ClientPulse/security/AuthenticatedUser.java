package com.example.ClientPulse.security;

import com.example.ClientPulse.user.Role;

import java.util.UUID;

/**
 * Authentication principal populated from a valid JWT.
 */
public record AuthenticatedUser(UUID id, String email, Role role) {
}
