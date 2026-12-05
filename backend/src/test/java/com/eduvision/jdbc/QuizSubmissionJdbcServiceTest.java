package com.eduvision.jdbc;

import com.eduvision.domain.ArContent;
import com.eduvision.domain.Assignment;
import com.eduvision.domain.ClassMember;
import com.eduvision.domain.ContentStatus;
import com.eduvision.domain.EduClass;
import com.eduvision.domain.QuizQuestion;
import com.eduvision.domain.Role;
import com.eduvision.domain.Subject;
import com.eduvision.domain.User;
import com.eduvision.repository.ArContentRepository;
import com.eduvision.repository.AssignmentRepository;
import com.eduvision.repository.ClassMemberRepository;
import com.eduvision.repository.EduClassRepository;
import com.eduvision.repository.QuizQuestionRepository;
import com.eduvision.repository.UserRepository;
import com.eduvision.util.PasswordUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Integration test for the manual-transaction quiz submission service. */
@SpringBootTest
@ActiveProfiles("test")
class QuizSubmissionJdbcServiceTest {

    @Autowired
    private QuizSubmissionJdbcService service;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EduClassRepository eduClassRepository;

    @Autowired
    private ClassMemberRepository classMemberRepository;

    @Autowired
    private ArContentRepository arContentRepository;

    @Autowired
    private QuizQuestionRepository quizQuestionRepository;

    @Autowired
    private AssignmentRepository assignmentRepository;

    @Autowired
    private DataSource dataSource;

    private User student;
    private ArContent content;
    private Assignment assignment;
    private Map<Long, String> correctAnswers;

    @BeforeEach
    void createFixtures() {
        String unique = UUID.randomUUID().toString().substring(0, 8);
        Instant now = Instant.now();

        User teacher = userRepository.save(user("T2 Teacher " + unique, Role.TEACHER));
        student = userRepository.save(user("T2 Student " + unique, Role.STUDENT));

        EduClass eduClass = new EduClass("T2 Class " + unique, "10", "A", teacher);
        eduClass.setCreatedAt(now);
        eduClass = eduClassRepository.save(eduClass);
        classMemberRepository.save(new ClassMember(eduClass, student));

        content = new ArContent("T2 Quiz Content " + unique, Subject.SCIENCE, "10",
                "JDBC quiz fixture", "https://example.com/models/quiz.glb",
                "T2-QUIZ-" + unique, ContentStatus.PUBLISHED, teacher);
        content.setVersion(1);
        content.setCreatedAt(now);
        content.setUpdatedAt(now);
        content = arContentRepository.save(content);

        QuizQuestion first = new QuizQuestion(content, "First question?",
                "a|one|b|two", "a", "First explanation", 1, "topic-one");
        QuizQuestion second = new QuizQuestion(content, "Second question?",
                "a|one|b|two", "b", "Second explanation", 2, "topic-two");
        quizQuestionRepository.saveAll(List.of(first, second));

        correctAnswers = new LinkedHashMap<>();
        correctAnswers.put(first.id, "a");
        correctAnswers.put(second.id, "b");

        assignment = new Assignment("T2 Assignment " + unique, "Complete the quiz",
                Instant.now().plus(1, ChronoUnit.DAYS), eduClass, content, teacher);
        assignment.setCreatedAt(now);
        assignment = assignmentRepository.save(assignment);
    }

    @Test
    void happyPathInsertsResultAndProgressInOneCommit() throws SQLException {
        long resultsBefore = count("SELECT COUNT(*) FROM quiz_results WHERE student_id = ? "
                + "AND assignment_id = ?", student.id, assignment.id);
        long progressBefore = count("SELECT COUNT(*) FROM student_progress WHERE student_id = ? "
                + "AND content_id = ? AND assignment_id = ?", student.id, content.id, assignment.id);

        QuizSubmissionJdbcService.SubmissionResult result = service.submit(student, assignment.id,
                content.id, correctAnswers, 42L);

        assertEquals(2, result.totalQuestions());
        assertEquals(2, result.score());
        assertEquals(100, result.percentage());
        assertEquals(1, result.attempts());

        assertEquals(resultsBefore + 1, count("SELECT COUNT(*) FROM quiz_results WHERE student_id = ? "
                + "AND assignment_id = ?", student.id, assignment.id));
        assertEquals(progressBefore + 1, count("SELECT COUNT(*) FROM student_progress "
                + "WHERE student_id = ? AND content_id = ? AND assignment_id = ?",
                student.id, content.id, assignment.id));

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT completion, status, time_spent_seconds FROM student_progress "
                             + "WHERE student_id = ? AND content_id = ? AND assignment_id = ?")) {
            statement.setLong(1, student.id);
            statement.setLong(2, content.id);
            statement.setLong(3, assignment.id);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                assertEquals(100, resultSet.getInt("completion"));
                assertEquals("COMPLETED", resultSet.getString("status"));
                assertEquals(42L, resultSet.getLong("time_spent_seconds"));
            }
        }
    }

    @Test
    void failureAfterResultInsertRollsBackBothWrites() throws SQLException {
        long resultsBefore = count("SELECT COUNT(*) FROM quiz_results WHERE student_id = ? "
                + "AND assignment_id = ?", student.id, assignment.id);
        long progressBefore = count("SELECT COUNT(*) FROM student_progress WHERE student_id = ? "
                + "AND content_id = ? AND assignment_id = ?", student.id, content.id, assignment.id);

        assertThrows(RuntimeException.class, () -> service.submitWithProgressFailureDemo(
                student, assignment.id, content.id, correctAnswers, 10L));

        assertEquals(resultsBefore, count("SELECT COUNT(*) FROM quiz_results WHERE student_id = ? "
                + "AND assignment_id = ?", student.id, assignment.id));
        assertEquals(progressBefore, count("SELECT COUNT(*) FROM student_progress "
                + "WHERE student_id = ? AND content_id = ? AND assignment_id = ?",
                student.id, content.id, assignment.id));
    }

    private long count(String sql, Object... params) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                statement.setObject(i + 1, params[i]);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getLong(1);
            }
        }
    }

    private static User user(String name, Role role) {
        User user = User.create(name, "quiz-" + UUID.randomUUID() + "@example.com",
                PasswordUtil.hash("Test@123"), role, null);
        user.setCreatedAt(Instant.now());
        return user;
    }
}
