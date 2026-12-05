package com.eduvision.jdbc;

import com.eduvision.domain.ContentStatus;
import com.eduvision.domain.Role;
import com.eduvision.domain.Subject;
import com.eduvision.domain.User;
import com.eduvision.exception.ConflictException;
import com.eduvision.exception.ForbiddenOperationException;
import com.eduvision.exception.InvalidMarkerFormatException;
import com.eduvision.exception.ResourceNotFoundException;
import com.eduvision.exception.ValidationException;
import com.eduvision.security.CurrentUser;
import com.eduvision.util.PaginatedResult;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Demonstration REST surface for the plain-JDBC DAO layer.
 *
 * <p>All routes live under {@code /api/jdbc/**}, which is authenticated by the standard security
 * chain; developer mutations and student quiz submissions add method-level role checks.
 */
@RestController
@RequestMapping("/api/jdbc")
public class JdbcDemoController {

    private final UserJdbcDao users;
    private final ContentJdbcDao contents;
    private final QuizResultJdbcDao quizResults;
    private final ProgressJdbcDao progress;
    private final QuizSubmissionJdbcService quizService;
    private final CurrentUser currentUser;

    public JdbcDemoController(UserJdbcDao users, ContentJdbcDao contents,
                              QuizResultJdbcDao quizResults, ProgressJdbcDao progress,
                              QuizSubmissionJdbcService quizService, CurrentUser currentUser) {
        this.users = users;
        this.contents = contents;
        this.quizResults = quizResults;
        this.progress = progress;
        this.quizService = quizService;
        this.currentUser = currentUser;
    }

    public record CreateContentRequest(String title, String subject, String grade, String description,
                                       String modelUrl, String markerId, String audioUrl,
                                       String videoUrl, String status) {
    }

    public record UpdateContentRequest(String title, String description, String status) {
    }

    public record QuizAnswer(Long questionId, String selected) {
    }

    public record QuizSubmitRequest(Long assignmentId, Long contentId, List<QuizAnswer> answers,
                                    long timeTakenSeconds) {
    }

    public record JdbcStats(long users, long contents, long quizResults, long progress) {
    }

    @GetMapping("/users/{id}")
    public UserJdbcDao.UserRow user(@PathVariable Long id) {
        return users.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    /**
     * Paginated, role-filtered content search through the generic JDBC DAO. Students see PUBLISHED
     * rows, developers see their own rows, and teachers see the full catalogue.
     */
    @GetMapping("/contents")
    public PaginatedResult<ContentJdbcDao.ContentRow> contents(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        User me = currentUser.get();
        int safePage = Math.max(0, page);
        int safeSize = Math.clamp(size, 1, 100);
        int offset = safePage * safeSize;
        String query = q == null ? "" : q.trim();

        List<ContentJdbcDao.ContentRow> rows;
        long total;
        if (me.role == Role.STUDENT) {
            rows = contents.searchPublished(query, offset, safeSize);
            total = contents.countSearchPublished(query);
        } else if (me.role == Role.DEVELOPER) {
            rows = contents.searchByCreator(me.id, query, offset, safeSize);
            total = contents.countSearchByCreator(me.id, query);
        } else {
            rows = contents.search(query, offset, safeSize);
            total = contents.countSearch(query);
        }
        return PaginatedResult.of(rows, safePage, safeSize, total);
    }

    @PostMapping("/contents")
    @PreAuthorize("hasRole('DEVELOPER')")
    public ResponseEntity<ContentJdbcDao.ContentRow> create(
            @RequestBody CreateContentRequest request) {
        User me = currentUser.get();
        String title = required(request.title(), "title");
        Subject subject = parseSubject(request.subject());
        String modelUrl = required(request.modelUrl(), "modelUrl").toLowerCase(Locale.ROOT)
                .startsWith("https://") ? request.modelUrl().trim()
                : invalidModelUrl();
        String markerId = required(request.markerId(), "markerId");
        if (!markerId.matches("[A-Za-z0-9-]+")) {
            throw new InvalidMarkerFormatException(
                    "markerId may only contain letters, digits and dashes (example: ARU-HELMET-101)");
        }
        if (contents.existsByMarkerId(markerId)) {
            throw new ConflictException("That markerId is already in use");
        }

        ContentStatus status = parseStatus(request.status(), ContentStatus.DRAFT);
        Instant now = Instant.now();
        ContentJdbcDao.ContentRow row = new ContentJdbcDao.ContentRow(null, title, subject.name(),
                trimToNull(request.grade()), trimToNull(request.description()), modelUrl.trim(),
                markerId, trimToNull(request.audioUrl()), trimToNull(request.videoUrl()),
                status.name(), me.id, 1, now, now, null);
        ContentJdbcDao.ContentRow saved = contents.insert(row);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PutMapping("/contents/{id}")
    @PreAuthorize("hasRole('DEVELOPER')")
    public ContentJdbcDao.ContentRow update(@PathVariable Long id,
                                           @RequestBody UpdateContentRequest request) {
        User me = currentUser.get();
        ContentJdbcDao.ContentRow existing = requireOwned(id, me);

        String title = request.title() == null ? existing.title()
                : required(request.title(), "title");
        String description = request.description() == null ? existing.description()
                : request.description();
        String status = request.status() == null ? existing.status()
                : parseStatus(request.status(), ContentStatus.valueOf(existing.status())).name();

        ContentJdbcDao.ContentRow changed = new ContentJdbcDao.ContentRow(existing.id(), title,
                existing.subject(), existing.grade(), description, existing.modelUrl(),
                existing.markerId(), existing.audioUrl(), existing.videoUrl(), status,
                existing.createdById(), existing.version(), existing.createdAt(),
                existing.updatedAt(), existing.trackingTestReport());
        contents.update(changed);
        return contents.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("AR content not found"));
    }

    @DeleteMapping("/contents/{id}")
    @PreAuthorize("hasRole('DEVELOPER')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        requireOwned(id, currentUser.get());
        contents.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/quiz/submit")
    @PreAuthorize("hasRole('STUDENT')")
    public QuizSubmissionJdbcService.SubmissionResult submitQuiz(
            @RequestBody QuizSubmitRequest request) {
        if (request.contentId() == null) {
            throw new ValidationException("contentId is required");
        }
        contents.findById(request.contentId())
                .orElseThrow(() -> new ResourceNotFoundException("AR content not found"));

        Map<Long, String> answers = new LinkedHashMap<>();
        if (request.answers() != null) {
            for (QuizAnswer answer : request.answers()) {
                if (answer != null && answer.questionId() != null) {
                    answers.put(answer.questionId(), answer.selected());
                }
            }
        }
        return quizService.submit(currentUser.get(), request.assignmentId(), request.contentId(),
                answers, request.timeTakenSeconds());
    }

    @GetMapping("/stats")
    public JdbcStats stats() {
        return new JdbcStats(users.count(), contents.count(), quizResults.count(), progress.count());
    }

    private ContentJdbcDao.ContentRow requireOwned(Long id, User me) {
        ContentJdbcDao.ContentRow existing = contents.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("AR content not found"));
        if (existing.createdById() == null || !existing.createdById().equals(me.id)) {
            throw new ForbiddenOperationException("You can only edit your own AR content");
        }
        return existing;
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(field + " is required");
        }
        return value.trim();
    }

    private static String invalidModelUrl() {
        throw new ValidationException("modelUrl must be an https URL");
    }

    private static Subject parseSubject(String value) {
        String raw = required(value, "subject").toUpperCase(Locale.ROOT);
        try {
            return Subject.valueOf(raw);
        } catch (IllegalArgumentException ex) {
            throw new ValidationException("subject must be one of SCIENCE, HISTORY, MATHEMATICS");
        }
    }

    private static ContentStatus parseStatus(String value, ContentStatus fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return ContentStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new ValidationException(
                    "status must be one of DRAFT, IN_REVIEW, PUBLISHED, ARCHIVED");
        }
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
