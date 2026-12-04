package com.eduvision.exception;

import org.springframework.http.HttpStatus;

/** A class has no room for another member (HTTP 409). */
public class ClassCapacityExceededException extends EduVisionException {

    public ClassCapacityExceededException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
