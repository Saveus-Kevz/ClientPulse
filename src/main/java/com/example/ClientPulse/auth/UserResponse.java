package com.example.ClientPulse.auth;

import com.example.ClientPulse.user.Role;

import java.util.UUID;

public record UserResponse(UUID id, String email, Role role) {
}
