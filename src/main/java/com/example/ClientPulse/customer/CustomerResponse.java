package com.example.ClientPulse.customer;

import java.time.Instant;
import java.util.UUID;

public record CustomerResponse(
        UUID id,
        String name,
        String email,
        String phone,
        CustomerStatus status,
        String notes,
        Instant createdAt,
        Instant updatedAt
) {
}
