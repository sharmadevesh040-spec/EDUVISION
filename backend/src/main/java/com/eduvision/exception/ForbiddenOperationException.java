package com.eduvision.exception;

import org.springframework.http.HttpStatus;

/** The caller is authenticated but may not perform this operation (HTTP 403). */
public class ForbiddenOperationException extends EduVisionException {

    public ForbiddenOperationException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }
}
