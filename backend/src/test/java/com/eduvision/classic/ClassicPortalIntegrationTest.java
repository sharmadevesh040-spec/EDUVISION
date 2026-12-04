package com.eduvision.classic;

import com.eduvision.domain.ArContent;
import com.eduvision.domain.Assignment;
import com.eduvision.domain.ClassMember;
import com.eduvision.domain.ContentStatus;
import com.eduvision.domain.EduClass;
import com.eduvision.domain.Progress;
import com.eduvision.domain.ProgressStatus;
import com.eduvision.domain.QuizResult;
import com.eduvision.domain.Role;
import com.eduvision.domain.Subject;
import com.eduvision.domain.User;
import com.eduvision.repository.ArContentRepository;
import com.eduvision.repository.AssignmentRepository;
import com.eduvision.repository.ClassMemberRepository;
import com.eduvision.repository.EduClassRepository;
import com.eduvision.repository.ProgressRepository;
import com.eduvision.repository.QuizResultRepository;
import com.eduvision.repository.UserRepository;
import com.eduvision.util.PasswordUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end tests for the classic servlet portal: embedded Tomcat, {@code @WebServlet},
 * {@code @WebFilter}, {@code HttpSession} cookies and role gating.
 *
 * <p>Uses {@link HttpClient} with a cookie manager and redirects disabled so every 302 is asserted
 * explicitly. All fixtures are created through repositories so the test does not depend on the seed.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ClassicPortalIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository users;

    @Autowired
    private EduClassRepository classes;

    @Autowired
    private ClassMemberRepository members;

    @Autowired
    private ArContentRepository contents;

    @Autowired
    private AssignmentRepository assignments;

    @Autowired
    private QuizResultRepository quizResults;

    @Autowired
    private ProgressRepository progress;

    private HttpClient client;

    private String teacherName;
    private String teacherEmail;
    private String studentName;
    private String studentEmail;
    private String className;
    private Long classId;

    @BeforeEach
    void setUp() {
        String unique = UUID.randomUUID().toString().substring(0, 8);
        teacherName = "Classic Teacher " + unique;
        teacherEmail = "classic-teacher-" + unique + "@example.com";
        studentName = "Classic Student " + unique;
        studentEmail = "classic-student-" + unique + "@example.com";
        className = "Classic Class " + unique;

        User teacher = users.save(User.create(teacherName, teacherEmail,
                PasswordUtil.hash("Teacher@123"), Role.TEACHER, null));
        User student = users.save(User.create(studentName, studentEmail,
                PasswordUtil.hash("Student@123"), Role.STUDENT, null));

        EduClass eduClass = new EduClass(className, "10", "A", teacher);
        eduClass = classes.save(eduClass);
        classId = eduClass.id;
        members.save(new ClassMember(eduClass, student));

        ArContent content = contents.save(new ArContent("Classic Content " + unique,
                Subject.SCIENCE, "10", "Classic portal fixture", "https://example.com/model.glb",
                "CLASSIC-" + unique, ContentStatus.PUBLISHED, teacher));
        Assignment assignment = assignments.save(new Assignment("Classic Assignment " + unique,
                "Complete the quiz", Instant.now().plus(1, ChronoUnit.DAYS), eduClass, content, teacher));
        quizResults.save(new QuizResult(student, assignment, content, 1, 1, 1, 90));

        Progress entry = new Progress(student, content, assignment);
        entry.setCompletion(100);
        entry.setStatus(ProgressStatus.COMPLETED);
        entry.setTimeSpentSeconds(90);
        progress.save(entry);

        client = HttpClient.newBuilder()
                .cookieHandler(new CookieManager())
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @Test
    void loginPageRendersForm() throws Exception {
        HttpResponse<String> response = get("/classic/login");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("action=\"/classic/login\""));
        assertTrue(response.body().contains("name=\"email\""));
        assertTrue(response.body().contains("name=\"password\""));
    }

    @Test
    void badLoginRerendersFormWithGenericError() throws Exception {
        HttpResponse<String> response = postLogin(teacherEmail, "wrong-password");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("Invalid email or password"));
        // Still a form, and it must not disclose whether the email exists.
        assertTrue(response.body().contains("name=\"email\""));
    }

    @Test
    void goodTeacherLoginRedirectsAndSetsSessionCookie() throws Exception {
        HttpResponse<String> response = postLogin(teacherEmail, "Teacher@123");
        assertEquals(302, response.statusCode());
        assertEquals("/classic/dashboard", response.headers().firstValue("Location").orElse(""));
        String setCookie = response.headers().firstValue("Set-Cookie").orElse("");
        assertTrue(setCookie.contains("JSESSIONID"), "expected a session cookie, got: " + setCookie);
    }

    @Test
    void dashboardWithoutSessionRedirectsToLogin() throws Exception {
        HttpResponse<String> response = get("/classic/dashboard");
        assertEquals(302, response.statusCode());
        String location = response.headers().firstValue("Location").orElse("");
        assertTrue(location.startsWith("/classic/login?next="),
                "expected login redirect with next, got: " + location);
    }

    @Test
    void teacherDashboardRendersOwnClass() throws Exception {
        loginTeacher();
        HttpResponse<String> response = get("/classic/dashboard");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains(className));
        assertTrue(response.body().contains(teacherName));
        assertTrue(response.body().contains("/classic/teacher/roster?classId=" + classId));
    }

    @Test
    void studentDashboardRendersEnrolledClassAndProgress() throws Exception {
        loginStudent();
        HttpResponse<String> response = get("/classic/dashboard");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains(className));
        assertTrue(response.body().contains("My progress"));
        assertTrue(response.body().contains("100%"));
    }

    @Test
    void studentCannotOpenTeacherRoster() throws Exception {
        loginStudent();
        HttpResponse<String> response = get("/classic/teacher/roster?classId=" + classId);
        assertEquals(403, response.statusCode());
        assertTrue(response.body().contains("You do not have access"));
    }

    @Test
    void teacherRosterShowsStudentsAndMetrics() throws Exception {
        loginTeacher();
        HttpResponse<String> response = get("/classic/teacher/roster?classId=" + classId);
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains(studentName));
        assertTrue(response.body().contains(studentEmail));
        assertTrue(response.body().contains("Quiz attempts"));
        assertTrue(response.body().contains("100.0%"));
    }

    @Test
    void logoutInvalidatesSession() throws Exception {
        loginTeacher();
        HttpResponse<String> logout = get("/classic/logout");
        assertEquals(302, logout.statusCode());
        assertEquals("/classic/login?loggedOut=1", logout.headers().firstValue("Location").orElse(""));

        HttpResponse<String> dashboard = get("/classic/dashboard");
        assertEquals(302, dashboard.statusCode());
        assertTrue(dashboard.headers().firstValue("Location").orElse("")
                .startsWith("/classic/login?next="));
    }

    private void loginTeacher() throws Exception {
        HttpResponse<String> response = postLogin(teacherEmail, "Teacher@123");
        assertEquals(302, response.statusCode(), "teacher login should succeed: " + response.body());
    }

    private void loginStudent() throws Exception {
        HttpResponse<String> response = postLogin(studentEmail, "Student@123");
        assertEquals(302, response.statusCode(), "student login should succeed: " + response.body());
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> postLogin(String email, String password) throws Exception {
        String body = "email=" + encode(email) + "&password=" + encode(password);
        HttpRequest request = HttpRequest.newBuilder(uri("/classic/login"))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
