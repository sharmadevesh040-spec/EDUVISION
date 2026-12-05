package com.eduvision.classic;

import com.eduvision.domain.ClassMember;
import com.eduvision.domain.EduClass;
import com.eduvision.domain.Progress;
import com.eduvision.domain.ProgressStatus;
import com.eduvision.domain.Role;
import com.eduvision.domain.User;
import com.eduvision.repository.AssignmentRepository;
import com.eduvision.repository.ClassMemberRepository;
import com.eduvision.repository.EduClassRepository;
import com.eduvision.repository.ProgressRepository;
import com.eduvision.repository.UserRepository;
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
import java.util.List;

/**
 * Role-specific landing page for the classic portal.
 *
 * <p>Teachers see the classes they own with student/assignment counts and a roster link. Students
 * see their enrolled classes plus a progress summary. Every value is HTML-escaped.
 */
@WebServlet(name = "classicDashboardServlet", urlPatterns = "/classic/dashboard")
public class ClassicDashboardServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private transient UserRepository users;
    private transient EduClassRepository classes;
    private transient ClassMemberRepository members;
    private transient AssignmentRepository assignments;
    private transient ProgressRepository progress;

    @Override
    public void init(ServletConfig config) throws ServletException {
        super.init(config);
        WebApplicationContext context = WebApplicationContextUtils
                .getRequiredWebApplicationContext(config.getServletContext());
        this.users = context.getBean(UserRepository.class);
        this.classes = context.getBean(EduClassRepository.class);
        this.members = context.getBean(ClassMemberRepository.class);
        this.assignments = context.getBean(AssignmentRepository.class);
        this.progress = context.getBean(ProgressRepository.class);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession(false);
        Long userId = session == null ? null : toLong(session.getAttribute(ClassicSessions.USER_ID));
        User user = userId == null ? null : users.findById(userId).orElse(null);
        if (user == null) {
            if (session != null) {
                session.invalidate();
            }
            ClassicSessions.redirect(request, response, "/classic/login?loggedOut=1");
            return;
        }

        String role = user.role == null ? "" : user.role.name();
        String body = switch (user.role == null ? Role.STUDENT : user.role) {
            case TEACHER -> teacherBody(user);
            case STUDENT -> studentBody(user);
            case DEVELOPER -> developerBody();
        };

        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("text/html;charset=UTF-8");
        response.getWriter().write(ClassicHtml.page("Dashboard", user.name, role, body));
    }

    private String teacherBody(User teacher) {
        List<EduClass> own = classes.findByTeacherOrderByIdAsc(teacher);
        StringBuilder body = new StringBuilder();
        body.append("<h1>Teacher dashboard</h1>")
                .append("<p class=\"lead\">Your classes, enrolment counts and roster access.</p>");

        if (own.isEmpty()) {
            body.append("<div class=\"card\">No classes are assigned to you yet.</div>");
            return body.toString();
        }

        body.append("<table><thead><tr>")
                .append("<th>Class</th><th>Grade</th><th>Section</th>")
                .append("<th>Students</th><th>Assignments</th><th>Roster</th>")
                .append("</tr></thead><tbody>");
        for (EduClass eduClass : own) {
            long studentCount = members.countByEduClassId(eduClass.id);
            long assignmentCount = assignments.findByEduClassOrderByIdAsc(eduClass).size();
            body.append("<tr>")
                    .append("<td>").append(ClassicHtml.escape(eduClass.name)).append("</td>")
                    .append("<td>").append(ClassicHtml.escape(eduClass.grade)).append("</td>")
                    .append("<td>").append(ClassicHtml.escape(eduClass.section)).append("</td>")
                    .append("<td>").append(studentCount).append("</td>")
                    .append("<td>").append(assignmentCount).append("</td>")
                    .append("<td><a href=\"/classic/teacher/roster?classId=")
                    .append(eduClass.id).append("\">View roster</a>")
                    .append(" <span class=\"muted\">CSV export: available in Task 4</span></td>")
                    .append("</tr>");
        }
        body.append("</tbody></table>");
        return body.toString();
    }

    private String studentBody(User student) {
        List<ClassMember> enrolled = members.findByStudentId(student.id);
        List<Progress> ownProgress = progress.findByStudentId(student.id);

        int averageCompletion = ownProgress.isEmpty() ? 0
                : (int) Math.round(ownProgress.stream()
                        .mapToInt(item -> item.completion)
                        .average().orElse(0));
        long completed = ownProgress.stream()
                .filter(item -> item.status == ProgressStatus.COMPLETED)
                .count();
        long totalSeconds = ownProgress.stream()
                .mapToLong(item -> item.timeSpentSeconds)
                .sum();

        StringBuilder body = new StringBuilder();
        body.append("<h1>Student dashboard</h1>")
                .append("<p class=\"lead\">Your enrolled classes and personal progress summary.</p>");

        body.append("<h2>My classes</h2>");
        if (enrolled.isEmpty()) {
            body.append("<div class=\"card\">You are not enrolled in a class yet.</div>");
        } else {
            body.append("<table><thead><tr><th>Class</th><th>Grade</th><th>Section</th>")
                    .append("<th>Teacher</th></tr></thead><tbody>");
            for (ClassMember membership : enrolled) {
                EduClass eduClass = membership.eduClass;
                body.append("<tr>")
                        .append("<td>").append(ClassicHtml.escape(eduClass.name)).append("</td>")
                        .append("<td>").append(ClassicHtml.escape(eduClass.grade)).append("</td>")
                        .append("<td>").append(ClassicHtml.escape(eduClass.section)).append("</td>")
                        .append("<td>").append(ClassicHtml.escape(
                                eduClass.teacher == null ? null : eduClass.teacher.name)).append("</td>")
                        .append("</tr>");
            }
            body.append("</tbody></table>");
        }

        body.append("<h2>My progress</h2>")
                .append("<div class=\"card\"><ul>")
                .append("<li>Tracked content items: <strong>").append(ownProgress.size()).append("</strong></li>")
                .append("<li>Average completion: <strong>").append(averageCompletion)
                .append("%</strong></li>")
                .append("<li>Completed: <strong>").append(completed).append("</strong></li>")
                .append("<li>Total time spent: <strong>").append(formatDuration(totalSeconds))
                .append("</strong></li>")
                .append("</ul></div>");
        return body.toString();
    }

    private String developerBody() {
        return "<h1>Developer dashboard</h1>"
                + "<div class=\"card\"><p>The classic portal is designed for teachers and students. "
                + "Content development tools live in the JSON API, not in the session portal.</p></div>";
    }

    private static Long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return null;
    }

    static String formatDuration(long totalSeconds) {
        long safe = Math.max(0, totalSeconds);
        if (safe < 60) {
            return safe + "s";
        }
        long minutes = safe / 60;
        long seconds = safe % 60;
        if (minutes < 60) {
            return minutes + "m " + seconds + "s";
        }
        long hours = minutes / 60;
        minutes = minutes % 60;
        return hours + "h " + minutes + "m";
    }
}
