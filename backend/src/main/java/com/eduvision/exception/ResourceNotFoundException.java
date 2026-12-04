package com.eduvision.exception;

import org.springframework.http.HttpStatus;

/** A requested entity does not exist (HTTP 404). */
public class ResourceNotFoundException extends EduVisionException {

    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}
