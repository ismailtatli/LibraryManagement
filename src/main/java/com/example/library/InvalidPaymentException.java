package com.example.library;

public final class InvalidPaymentException extends LibraryException {
    public InvalidPaymentException(String message) {
        super(message);
    }
}
