package com.eduvision.jdbc;

import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;

/**
 * Plain-JDBC DAO for {@code quiz_results}. The overloads that take a {@link Connection} are used by
 * {@link QuizSubmissionJdbcService} so the result insert participates in the caller's transaction.
 */
@Component
public class QuizResultJdbcDao {

    private final DataSource dataSource;

    public QuizResultJdbcDao(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public long insert(Connection connection, long studentId, Long assignmentId, long contentId,
                       int score, int totalQuestions, int attempts, long timeTakenSeconds)
            throws SQLException {
        String sql = "INSERT INTO quiz_results (student_id, assignment_id, content_id, score, "
                + "total_questions, attempts, submitted_at, time_taken_seconds) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql,
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, studentId);
            setLongOrNull(statement, 2, assignmentId);
            statement.setLong(3, contentId);
            statement.setInt(4, score);
            statement.setInt(5, totalQuestions);
            statement.setInt(6, attempts);
            statement.setTimestamp(7, Timestamp.from(Instant.now()));
            statement.setLong(8, Math.max(0, timeTakenSeconds));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
            throw new SQLException("quiz_results insert did not return a generated key");
        }
    }

    public long insert(long studentId, Long assignmentId, long contentId, int score,
                       int totalQuestions, int attempts, long timeTakenSeconds) {
        try (Connection connection = dataSource.getConnection()) {
            return insert(connection, studentId, assignmentId, contentId, score, totalQuestions,
                    attempts, timeTakenSeconds);
        } catch (SQLException ex) {
            throw new JdbcDataAccessException("quiz result insert failed", ex);
        }
    }

    public long countByStudentAndAssignment(Connection connection, long studentId,
                                            Long assignmentId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM quiz_results WHERE student_id = ? AND assignment_id "
                + (assignmentId == null ? "IS NULL" : "= ?");
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, studentId);
            if (assignmentId != null) {
                statement.setLong(2, assignmentId);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getLong(1);
            }
        }
    }

    public long countByStudentAndAssignment(long studentId, Long assignmentId) {
        try (Connection connection = dataSource.getConnection()) {
            return countByStudentAndAssignment(connection, studentId, assignmentId);
        } catch (SQLException ex) {
            throw new JdbcDataAccessException("quiz attempt count failed", ex);
        }
    }

    public int bestPercentageByStudent(long studentId) {
        String sql = "SELECT score, total_questions FROM quiz_results WHERE student_id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, studentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                int best = 0;
                while (resultSet.next()) {
                    int total = resultSet.getInt("total_questions");
                    if (total <= 0) {
                        continue;
                    }
                    int percentage = (int) Math.round(resultSet.getInt("score") * 100.0 / total);
                    best = Math.max(best, percentage);
                }
                return best;
            }
        } catch (SQLException ex) {
            throw new JdbcDataAccessException("best quiz percentage lookup failed", ex);
        }
    }

    public long count() {
        String sql = "SELECT COUNT(*) FROM quiz_results";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            resultSet.next();
            return resultSet.getLong(1);
        } catch (SQLException ex) {
            throw new JdbcDataAccessException("quiz result count failed", ex);
        }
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
