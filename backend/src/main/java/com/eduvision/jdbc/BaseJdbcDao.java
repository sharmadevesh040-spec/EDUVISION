package com.eduvision.jdbc;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Generic plain-JDBC implementation of {@link BaseDao}.
 *
 * <p>Everything is ordinary JDBC: {@link DataSource}, {@link PreparedStatement}, {@link ResultSet}.
 * No {@code JdbcTemplate} or JPA is used. Concrete DAOs only supply SQL and bind/map logic.
 */
public abstract class BaseJdbcDao<T, ID> implements BaseDao<T, ID> {

    protected final DataSource dataSource;

    protected BaseJdbcDao(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    protected abstract String tableName();

    protected abstract String idColumn();

    protected abstract RowMapper<T> rowMapper();

    protected abstract String insertSql();

    protected abstract String updateSql();

    protected abstract void bindInsert(PreparedStatement statement, T entity) throws SQLException;

    protected abstract void bindUpdate(PreparedStatement statement, T entity) throws SQLException;

    /** Read a generated key. Implementations must not call {@code resultSet.next()} themselves. */
    protected abstract ID generatedKey(ResultSet resultSet, ID requestedId) throws SQLException;

    /** Return a copy of {@code entity} carrying the generated id. */
    protected abstract T withGeneratedId(T entity, ID id);

    @Override
    public Optional<T> findById(ID id) {
        String sql = "SELECT * FROM " + tableName() + " WHERE " + idColumn() + " = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? Optional.of(rowMapper().map(resultSet)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new JdbcDataAccessException("findById failed for table " + tableName(), ex);
        }
    }

    @Override
    public List<T> findPage(int offset, int limit) {
        if (offset < 0) {
            throw new IllegalArgumentException("offset must be >= 0");
        }
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be > 0");
        }
        String sql = "SELECT * FROM " + tableName() + " ORDER BY " + idColumn() + " LIMIT ? OFFSET ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, limit);
            statement.setInt(2, offset);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<T> rows = new ArrayList<>();
                while (resultSet.next()) {
                    rows.add(rowMapper().map(resultSet));
                }
                return rows;
            }
        } catch (SQLException ex) {
            throw new JdbcDataAccessException("findPage failed for table " + tableName(), ex);
        }
    }

    @Override
    public long count() {
        String sql = "SELECT COUNT(*) FROM " + tableName();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            resultSet.next();
            return resultSet.getLong(1);
        } catch (SQLException ex) {
            throw new JdbcDataAccessException("count failed for table " + tableName(), ex);
        }
    }

    @Override
    public T insert(T entity) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(insertSql(),
                     Statement.RETURN_GENERATED_KEYS)) {
            bindInsert(statement, entity);
            int rows = statement.executeUpdate();
            if (rows != 1) {
                throw new JdbcDataAccessException("insert affected " + rows + " rows in " + tableName(), null);
            }
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return withGeneratedId(entity, generatedKey(keys, null));
                }
            }
            return entity;
        } catch (SQLException ex) {
            throw new JdbcDataAccessException("insert failed for table " + tableName(), ex);
        }
    }

    @Override
    public void update(T entity) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(updateSql())) {
            bindUpdate(statement, entity);
            int rows = statement.executeUpdate();
            if (rows != 1) {
                throw new JdbcDataAccessException("update affected " + rows + " rows in " + tableName(), null);
            }
        } catch (SQLException ex) {
            throw new JdbcDataAccessException("update failed for table " + tableName(), ex);
        }
    }

    @Override
    public boolean deleteById(ID id) {
        String sql = "DELETE FROM " + tableName() + " WHERE " + idColumn() + " = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, id);
            return statement.executeUpdate() == 1;
        } catch (SQLException ex) {
            throw new JdbcDataAccessException("deleteById failed for table " + tableName(), ex);
        }
    }
}
