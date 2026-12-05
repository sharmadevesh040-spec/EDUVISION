package com.eduvision.exception;

import org.springframework.http.HttpStatus;

/**
 * Root of the application's typed exception hierarchy. Every subclass carries the HTTP status that
 * {@link com.eduvision.web.ApiExceptionHandler} should return, so controllers never need to build
 * {@code ResponseStatusException} instances for domain failures.
 */
public abstract class EduVisionException extends RuntimeException {

    private final HttpStatus status;

    protected EduVisionException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
