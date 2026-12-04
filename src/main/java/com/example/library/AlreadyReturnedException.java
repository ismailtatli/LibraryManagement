package com.example.library;

public final class AlreadyReturnedException extends LibraryException {
    public AlreadyReturnedException(String message) {
        super(message);
    }
}
