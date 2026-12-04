package com.eduvision.classic;

import com.eduvision.domain.User;
import com.eduvision.repository.UserRepository;
import com.eduvision.util.PasswordUtil;
import jakarta.servlet.ServletConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.support.WebApplicationContextUtils;

import java.io.IOException;

/**
 * Session login/logout for the classic portal.
 *
 * <p>GET {@code /classic/login} renders the form; POST {@code /classic/login} authenticates with
 * {@link UserRepository} + {@link PasswordUtil} (PBKDF2) and the Spring {@link PasswordEncoder}
 * BCrypt fallback, exactly like {@code AuthController}. On success it rotates the session id
 * ({@code request.changeSessionId()}) and stores only the id, role and display name in the session.
 * {@code /classic/logout} invalidates the session.
 */
@jakarta.servlet.annotation.WebServlet(
        name = "classicAuthServlet",
        urlPatterns = {"/classic/login", "/classic/logout"})
public class ClassicAuthServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private transient UserRepository users;
    private transient PasswordEncoder passwordEncoder;

    @Override
    public void init(ServletConfig config) throws ServletException {
        super.init(config);
        WebApplicationContext context = WebApplicationContextUtils
                .getRequiredWebApplicationContext(config.getServletContext());
        this.users = context.getBean(UserRepository.class);
        this.passwordEncoder = context.getBean(PasswordEncoder.class);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (isLogout(request)) {
            logout(request, response);
            return;
        }
        if (ClassicSessions.isLoggedIn(request.getSession(false))) {
            redirect(request, response, "/classic/dashboard");
            return;
        }
        String error = request.getParameter("error") == null
                ? null
                : "Invalid email or password";
        renderLogin(request, response, ClassicSessions.safeNext(request.getParameter("next")), error);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (isLogout(request)) {
            logout(request, response);
            return;
        }
        login(request, response);
    }

    private void login(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String email = trimToNull(request.getParameter("email"));
        String password = request.getParameter("password");
        String next = ClassicSessions.safeNext(request.getParameter("next"));

        User user = email == null ? null : users.findByEmailIgnoreCase(email).orElse(null);
        boolean authenticated = user != null && verify(password, user.passwordHash);
        if (!authenticated) {
            // Same generic message for unknown email and wrong password: no account enumeration.
            renderLogin(request, response, next, "Invalid email or password");
            return;
        }

        HttpSession existing = request.getSession(false);
        if (existing != null) {
            request.changeSessionId();
        }
        HttpSession session = request.getSession(true);
        session.setAttribute(ClassicSessions.USER_ID, user.id);
        session.setAttribute(ClassicSessions.ROLE, user.role.name());
        session.setAttribute(ClassicSessions.NAME, user.name);

        redirect(request, response, next == null ? "/classic/dashboard" : next);
    }

    /**
     * PBKDF2 is the domain default; BCrypt is accepted as a fallback for Spring-managed accounts.
     * Mirrors {@code AuthController.login(...)}.
     */
    private boolean verify(String password, String hash) {
        if (password == null || password.isEmpty() || hash == null || hash.isBlank()) {
            return false;
        }
        if (hash.startsWith(PasswordUtil.PREFIX)) {
            return PasswordUtil.verify(password, hash);
        }
        return passwordEncoder.matches(password, hash);
    }

    private void logout(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        redirect(request, response, "/classic/login?loggedOut=1");
    }

    private void renderLogin(HttpServletRequest request, HttpServletResponse response,
                             String next, String error) throws IOException {
        StringBuilder body = new StringBuilder();
        body.append("<div class=\"card\">")
                .append("<h1>Sign in to the classic portal</h1>")
                .append("<p class=\"lead\">Server-rendered HTML with an HttpSession (JSESSIONID). ")
                .append("The JSON API under /api remains stateless.</p>");
        if ("1".equals(request.getParameter("loggedOut"))) {
            body.append(ClassicHtml.message("You have been signed out.", false));
        }
        if (error != null) {
            body.append(ClassicHtml.message(error, true));
        }
        body.append("<form class=\"stack\" method=\"post\" action=\"/classic/login\">");
        if (next != null) {
            body.append("<input type=\"hidden\" name=\"next\" value=\"")
                    .append(ClassicHtml.escape(next))
                    .append("\">");
        }
        body.append("<label for=\"email\">Email</label>")
                .append("<input id=\"email\" name=\"email\" type=\"email\" required ")
                .append("autocomplete=\"username\" autofocus>")
                .append("<label for=\"password\">Password</label>")
                .append("<input id=\"password\" name=\"password\" type=\"password\" required ")
                .append("autocomplete=\"current-password\">")
                .append("<button type=\"submit\">Sign in</button>")
                .append("</form>")
                .append("<p class=\"disclaimer\">Demo accounts (dev seed): teacher@eduvision.com / ")
                .append("Teacher@123 and student3@eduvision.com / Student@123.</p>")
                .append("</div>");

        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("text/html;charset=UTF-8");
        response.getWriter().write(ClassicHtml.page("Sign in", null, null, body.toString()));
    }

    private static boolean isLogout(HttpServletRequest request) {
        return "/classic/logout".equals(request.getServletPath());
    }

    private static void redirect(HttpServletRequest request, HttpServletResponse response, String target)
            throws IOException {
        ClassicSessions.redirect(request, response, target);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
