package com.stockflow.exception;

/** Bad input that annotations on the request body cannot catch. Becomes HTTP 400. */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
