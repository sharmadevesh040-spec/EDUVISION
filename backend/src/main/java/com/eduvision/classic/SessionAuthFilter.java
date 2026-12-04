package com.eduvision.classic;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Session gate for the classic portal.
 *
 * <p>Runs before every {@code /classic/*} servlet (registered through {@code @ServletComponentScan}):
 * UTF-8 is forced, the login/logout endpoints stay public, unauthenticated users are redirected to
 * {@code /classic/login?next=<original-url>} and the teacher/student path prefixes are role-gated.
 * The role is read from the portal's own {@link HttpSession}, not from Spring Security.
 */
@WebFilter(filterName = "classicSessionAuthFilter", urlPatterns = "/classic/*")
public class SessionAuthFilter implements Filter {

    @Override
    public void init(FilterConfig filterConfig) {
        // no dependencies: the filter only reads the portal session
    }

    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse,
                         FilterChain chain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) servletRequest;
        HttpServletResponse response = (HttpServletResponse) servletResponse;

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        String path = request.getRequestURI().substring(request.getContextPath().length());
        if ("/classic/login".equals(path) || "/classic/logout".equals(path)) {
            chain.doFilter(servletRequest, servletResponse);
            return;
        }

        HttpSession session = request.getSession(false);
        if (!ClassicSessions.isLoggedIn(session)) {
            ClassicSessions.redirect(request, response, ClassicSessions.loginRedirectFor(request));
            return;
        }

        Object role = session.getAttribute(ClassicSessions.ROLE);
        boolean teacherArea = path.startsWith("/classic/teacher/");
        boolean studentArea = path.startsWith("/classic/student/");
        if ((teacherArea && !"TEACHER".equals(role)) || (studentArea && !"STUDENT".equals(role))) {
            forbidden(request, response);
            return;
        }

        chain.doFilter(servletRequest, servletResponse);
    }

    private void forbidden(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String body = "<div class=\"card\"><h1>You do not have access</h1>"
                + "<p class=\"lead\">This section is restricted to a different role. "
                + "Sign in with the correct account or return to your dashboard.</p>"
                + "<p><a href=\"/classic/dashboard\">Back to dashboard</a></p></div>";
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("text/html;charset=UTF-8");
        response.getWriter().write(ClassicHtml.page("Access denied", null, null, body));
    }

    @Override
    public void destroy() {
        // stateless filter
    }
}
