package com.eduvision.classic;

import com.eduvision.domain.ClassMember;
import com.eduvision.domain.EduClass;
import com.eduvision.domain.Progress;
import com.eduvision.domain.QuizResult;
import com.eduvision.domain.User;
import com.eduvision.repository.ClassMemberRepository;
import com.eduvision.repository.EduClassRepository;
import com.eduvision.repository.ProgressRepository;
import com.eduvision.repository.QuizResultRepository;
import jakarta.servlet.ServletConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.support.WebApplicationContextUtils;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Teacher-only roster for one class in the classic portal.
 *
 * <p>{@link SessionAuthFilter} already enforces the TEACHER role for {@code /classic/teacher/*};
 * this servlet additionally verifies the signed-in teacher actually owns the requested class.
 */
@WebServlet(name = "classicTeacherRosterServlet", urlPatterns = "/classic/teacher/roster")
public class ClassicTeacherRosterServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    private transient EduClassRepository classes;
    private transient ClassMemberRepository members;
    private transient QuizResultRepository quizResults;
    private transient ProgressRepository progress;

    @Override
    public void init(ServletConfig config) throws ServletException {
        super.init(config);
        WebApplicationContext context = WebApplicationContextUtils
                .getRequiredWebApplicationContext(config.getServletContext());
        this.classes = context.getBean(EduClassRepository.class);
        this.members = context.getBean(ClassMemberRepository.class);
        this.quizResults = context.getBean(QuizResultRepository.class);
        this.progress = context.getBean(ProgressRepository.class);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession(false);
        Long teacherId = session == null ? null : toLong(session.getAttribute(ClassicSessions.USER_ID));

        String rawClassId = request.getParameter("classId");
        if (rawClassId == null || rawClassId.isBlank()) {
            errorPage(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Missing classId", "Open this page from your dashboard roster link.");
            return;
        }
        long classId;
        try {
            classId = Long.parseLong(rawClassId.trim());
        } catch (NumberFormatException ex) {
            errorPage(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid classId", "The class id must be a number.");
            return;
        }

        EduClass eduClass = classes.findById(classId).orElse(null);
        if (eduClass == null) {
            errorPage(response, HttpServletResponse.SC_NOT_FOUND,
                    "Class not found", "No class exists with id " + classId + ".");
            return;
        }
        if (teacherId == null || eduClass.teacher == null
                || eduClass.teacher.id == null || !eduClass.teacher.id.equals(teacherId)) {
            errorPage(response, HttpServletResponse.SC_FORBIDDEN,
                    "You do not have access", "You do not teach this class.");
            return;
        }

        List<ClassMember> roster = members.findByEduClassId(classId);
        StringBuilder body = new StringBuilder();
        body.append("<h1>Class roster: ").append(ClassicHtml.escape(eduClass.name)).append("</h1>")
                .append("<p class=\"lead\">Grade ").append(ClassicHtml.escape(eduClass.grade))
                .append(" &middot; Section ").append(ClassicHtml.escape(eduClass.section))
                .append(" &middot; ").append(roster.size()).append(" student(s)</p>")
                .append("<p><a href=\"/classic/dashboard\">&larr; Back to dashboard</a></p>");

        if (roster.isEmpty()) {
            body.append("<div class=\"card\">No students are enrolled in this class yet.</div>");
        } else {
            body.append("<table><thead><tr>")
                    .append("<th>Student</th><th>Email</th><th>Quiz attempts</th>")
                    .append("<th>Average score</th><th>Time spent</th><th>Last accessed</th>")
                    .append("</tr></thead><tbody>");
            for (ClassMember membership : roster) {
                appendRow(body, membership.student, classId);
            }
            body.append("</tbody></table>");
        }

        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("text/html;charset=UTF-8");
        response.getWriter().write(ClassicHtml.page("Class roster", sessionName(session), "TEACHER",
                body.toString()));
    }

    private void appendRow(StringBuilder body, User student, long classId) {
        List<QuizResult> results = quizResults.findByStudentId(student.id).stream()
                .filter(result -> result.assignment != null
                        && result.assignment.eduClass != null
                        && result.assignment.eduClass.id != null
                        && result.assignment.eduClass.id == classId)
                .toList();
        double average = results.stream()
                .mapToInt(QuizResult::percentage)
                .average()
                .orElse(0);
        String averageText = results.isEmpty()
                ? "-"
                : String.format(Locale.ROOT, "%.1f", average) + "%";

        List<Progress> entries = progress.findByStudentId(student.id).stream()
                .filter(item -> item.assignment != null
                        && item.assignment.eduClass != null
                        && item.assignment.eduClass.id != null
                        && item.assignment.eduClass.id == classId)
                .toList();
        long seconds = entries.stream().mapToLong(item -> item.timeSpentSeconds).sum();
        Instant lastAccessed = entries.stream()
                .map(item -> item.lastAccessed)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(null);

        body.append("<tr>")
                .append("<td>").append(ClassicHtml.escape(student.name)).append("</td>")
                .append("<td>").append(ClassicHtml.escape(student.email)).append("</td>")
                .append("<td>").append(results.size()).append("</td>")
                .append("<td>").append(averageText).append("</td>")
                .append("<td>").append(ClassicDashboardServlet.formatDuration(seconds)).append("</td>")
                .append("<td>").append(lastAccessed == null ? "-" : TIMESTAMP.format(lastAccessed))
                .append("</td>")
                .append("</tr>");
    }

    private void errorPage(HttpServletResponse response, int status, String title, String detail)
            throws IOException {
        String body = "<div class=\"card\"><h1>" + ClassicHtml.escape(title) + "</h1>"
                + "<p>" + ClassicHtml.escape(detail) + "</p>"
                + "<p><a href=\"/classic/dashboard\">Back to dashboard</a></p></div>";
        response.setStatus(status);
        response.setContentType("text/html;charset=UTF-8");
        response.getWriter().write(ClassicHtml.page(title, null, null, body));
    }

    private static String sessionName(HttpSession session) {
        Object value = session == null ? null : session.getAttribute(ClassicSessions.NAME);
        return value == null ? null : value.toString();
    }

    private static Long toLong(Object value) {
        return value instanceof Number number ? number.longValue() : null;
    }
}
