package com.stockflow.exception;

/** The request is valid, but clashes with the current state. Becomes HTTP 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
