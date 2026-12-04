package com.eduvision.classic;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Shared HttpSession conventions for the classic servlet portal.
 *
 * <p>The portal deliberately uses the container's session (JSESSIONID) instead of the JWT used by
 * the JSON API. Attribute names and the safe "next" redirect rules live here so the auth servlet,
 * dashboard servlet and {@link SessionAuthFilter} cannot drift apart.
 */
public final class ClassicSessions {

    public static final String USER_ID = "classicUserId";
    public static final String ROLE = "classicRole";
    public static final String NAME = "classicName";

    private ClassicSessions() {
    }

    public static boolean isLoggedIn(HttpSession session) {
        return session != null && session.getAttribute(USER_ID) != null;
    }

    /**
     * Only same-site portal paths are accepted as post-login targets (prevents open redirects).
     *
     * @return a safe {@code /classic/...} path, or {@code null} when the input is not safe
     */
    public static String safeNext(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim();
        if (!value.startsWith("/classic/") || value.startsWith("//")) {
            return null;
        }
        if (value.contains("\r") || value.contains("\n")) {
            return null;
        }
        if ("/classic/login".equals(value) || "/classic/logout".equals(value)) {
            return null;
        }
        return value;
    }

    /** Builds {@code /classic/login?next=<url-encoded original URL>} for the filter. */
    public static String loginRedirectFor(HttpServletRequest request) {
        String target = request.getRequestURI();
        String query = request.getQueryString();
        if (query != null && !query.isEmpty()) {
            target = target + "?" + query;
        }
        return "/classic/login?next=" + URLEncoder.encode(target, StandardCharsets.UTF_8);
    }

    /**
     * Sends a relative {@code 302} (Tomcat's {@code sendRedirect} would make it absolute).
     * Keeps the Location header exactly {@code /classic/...} as the portal contract requires.
     */
    public static void redirect(HttpServletRequest request, HttpServletResponse response,
                                String location) throws IOException {
        response.setStatus(HttpServletResponse.SC_FOUND);
        response.setHeader("Location", request.getContextPath() + location);
    }
}
