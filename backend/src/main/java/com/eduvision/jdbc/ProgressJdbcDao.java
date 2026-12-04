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

/**
 * Plain-JDBC DAO for {@code student_progress}. The {@link Connection} overload lets the quiz
 * transaction insert/update progress atomically with the quiz result.
 */
@Component
public class ProgressJdbcDao {

    private final DataSource dataSource;

    public ProgressJdbcDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public void upsert(Connection connection, long studentId, long contentId, Long assignmentId,
                       int completion, long timeSpentSeconds) throws SQLException {
        int safeCompletion = Math.clamp(completion, 0, 100);
        long safeTime = Math.max(0, timeSpentSeconds);

        String select = "SELECT id, time_spent_seconds, completion, session_count "
                + "FROM student_progress WHERE student_id = ? AND content_id = ? AND assignment_id "
                + (assignmentId == null ? "IS NULL" : "= ?");
        Long existingId = null;
        long existingTime = 0;
        int existingCompletion = 0;
        int existingSessions = 0;
        try (PreparedStatement statement = connection.prepareStatement(select)) {
            statement.setLong(1, studentId);
            statement.setLong(2, contentId);
            if (assignmentId != null) {
                statement.setLong(3, assignmentId);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    existingId = resultSet.getLong("id");
                    existingTime = resultSet.getLong("time_spent_seconds");
                    existingCompletion = resultSet.getInt("completion");
                    existingSessions = resultSet.getInt("session_count");
                }
            }
        }

        Timestamp now = Timestamp.from(Instant.now());
        if (existingId != null) {
            int newCompletion = Math.max(existingCompletion, safeCompletion);
            String sql = "UPDATE student_progress SET time_spent_seconds = ?, completion = ?, "
                    + "status = ?, session_count = ?, last_accessed = ? WHERE id = ?";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1, existingTime + safeTime);
                statement.setInt(2, newCompletion);
                statement.setString(3, statusFor(newCompletion));
                statement.setInt(4, existingSessions + 1);
                statement.setTimestamp(5, now);
                statement.setLong(6, existingId);
                statement.executeUpdate();
            }
        } else {
            String sql = "INSERT INTO student_progress (student_id, content_id, assignment_id, "
                    + "time_spent_seconds, completion, status, session_count, last_accessed) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1, studentId);
                statement.setLong(2, contentId);
                setLongOrNull(statement, 3, assignmentId);
                statement.setLong(4, safeTime);
                statement.setInt(5, safeCompletion);
                statement.setString(6, statusFor(safeCompletion));
                statement.setInt(7, 1);
                statement.setTimestamp(8, now);
                statement.executeUpdate();
            }
        }
    }

    public void upsert(long studentId, long contentId, Long assignmentId, int completion,
                       long timeSpentSeconds) {
        try (Connection connection = dataSource.getConnection()) {
            upsert(connection, studentId, contentId, assignmentId, completion, timeSpentSeconds);
        } catch (SQLException ex) {
            throw new JdbcDataAccessException("progress upsert failed", ex);
        }
    }

    public long count() {
        String sql = "SELECT COUNT(*) FROM student_progress";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            resultSet.next();
            return resultSet.getLong(1);
        } catch (SQLException ex) {
            throw new JdbcDataAccessException("progress count failed", ex);
        }
    }

    private static String statusFor(int completion) {
        if (completion >= 100) {
            return "COMPLETED";
        }
        return completion > 0 ? "IN_PROGRESS" : "NOT_STARTED";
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
