package com.eduvision.exception;

import org.springframework.http.HttpStatus;

/** The request conflicts with current state, e.g. a duplicate email (HTTP 409). */
public class ConflictException extends EduVisionException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
