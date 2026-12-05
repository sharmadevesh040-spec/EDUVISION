package com.eduvision.exception;

import org.springframework.http.HttpStatus;

/** A quiz/assignment submission arrived after its deadline (HTTP 409). */
public class AssignmentDeadlineExceededException extends EduVisionException {

    public AssignmentDeadlineExceededException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
