package com.eduvision.jdbc;

import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Plain-JDBC CRUD + search DAO for {@code ar_contents}. Writes keep the existing optimistic
 * {@code version} convention: every update increments the version and refreshes {@code updated_at}.
 */
@Component
public class ContentJdbcDao extends BaseJdbcDao<ContentJdbcDao.ContentRow, Long> {

    private static final String COLUMNS = "id, title, subject, grade, description, model_url, marker_id, "
            + "audio_url, video_url, status, created_by_id, version, created_at, updated_at, tracking_test_report";
    private static final String MATCH = "(lower(title) LIKE ? OR lower(description) LIKE ? OR lower(marker_id) LIKE ?)";

    public ContentJdbcDao(DataSource dataSource) {
        super(dataSource);
    }

    public record ContentRow(Long id, String title, String subject, String grade, String description,
                             String modelUrl, String markerId, String audioUrl, String videoUrl,
                             String status, Long createdById, int version, Instant createdAt,
                             Instant updatedAt, String trackingTestReport) {
    }

    @Override
    protected String tableName() {
        return "ar_contents";
    }

    @Override
    protected String idColumn() {
        return "id";
    }

    @Override
    protected RowMapper<ContentRow> rowMapper() {
        return rs -> new ContentRow(
                rs.getLong("id"),
                rs.getString("title"),
                rs.getString("subject"),
                rs.getString("grade"),
                rs.getString("description"),
                rs.getString("model_url"),
                rs.getString("marker_id"),
                rs.getString("audio_url"),
                rs.getString("video_url"),
                rs.getString("status"),
                nullableLong(rs, "created_by_id"),
                rs.getInt("version"),
                instant(rs.getTimestamp("created_at")),
                instant(rs.getTimestamp("updated_at")),
                rs.getString("tracking_test_report"));
    }

    @Override
    protected String insertSql() {
        return "INSERT INTO ar_contents (title, subject, grade, description, model_url, marker_id, "
                + "audio_url, video_url, status, created_by_id, version, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?)";
    }

    @Override
    protected String updateSql() {
        return "UPDATE ar_contents SET title = ?, subject = ?, grade = ?, description = ?, "
                + "model_url = ?, marker_id = ?, audio_url = ?, video_url = ?, status = ?, "
                + "created_by_id = ?, version = version + 1, updated_at = ? WHERE id = ?";
    }

    @Override
    protected void bindInsert(PreparedStatement statement, ContentRow entity) throws SQLException {
        Instant now = Instant.now();
        bindContentFields(statement, entity);
        statement.setTimestamp(11, Timestamp.from(entity.createdAt() == null ? now : entity.createdAt()));
        statement.setTimestamp(12, Timestamp.from(entity.updatedAt() == null ? now : entity.updatedAt()));
    }

    @Override
    protected void bindUpdate(PreparedStatement statement, ContentRow entity) throws SQLException {
        bindContentFields(statement, entity);
        statement.setTimestamp(11, Timestamp.from(Instant.now()));
        statement.setLong(12, entity.id());
    }

    private void bindContentFields(PreparedStatement statement, ContentRow entity) throws SQLException {
        statement.setString(1, entity.title());
        statement.setString(2, entity.subject());
        statement.setString(3, entity.grade());
        statement.setString(4, entity.description());
        statement.setString(5, entity.modelUrl());
        statement.setString(6, entity.markerId());
        statement.setString(7, entity.audioUrl());
        statement.setString(8, entity.videoUrl());
        statement.setString(9, entity.status());
        setLongOrNull(statement, 10, entity.createdById());
    }

    @Override
    protected Long generatedKey(ResultSet resultSet, Long requestedId) throws SQLException {
        return resultSet.getLong(1);
    }

    @Override
    protected ContentRow withGeneratedId(ContentRow entity, Long id) {
        return new ContentRow(id, entity.title(), entity.subject(), entity.grade(), entity.description(),
                entity.modelUrl(), entity.markerId(), entity.audioUrl(), entity.videoUrl(), entity.status(),
                entity.createdById(), entity.version(), entity.createdAt(), entity.updatedAt(),
                entity.trackingTestReport());
    }

    // ------------------------------------------------------------------ search

    public List<ContentRow> search(String query, int offset, int limit) {
        return searchInternal(null, null, query, offset, limit);
    }

    public long countSearch(String query) {
        return countInternal(null, null, query);
    }

    public List<ContentRow> searchPublished(String query, int offset, int limit) {
        return searchInternal("PUBLISHED", null, query, offset, limit);
    }

    public long countSearchPublished(String query) {
        return countInternal("PUBLISHED", null, query);
    }

    public List<ContentRow> searchByCreator(Long creatorId, String query, int offset, int limit) {
        return searchInternal(null, creatorId, query, offset, limit);
    }

    public long countSearchByCreator(Long creatorId, String query) {
        return countInternal(null, creatorId, query);
    }

    public boolean existsByMarkerId(String markerId) {
        String sql = "SELECT 1 FROM ar_contents WHERE marker_id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, markerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException ex) {
            throw new JdbcDataAccessException("marker lookup failed", ex);
        }
    }

    private List<ContentRow> searchInternal(String status, Long creatorId, String query,
                                           int offset, int limit) {
        validatePage(offset, limit);
        StringBuilder sql = new StringBuilder("SELECT ").append(COLUMNS)
                .append(" FROM ar_contents WHERE ").append(MATCH);
        appendFilters(sql, status, creatorId);
        sql.append(" ORDER BY id LIMIT ? OFFSET ?");

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            int index = bindSearch(statement, query, status, creatorId);
            statement.setInt(index++, limit);
            statement.setInt(index, offset);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<ContentRow> rows = new ArrayList<>();
                while (resultSet.next()) {
                    rows.add(rowMapper().map(resultSet));
                }
                return rows;
            }
        } catch (SQLException ex) {
            throw new JdbcDataAccessException("content search failed", ex);
        }
    }

    private long countInternal(String status, Long creatorId, String query) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM ar_contents WHERE ").append(MATCH);
        appendFilters(sql, status, creatorId);

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            bindSearch(statement, query, status, creatorId);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getLong(1);
            }
        } catch (SQLException ex) {
            throw new JdbcDataAccessException("content search count failed", ex);
        }
    }

    private static void appendFilters(StringBuilder sql, String status, Long creatorId) {
        if (status != null) {
            sql.append(" AND status = ?");
        }
        if (creatorId != null) {
            sql.append(" AND created_by_id = ?");
        }
    }

    private static int bindSearch(PreparedStatement statement, String query, String status,
                                  Long creatorId) throws SQLException {
        String pattern = "%" + (query == null ? "" : query.trim().toLowerCase(Locale.ROOT)) + "%";
        statement.setString(1, pattern);
        statement.setString(2, pattern);
        statement.setString(3, pattern);
        int index = 4;
        if (status != null) {
            statement.setString(index++, status);
        }
        if (creatorId != null) {
            statement.setLong(index++, creatorId);
        }
        return index;
    }

    // ------------------------------------------------------------------ helpers

    private static void validatePage(int offset, int limit) {
        if (offset < 0) {
            throw new IllegalArgumentException("offset must be >= 0");
        }
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be > 0");
        }
    }

    private static Long nullableLong(ResultSet resultSet, String column) throws SQLException {
        long value = resultSet.getLong(column);
        return resultSet.wasNull() ? null : value;
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private static void setLongOrNull(PreparedStatement statement, int index, Long value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.BIGINT);
        } else {
            statement.setLong(index, value);
        }
    }
}
