package com.eduvision.jdbc;

import com.eduvision.domain.Assignment;
import com.eduvision.domain.User;
import com.eduvision.exception.AssignmentDeadlineExceededException;
import com.eduvision.exception.ResourceNotFoundException;
import com.eduvision.exception.UnauthorizedRoleException;
import com.eduvision.exception.ValidationException;
import com.eduvision.repository.AssignmentRepository;
import com.eduvision.repository.ClassMemberRepository;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Manual-transaction quiz submission service.
 *
 * <p>The whole grading path runs on one JDBC {@link Connection}: read the question bank, compute the
 * score, insert {@code quiz_results}, upsert {@code student_progress}, then commit. Any failure
 * rolls the entire unit of work back. Repositories are used only for read-only authorisation checks.
 */
@Service
public class QuizSubmissionJdbcService {

    private final DataSource dataSource;
    private final AssignmentRepository assignments;
    private final ClassMemberRepository members;
    private final QuizResultJdbcDao quizResults;
    private final ProgressJdbcDao progress;

    public QuizSubmissionJdbcService(DataSource dataSource, AssignmentRepository assignments,
                                     ClassMemberRepository members, QuizResultJdbcDao quizResults,
                                     ProgressJdbcDao progress) {
        this.dataSource = dataSource;
        this.assignments = assignments;
        this.members = members;
        this.quizResults = quizResults;
        this.progress = progress;
    }

    public record SubmissionResult(long quizResultId, int score, int totalQuestions, int percentage,
                                   int attempts) {
    }

    private record QuestionRow(long id, String correctOption) {
    }

    public SubmissionResult submit(User student, Long assignmentId, long contentId,
                                   Map<Long, String> answers, long timeTakenSeconds) {
        validateAuthorisation(student, assignmentId, contentId);
        return execute(student.id, assignmentId, contentId, answers, timeTakenSeconds, false);
    }

    /**
     * Deliberate rollback demonstration used by the integration test: it inserts the quiz result,
     * then throws before the progress upsert. Because both writes share one uncommitted transaction,
     * neither row survives.
     */
    public SubmissionResult submitWithProgressFailureDemo(User student, Long assignmentId, long contentId,
                                                          Map<Long, String> answers, long timeTakenSeconds) {
        validateAuthorisation(student, assignmentId, contentId);
        return execute(student.id, assignmentId, contentId, answers, timeTakenSeconds, true);
    }

    private void validateAuthorisation(User student, Long assignmentId, long contentId) {
        Objects.requireNonNull(student, "student");
        if (assignmentId == null) {
            return;
        }
        Assignment assignment = assignments.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment not found"));
        if (!members.existsByEduClassAndStudent(assignment.eduClass, student)) {
            throw new UnauthorizedRoleException("You are not enrolled in this class");
        }
        if (assignment.deadline != null && assignment.deadline.isBefore(Instant.now())) {
            throw new AssignmentDeadlineExceededException(
                    "The assignment deadline has passed; this submission cannot be graded");
        }
        if (!assignment.content.id.equals(contentId)) {
            throw new ValidationException("contentId does not match the assignment's AR content");
        }
    }

    private SubmissionResult execute(long studentId, Long assignmentId, long contentId,
                                     Map<Long, String> answers, long timeTakenSeconds,
                                     boolean failAfterResultInsert) {
        Map<Long, String> safeAnswers = answers == null ? Map.of() : new LinkedHashMap<>(answers);
        try (Connection connection = dataSource.getConnection()) {
            boolean originalAutoCommit = connection.getAutoCommit();
            try {
                connection.setAutoCommit(false);

                List<QuestionRow> bank = loadQuestions(connection, contentId);
                int score = 0;
                for (QuestionRow question : bank) {
                    String selected = safeAnswers.get(question.id());
                    if (selected != null
                            && selected.trim().equalsIgnoreCase(question.correctOption())) {
                        score++;
                    }
                }
                int total = bank.size();
                int percentage = total == 0 ? 0 : (int) Math.round(score * 100.0 / total);
                int attempts = (int) quizResults.countByStudentAndAssignment(connection, studentId,
                        assignmentId) + 1;

                long resultId = quizResults.insert(connection, studentId, assignmentId, contentId,
                        score, total, attempts, Math.max(0, timeTakenSeconds));

                if (failAfterResultInsert) {
                    throw new IllegalStateException(
                            "Deliberate demo failure after quiz result insert (rollback expected)");
                }

                progress.upsert(connection, studentId, contentId, assignmentId,
                        total == 0 ? 0 : 100, Math.max(0, timeTakenSeconds));

                connection.commit();
                return new SubmissionResult(resultId, score, total, percentage, attempts);
            } catch (SQLException | RuntimeException ex) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                throw new RuntimeException("Quiz submission transaction failed", ex);
            } finally {
                try {
                    connection.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                    // connection is about to be closed; nothing useful to do here
                }
            }
        } catch (SQLException ex) {
            throw new RuntimeException("Could not open the quiz submission JDBC connection", ex);
        }
    }

    private List<QuestionRow> loadQuestions(Connection connection, long contentId) throws SQLException {
        String sql = "SELECT id, correct_option FROM quiz_questions "
                + "WHERE content_id = ? ORDER BY order_index";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, contentId);
            try (ResultSet resultSet = statement.executeQuery()) {
                java.util.ArrayList<QuestionRow> rows = new java.util.ArrayList<>();
                while (resultSet.next()) {
                    rows.add(new QuestionRow(resultSet.getLong("id"),
                            resultSet.getString("correct_option")));
                }
                return rows;
            }
        }
    }
}
