package com.problemspace.common;

import org.springframework.http.HttpStatus;

/** One field of a request can't be accepted, for a reason that annotations on the request can't check. */
public class InvalidFieldException extends RuntimeException {

    private final HttpStatus status;
    private final String field;

    public InvalidFieldException(HttpStatus status, String field, String message) {
        super(message);
        this.status = status;
        this.field = field;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getField() {
        return field;
    }
}
