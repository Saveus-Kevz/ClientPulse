package com.example.ClientPulse.common;

/**
 * Raised when registration targets an email that already exists.
 */
public class DuplicateEmailException extends RuntimeException {

    public DuplicateEmailException(String message) {
        super(message);
    }
}
