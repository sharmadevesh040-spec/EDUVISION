package com.eduvision.exception;

import org.springframework.http.HttpStatus;

/** The caller's role is not permitted for this operation (HTTP 403). */
public class UnauthorizedRoleException extends EduVisionException {

    public UnauthorizedRoleException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }
}
