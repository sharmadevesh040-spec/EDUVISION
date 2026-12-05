package com.eduvision.exception;

import org.springframework.http.HttpStatus;

/** An AR marker id uses characters or a shape the scanner cannot decode (HTTP 400). */
public class InvalidMarkerFormatException extends EduVisionException {

    public InvalidMarkerFormatException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
