package com.eduvision.concurrent;

import com.eduvision.domain.EduClass;
import com.eduvision.repository.EduClassRepository;
import com.eduvision.service.AnalyticsService;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Runs class-report generation asynchronously on a fixed {@link ExecutorService}.
 *
 * <p>{@link #submit(long)} returns a job id immediately; the controller can poll
 * {@link #get(String)} while the worker computes the report. Job state lives in a
 * {@link ConcurrentHashMap} so reads never block the workers.
 */
@Component
public class ReportJobService {

    public enum Status {
        PENDING, RUNNING, DONE, FAILED
    }

    public record Job(String id, long classId, Status status, Instant createdAt, Instant finishedAt,
                      List<Map<String, Object>> rows, String error) {
    }

    private final ConcurrentHashMap<String, Job> jobs = new ConcurrentHashMap<>();
    private final ExecutorService pool;
    private final EduClassRepository classes;
    private final AnalyticsService analytics;

    public ReportJobService(EduClassRepository classes, AnalyticsService analytics) {
        this.classes = classes;
        this.analytics = analytics;
        this.pool = Executors.newFixedThreadPool(2, runnable -> {
            Thread t = new Thread(runnable, "eduvision-report-worker");
            t.setDaemon(true);
            return t;
        });
    }

    public String submit(long classId) {
        String id = UUID.randomUUID().toString();
        jobs.put(id, new Job(id, classId, Status.PENDING, Instant.now(), null, List.of(), null));
        pool.submit(() -> run(id, classId));
        return id;
    }

    public Optional<Map<String, Object>> get(String id) {
        Job job = jobs.get(id);
        return job == null ? Optional.empty() : Optional.of(view(job));
    }

    public List<Map<String, Object>> list() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Job job : jobs.values()) {
            out.add(view(job));
        }
        out.sort((a, b) -> String.valueOf(b.get("createdAt")).compareTo(String.valueOf(a.get("createdAt"))));
        return out;
    }

    public int size() {
        return jobs.size();
    }

    private void run(String id, long classId) {
        Job current = jobs.get(id);
        if (current == null) {
            return;
        }
        jobs.put(id, new Job(id, classId, Status.RUNNING, current.createdAt(), null, List.of(), null));
        try {
            EduClass c = classes.findById(classId)
                    .orElseThrow(() -> new IllegalStateException("Class " + classId + " no longer exists"));
            Map<String, Object> computed = analytics.compute(c);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> rows = (List<Map<String, Object>>) computed.get("perStudent");
            jobs.put(id, new Job(id, classId, Status.DONE, current.createdAt(), Instant.now(),
                    rows == null ? List.of() : List.copyOf(rows), null));
        } catch (RuntimeException e) {
            jobs.put(id, new Job(id, classId, Status.FAILED, current.createdAt(), Instant.now(),
                    List.of(), e.getMessage()));
        }
    }

    private Map<String, Object> view(Job job) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("jobId", job.id());
        out.put("classId", job.classId());
        out.put("status", job.status().name());
        out.put("createdAt", job.createdAt().toString());
        out.put("finishedAt", job.finishedAt() == null ? null : job.finishedAt().toString());
        out.put("rows", job.rows());
        out.put("rowCount", job.rows().size());
        out.put("error", job.error());
        return out;
    }

    @PreDestroy
    void shutdown() {
        pool.shutdownNow();
    }
}
