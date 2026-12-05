package com.eduvision.jdbc;

import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;

/**
 * Read-only plain-JDBC DAO for the {@code users} table: single-row lookup, paginated listing and
 * total count. It intentionally does not expose credential fields.
 */
@Component
public class UserJdbcDao extends BaseJdbcDao<UserJdbcDao.UserRow, Long> {

    public UserJdbcDao(DataSource dataSource) {
        super(dataSource);
    }

    public record UserRow(Long id, String name, String email, String role, String grade,
                          String userType, Instant createdAt) {
    }

    @Override
    protected String tableName() {
        return "users";
    }

    @Override
    protected String idColumn() {
        return "id";
    }

    @Override
    protected RowMapper<UserRow> rowMapper() {
        return rs -> new UserRow(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("email"),
                rs.getString("role"),
                rs.getString("grade"),
                rs.getString("user_type"),
                instant(rs.getTimestamp("created_at")));
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    @Override
    protected String insertSql() {
        throw new UnsupportedOperationException("UserJdbcDao is read-only");
    }

    @Override
    protected String updateSql() {
        throw new UnsupportedOperationException("UserJdbcDao is read-only");
    }

    @Override
    protected void bindInsert(PreparedStatement statement, UserRow entity) {
        throw new UnsupportedOperationException("UserJdbcDao is read-only");
    }

    @Override
    protected void bindUpdate(PreparedStatement statement, UserRow entity) {
        throw new UnsupportedOperationException("UserJdbcDao is read-only");
    }

    @Override
    protected Long generatedKey(ResultSet resultSet, Long requestedId) throws SQLException {
        return resultSet.getLong(1);
    }

    @Override
    protected UserRow withGeneratedId(UserRow entity, Long id) {
        return new UserRow(id, entity.name(), entity.email(), entity.role(), entity.grade(),
                entity.userType(), entity.createdAt());
    }

    @Override
    public UserRow insert(UserRow entity) {
        throw new UnsupportedOperationException("UserJdbcDao is read-only");
    }

    @Override
    public void update(UserRow entity) {
        throw new UnsupportedOperationException("UserJdbcDao is read-only");
    }

    @Override
    public boolean deleteById(Long id) {
        throw new UnsupportedOperationException("UserJdbcDao is read-only");
    }
}
