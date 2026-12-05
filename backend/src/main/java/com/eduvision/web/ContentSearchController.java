package com.eduvision.web;

import com.eduvision.domain.ArContent;
import com.eduvision.domain.ContentStatus;
import com.eduvision.domain.Role;
import com.eduvision.domain.User;
import com.eduvision.repository.ArContentRepository;
import com.eduvision.security.CurrentUser;
import com.eduvision.util.PaginatedResult;
import com.eduvision.web.ArContentController.ContentSummary;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Read-only AR content search backed by the immutable generic {@link PaginatedResult} envelope.
 * Students only see PUBLISHED content, matching the rest of the content library. Results use the
 * same safe {@link ContentSummary} projection as the main AR content library, so the JPA
 * {@code createdBy} association is never serialised.
 */
@RestController
@RequestMapping("/api/contents")
public class ContentSearchController {

    private final ArContentRepository contents;
    private final CurrentUser currentUser;

    public ContentSearchController(ArContentRepository contents, CurrentUser currentUser) {
        this.contents = contents;
        this.currentUser = currentUser;
    }

    @GetMapping("/search")
    public PaginatedResult<ContentSummary> search(@RequestParam(defaultValue = "") String q,
                                                  @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "10") int size) {
        User me = currentUser.get();
        int safePage = Math.max(0, page);
        int safeSize = Math.clamp(size, 1, 100);

        List<ArContent> visible = (me.role == Role.STUDENT
                ? contents.findByStatus(ContentStatus.PUBLISHED)
                : (me.role == Role.DEVELOPER ? contents.findByCreatedByOrderByIdAsc(me) : contents.findAll()))
                .stream()
                .sorted(Comparator.comparing((ArContent c) -> c.createdAt,
                        Comparator.nullsLast(Comparator.naturalOrder())).reversed())
                .toList();

        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<ContentSummary> filtered = visible.stream()
                .filter(c -> needle.isEmpty() || matches(c, needle))
                .map(this::summary)
                .toList();

        long total = filtered.size();
        long start = Math.min((long) safePage * safeSize, total);
        int from = (int) start;
        int to = (int) Math.min(start + safeSize, total);
        return PaginatedResult.of(filtered.subList(from, to), safePage, safeSize, total);
    }

    /** Safe read projection: only the creator's display name is exposed, never the user entity. */
    private ContentSummary summary(ArContent c) {
        return new ContentSummary(c.id, c.title, c.subject, c.grade, c.description, c.modelUrl,
                c.markerId, c.status, c.version, 0, 0,
                c.createdBy == null ? null : c.createdBy.name);
    }

    private boolean matches(ArContent c, String needle) {
        return contains(c.title, needle)
                || contains(c.description, needle)
                || contains(c.markerId, needle)
                || contains(c.grade, needle)
                || (c.subject != null && c.subject.name().toLowerCase(Locale.ROOT).contains(needle));
    }

    private boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }
}
