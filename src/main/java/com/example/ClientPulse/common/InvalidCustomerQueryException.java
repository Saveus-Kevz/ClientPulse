package com.example.ClientPulse.common;

public class InvalidCustomerQueryException extends RuntimeException {

    public InvalidCustomerQueryException(String message) {
        super(message);
    }
}
