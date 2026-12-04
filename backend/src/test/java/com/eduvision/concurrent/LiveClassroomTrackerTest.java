package com.eduvision.concurrent;

import com.eduvision.domain.ProgressStatus;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LiveClassroomTrackerTest {

    @Test
    void tracksConcurrentJoinsAndHeartbeatsWithoutLosingAnUpdate() throws Exception {
        LiveClassroomTracker tracker = new LiveClassroomTracker();
        int threads = 8;
        int perThread = 500;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Callable<Void>> tasks = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                final long studentId = t + 1L;
                tasks.add(() -> {
                    tracker.join(7L, studentId);
                    for (int i = 0; i < perThread; i++) {
                        tracker.heartbeat(7L, studentId, ProgressStatus.IN_PROGRESS, i % 100);
                    }
                    return null;
                });
            }
            List<Future<Void>> futures = pool.invokeAll(tasks);
            for (Future<Void> f : futures) {
                f.get(10, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(threads, tracker.joins());
        assertEquals((long) threads * perThread, tracker.heartbeats());
        assertEquals((long) threads * (perThread + 1), tracker.totalEvents());
        assertEquals(threads, tracker.activeCount(7L, Duration.ofSeconds(60)));
        assertEquals(threads, tracker.snapshot(7L, Duration.ofSeconds(60)).get("tracked"));

        tracker.clear(7L);
        assertEquals(0, tracker.activeCount(7L, Duration.ofSeconds(60)));
        assertTrue(tracker.totalEvents() >= threads);
    }
}
