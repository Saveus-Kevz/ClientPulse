package com.example.ClientPulse.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Locale;

/**
 * Payload for creating or fully replacing a customer. Blank optional values are
 * normalized to {@code null} before Bean Validation runs.
 */
public record CustomerRequest(
        @NotBlank(message = "name is required")
        @Size(max = 120, message = "name must be at most 120 characters")
        String name,

        @Email(message = "email must be a valid address")
        @Size(max = 255, message = "email must be at most 255 characters")
        String email,

        @Size(max = 30, message = "phone must be at most 30 characters")
        @Pattern(regexp = "^$|^\\+?[0-9().\\-\\s]{7,30}$",
                message = "phone must contain only digits, spaces, +, -, parentheses, and dots")
        String phone,

        CustomerStatus status,

        @Size(max = 2000, message = "notes must be at most 2000 characters")
        String notes
) {
    public CustomerRequest {
        name = trimToNull(name);
        email = normalizeEmail(email);
        phone = trimToNull(phone);
        notes = trimToNull(notes);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String normalizeEmail(String email) {
        if (email == null) {
            return null;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        return normalized.isEmpty() ? null : normalized;
    }
}
