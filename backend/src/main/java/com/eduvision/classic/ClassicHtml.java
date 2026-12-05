package com.eduvision.classic;

/**
 * Small, dependency-free HTML helper for the classic servlet portal.
 *
 * <p>Every dynamic value rendered by a servlet must go through {@link #escape(String)}. Pages use
 * one shared layout with inline CSS plus a simple nav/logout form so the portal works with plain
 * {@code HttpServletRequest}/{@code HttpServletResponse} and no template engine.
 */
public final class ClassicHtml {

    private ClassicHtml() {
    }

    /** Escapes text for safe inclusion in HTML element text or double-quoted attributes. */
    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(value.length() + 16);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    /** Renders a small status/error banner. */
    public static String message(String text, boolean error) {
        String cssClass = error ? "message error" : "message info";
        return "<p class=\"" + cssClass + "\">" + escape(text) + "</p>";
    }

    /**
     * Full page layout.
     *
     * @param title      page title (escaped)
     * @param headerName signed-in display name, or {@code null} for anonymous pages (login)
     * @param headerRole signed-in role label, or {@code null}
     * @param bodyHtml   pre-rendered body markup (callers escape their own dynamic values)
     */
    public static String page(String title, String headerName, String headerRole, String bodyHtml) {
        String nav = "";
        if (headerName != null) {
            nav = "<nav class=\"topnav\">"
                    + "<a href=\"/classic/dashboard\">Dashboard</a>"
                    + "<span class=\"who\">" + escape(headerName)
                    + (headerRole == null ? "" : " <span class=\"role\">(" + escape(headerRole) + ")</span>")
                    + "</span>"
                    + "<form method=\"post\" action=\"/classic/logout\" class=\"inline\">"
                    + "<button type=\"submit\">Log out</button></form>"
                    + "</nav>";
        }

        return "<!DOCTYPE html>\n"
                + "<html lang=\"en\">\n"
                + "<head>\n"
                + "<meta charset=\"UTF-8\">\n"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n"
                + "<title>" + escape(title) + " - EduVision Classic</title>\n"
                + "<style>\n"
                + "  :root { color-scheme: light; }\n"
                + "  * { box-sizing: border-box; }\n"
                + "  body { margin: 0; font-family: system-ui, -apple-system, Segoe UI, Roboto, sans-serif;"
                + " background: #f4f6fb; color: #1f2937; }\n"
                + "  header { background: #0f172a; color: #e5e7eb; padding: 14px 24px; }\n"
                + "  .brand { font-weight: 700; letter-spacing: .3px; font-size: 1.05rem; }\n"
                + "  .brand a { color: #f8fafc; text-decoration: none; }\n"
                + "  .topnav { display: flex; align-items: center; gap: 18px; margin-top: 10px; font-size: .95rem; }\n"
                + "  .topnav a { color: #bfdbfe; text-decoration: none; }\n"
                + "  .topnav a:hover { text-decoration: underline; }\n"
                + "  .who { margin-left: auto; color: #e2e8f0; }\n"
                + "  .who .role { color: #93c5fd; }\n"
                + "  .inline { display: inline; margin: 0; }\n"
                + "  button { background: #2563eb; color: #fff; border: 0; border-radius: 6px;"
                + " padding: 7px 14px; font-size: .9rem; cursor: pointer; }\n"
                + "  button:hover { background: #1d4ed8; }\n"
                + "  main { max-width: 1040px; margin: 28px auto; padding: 0 20px; }\n"
                + "  h1 { font-size: 1.55rem; margin: 0 0 6px; }\n"
                + "  h2 { font-size: 1.15rem; margin: 26px 0 10px; }\n"
                + "  p.lead { color: #475569; margin: 0 0 18px; }\n"
                + "  .card { background: #fff; border: 1px solid #e2e8f0; border-radius: 10px;"
                + " padding: 20px; box-shadow: 0 1px 2px rgba(15,23,42,.05); }\n"
                + "  table { width: 100%; border-collapse: collapse; background: #fff; font-size: .94rem; }\n"
                + "  th, td { text-align: left; padding: 10px 12px; border-bottom: 1px solid #e5e7eb;"
                + " vertical-align: top; }\n"
                + "  th { background: #f8fafc; color: #334155; font-weight: 600; }\n"
                + "  tr:last-child td { border-bottom: 0; }\n"
                + "  .message { padding: 10px 14px; border-radius: 8px; margin: 0 0 16px; }\n"
                + "  .message.error { background: #fef2f2; border: 1px solid #fecaca; color: #991b1b; }\n"
                + "  .message.info { background: #eff6ff; border: 1px solid #bfdbfe; color: #1e40af; }\n"
                + "  .muted { color: #64748b; font-size: .88rem; }\n"
                + "  .disclaimer { margin-top: 22px; color: #64748b; font-size: .82rem; }\n"
                + "  form.stack { display: grid; gap: 12px; max-width: 380px; }\n"
                + "  label { font-weight: 600; font-size: .9rem; }\n"
                + "  input[type=email], input[type=password] { width: 100%; padding: 10px 12px;"
                + " border: 1px solid #cbd5e1; border-radius: 7px; font-size: 1rem; }\n"
                + "  footer { max-width: 1040px; margin: 34px auto 26px; padding: 0 20px;"
                + " color: #94a3b8; font-size: .8rem; }\n"
                + "</style>\n"
                + "</head>\n"
                + "<body>\n"
                + "<header><div class=\"brand\"><a href=\"/classic/dashboard\">EduVision Classic</a></div>"
                + nav + "</header>\n"
                + "<main>" + bodyHtml + "</main>\n"
                + "<footer>Session-based portal (jakarta.servlet + HttpSession + Filter). "
                + "The JSON API under /api stays stateless.</footer>\n"
                + "</body>\n"
                + "</html>\n";
    }
}
