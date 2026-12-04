package com.eduvision.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import com.eduvision.web.ApiExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Every custom exception exposes its HTTP status, and the advice renders that same status. */
class ExceptionsStatusTest {

    @Test
    void eachExceptionCarriesExpectedStatus() {
        assertStatus(new ResourceNotFoundException("missing"), HttpStatus.NOT_FOUND);
        assertStatus(new ConflictException("duplicate"), HttpStatus.CONFLICT);
        assertStatus(new ForbiddenOperationException("forbidden"), HttpStatus.FORBIDDEN);
        assertStatus(new UnauthorizedRoleException("wrong role"), HttpStatus.FORBIDDEN);
        assertStatus(new ValidationException("bad input"), HttpStatus.BAD_REQUEST);
        assertStatus(new InvalidMarkerFormatException("bad marker"), HttpStatus.BAD_REQUEST);
        assertStatus(new AssignmentDeadlineExceededException("late"), HttpStatus.CONFLICT);
        assertStatus(new ClassCapacityExceededException("full"), HttpStatus.CONFLICT);
    }

    @Test
    void handlerReturnsExceptionStatusAndSameJsonEnvelope() {
        ApiExceptionHandler handler = new ApiExceptionHandler();
        List<EduVisionException> exceptions = List.of(
                new ResourceNotFoundException("missing"),
                new ConflictException("duplicate"),
                new ForbiddenOperationException("forbidden"),
                new UnauthorizedRoleException("wrong role"),
                new ValidationException("bad input"),
                new InvalidMarkerFormatException("bad marker"),
                new AssignmentDeadlineExceededException("late"),
                new ClassCapacityExceededException("full"));

        for (EduVisionException exception : exceptions) {
            ResponseEntity<Map<String, Object>> response = handler.onEduVision(exception);
            assertEquals(exception.getStatus().value(), response.getStatusCode().value());
            Map<String, Object> body = response.getBody();
            assertNotNull(body);
            assertTrue(body.containsKey("timestamp"));
            assertEquals(exception.getStatus().value(), body.get("status"));
            assertEquals(exception.getStatus().getReasonPhrase(), body.get("error"));
            assertEquals(exception.getMessage(), body.get("message"));
        }
    }

    private void assertStatus(EduVisionException exception, HttpStatus expected) {
        assertEquals(expected, exception.getStatus());
        assertNotNull(exception.getMessage());
    }
}
