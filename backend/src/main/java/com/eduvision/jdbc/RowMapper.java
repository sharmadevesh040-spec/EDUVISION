package com.eduvision.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;

/** Tiny row mapper abstraction so the DAO layer stays plain JDBC (no JdbcTemplate). */
@FunctionalInterface
public interface RowMapper<T> {

    T map(ResultSet resultSet) throws SQLException;
}
