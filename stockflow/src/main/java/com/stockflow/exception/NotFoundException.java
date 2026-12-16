package com.stockflow.exception;

/** Becomes HTTP 404. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String what, long id) {
        super(what + " " + id + " does not exist");
    }
}
