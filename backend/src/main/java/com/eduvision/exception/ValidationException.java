package com.eduvision.exception;

import org.springframework.http.HttpStatus;

/** A business-level validation rule failed (HTTP 400). */
public class ValidationException extends EduVisionException {

    public ValidationException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
