package com.eduvision.jdbc;

/** Unchecked wrapper for JDBC failures raised by the plain-JDBC DAO layer. */
public class JdbcDataAccessException extends RuntimeException {

    public JdbcDataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
