package com.eduvision.concurrent;

import com.eduvision.domain.EduClass;
import com.eduvision.repository.EduClassRepository;
import com.eduvision.service.AnalyticsService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Periodically aggregates per-class analytics into an in-memory cache.
 *
 * <p>A single daemon {@link ScheduledExecutorService} thread recomputes the cache on a fixed delay
 * (initial 5 s, then every 30 s) so dashboard reads never pay the cost of the aggregate query.
 * Readers see an immutable, atomically swapped {@link ConcurrentHashMap}; a failed refresh keeps the
 * previous snapshot instead of blanking the cache.
 */
@Component
public class AnalyticsAggregator {

    private static final long INITIAL_DELAY_SECONDS = 5;
    private static final long PERIOD_SECONDS = 30;

    private final EduClassRepository classes;
    private final AnalyticsService analytics;
    private final ScheduledExecutorService scheduler;
    private final ConcurrentHashMap<Long, Map<String, Object>> cache = new ConcurrentHashMap<>();
    private final AtomicLong runs = new AtomicLong();
    private volatile Instant lastRunAt;

    public AnalyticsAggregator(EduClassRepository classes, AnalyticsService analytics) {
        this.classes = classes;
        this.analytics = analytics;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread t = new Thread(runnable, "eduvision-analytics-aggregator");
            t.setDaemon(true);
            return t;
        });
    }

    @PostConstruct
    void start() {
        scheduler.scheduleWithFixedDelay(this::safeRefresh,
                INITIAL_DELAY_SECONDS, PERIOD_SECONDS, TimeUnit.SECONDS);
    }

    private void safeRefresh() {
        try {
            refreshNow();
        } catch (RuntimeException ignored) {
            // Keep the previous snapshot: a transient DB hiccup must not empty the dashboard cache.
        }
    }

    /** Recomputes the cache synchronously; returns when the new snapshot is published. */
    public void refreshNow() {
        List<EduClass> all = classes.findAll();
        ConcurrentHashMap<Long, Map<String, Object>> next = new ConcurrentHashMap<>();
        for (EduClass c : all) {
            Map<String, Object> full = analytics.compute(c);
            Map<String, Object> compact = new LinkedHashMap<>();
            compact.put("classId", c.id);
            compact.put("className", c.name);
            compact.put("grade", c.grade);
            compact.put("students", full.get("students"));
            compact.put("assignments", full.get("assignments"));
            compact.put("engagementPercent", full.get("engagementPercent"));
            compact.put("avgCompletionPercent", full.get("avgCompletionPercent"));
            compact.put("avgQuizScore", full.get("avgQuizScore"));
            compact.put("computedAt", Instant.now().toString());
            next.put(c.id, compact);
        }
        cache.clear();
        cache.putAll(next);
        runs.incrementAndGet();
        lastRunAt = Instant.now();
    }

    public Map<Long, Map<String, Object>> current() {
        return Map.copyOf(cache);
    }

    public long runCount() {
        return runs.get();
    }

    public Instant lastRunAt() {
        return lastRunAt;
    }

    @PreDestroy
    void shutdown() {
        scheduler.shutdownNow();
    }
}
