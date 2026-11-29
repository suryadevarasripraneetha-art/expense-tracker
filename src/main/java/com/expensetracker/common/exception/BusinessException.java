package com.expensetracker.common.exception;

import org.springframework.http.HttpStatus;

/**
 * A rule of the application was broken, e.g. "email already registered".
 * Carries the HTTP status to return (400 Bad Request by default).
 */
public class BusinessException extends RuntimeException {

    private final HttpStatus status;

    public BusinessException(String message) {
        this(HttpStatus.BAD_REQUEST, message);
    }

    public BusinessException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
