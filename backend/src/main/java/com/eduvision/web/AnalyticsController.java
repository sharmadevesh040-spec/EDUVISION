package com.eduvision.web;

import com.eduvision.concurrent.AnalyticsAggregator;
import com.eduvision.concurrent.CsvWriter;
import com.eduvision.concurrent.NotificationService;
import com.eduvision.concurrent.ReportJobService;
import com.eduvision.domain.EduClass;
import com.eduvision.domain.User;
import com.eduvision.repository.EduClassRepository;
import com.eduvision.security.CurrentUser;
import com.eduvision.service.AnalyticsService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Teacher engagement analytics.
 *
 * <p>Design rule from the specification: these are <em>indicators that help a teacher</em>, never an
 * automated judgement about a student. Every low-activity flag carries an explicit note saying so.
 *
 * <p>This controller also exposes the multithreading features required by the rubric:
 * a scheduled analytics cache ({@link AnalyticsAggregator}), asynchronous report jobs
 * ({@link ReportJobService}), a blocking-queue notification worker ({@link NotificationService})
 * and a streaming CSV export ({@link CsvWriter}).
 */
@RestController
@RequestMapping("/api/analytics")
@PreAuthorize("hasAnyRole('TEACHER','DEVELOPER')")
public class AnalyticsController {

    private final EduClassRepository classes;
    private final CurrentUser currentUser;
    private final AnalyticsService analytics;
    private final AnalyticsAggregator aggregator;
    private final ReportJobService reportJobs;
    private final NotificationService notifications;

    public AnalyticsController(EduClassRepository classes, CurrentUser currentUser,
                               AnalyticsService analytics, AnalyticsAggregator aggregator,
                               ReportJobService reportJobs, NotificationService notifications) {
        this.classes = classes;
        this.currentUser = currentUser;
        this.analytics = analytics;
        this.aggregator = aggregator;
        this.reportJobs = reportJobs;
        this.notifications = notifications;
    }

    private EduClass ownedClass(Long classId) {
        EduClass c = classes.findById(classId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Class not found"));
        User me = currentUser.get();
        if (!c.teacher.id.equals(me.id) && me.role.name().equals("TEACHER")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not teach this class");
        }
        return c;
    }

    @GetMapping("/class/{classId}")
    public Map<String, Object> classAnalytics(@PathVariable Long classId) {
        return analytics.compute(ownedClass(classId));
    }

    /** Compact overview for the teacher dashboard landing page. */
    @GetMapping("/overview")
    public Map<String, Object> overview() {
        User me = currentUser.get();
        List<Map<String, Object>> perClass = classes.findByTeacher(me).stream()
                .map(c -> {
                    Map<String, Object> full = analytics.compute(c);
                    return Map.<String, Object>of("classId", c.id, "className", c.name,
                            "students", full.get("students"), "assignments", full.get("assignments"),
                            "engagementPercent", full.get("engagementPercent"),
                            "avgQuizScore", full.get("avgQuizScore"));
                }).toList();
        return Map.of("teacher", me.name, "classes", perClass);
    }

    // ------------------------------------------------------------------ multithreading endpoints

    /** Snapshot maintained by the scheduled aggregator (ScheduledExecutorService + ConcurrentHashMap). */
    @GetMapping("/cache")
    public Map<String, Object> analyticsCache() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("runs", aggregator.runCount());
        out.put("lastRunAt", aggregator.lastRunAt() == null ? null : aggregator.lastRunAt().toString());
        out.put("classes", aggregator.current());
        return out;
    }

    /** Forces one synchronous recomputation of the analytics cache (bounded, returns when done). */
    @PostMapping("/cache/refresh")
    public Map<String, Object> refreshCache() {
        aggregator.refreshNow();
        return analyticsCache();
    }

    /** CSV download built with a BufferedWriter (streaming, never a giant in-memory concat). */
    @GetMapping("/class/{classId}/export.csv")
    public ResponseEntity<byte[]> exportCsv(@PathVariable Long classId) {
        EduClass c = ownedClass(classId);
        Map<String, Object> data = analytics.compute(c);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) data.get("perStudent");

        byte[] body;
        try {
            body = CsvWriter.toBytes(
                    List.of("Student ID", "Name", "Email", "Assignments completed",
                            "Assignments total", "Avg completion %", "Avg quiz %",
                            "Time spent (s)", "Last accessed"),
                    rows,
                    List.of("studentId", "name", "email", "assignmentsCompleted",
                            "assignmentsTotal", "avgCompletionPercent", "avgQuizScore",
                            "timeSpentSeconds", "lastAccessed"));
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Could not build CSV: " + e.getMessage());
        }

        String safeName = c.name == null ? "class" : c.name.replaceAll("[^a-zA-Z0-9._-]+", "-");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeName + "-analytics.csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }

    /** Queues an asynchronous report job (ExecutorService); returns immediately with a job id. */
    @PostMapping("/class/{classId}/report-jobs")
    public ResponseEntity<Map<String, Object>> createReportJob(@PathVariable Long classId) {
        ownedClass(classId);
        String id = reportJobs.submit(classId);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(Map.of("jobId", id, "status", "PENDING", "classId", classId));
    }

    @GetMapping("/report-jobs/{jobId}")
    public Map<String, Object> reportJob(@PathVariable String jobId) {
        return reportJobs.get(jobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Report job not found"));
    }

    @GetMapping("/report-jobs")
    public List<Map<String, Object>> reportJobs() {
        return reportJobs.list();
    }

    // ------------------------------------------------------------------ notification endpoints

    public record NotificationRequest(String type, String message) {
    }

    @PostMapping("/notifications")
    public Map<String, Object> enqueueNotification(@RequestBody NotificationRequest req) {
        NotificationService.Notification n = notifications.enqueue(
                req.type() == null || req.type().isBlank() ? "GENERAL" : req.type(),
                req.message() == null || req.message().isBlank() ? "Analytics refresh requested" : req.message());
        return Map.of("id", n.id(), "type", n.type(), "message", n.message(),
                "createdAt", n.createdAt().toString(), "pending", notifications.pending());
    }

    @GetMapping("/notifications")
    public Map<String, Object> drainNotifications(@RequestParam(defaultValue = "20") int max) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("pending", notifications.pending());
        out.put("deliveredTotal", notifications.deliveredCount());
        out.put("items", notifications.drain(Math.max(1, Math.min(max, 200))));
        out.put("at", Instant.now().toString());
        return out;
    }
}
