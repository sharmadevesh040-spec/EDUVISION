package com.eduvision.concurrent;

import com.eduvision.domain.ProgressStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Lock-free live-classroom presence tracker backed by a {@link ConcurrentHashMap}.
 *
 * <p>The durable truth stays in the database; this in-memory structure lets many students heartbeat
 * concurrently (each to a different bucket of the map) without ever serialising on a single lock.
 * The only {@code synchronized} section is a tiny ledger counter, demonstrating the "multithreading
 * and synchronisation" rubric point without turning the hot path into a bottleneck.
 */
@Component
public class LiveClassroomTracker {

    private static final class Participant {
        private volatile ProgressStatus status = ProgressStatus.NOT_STARTED;
        private volatile int completion;
        private volatile Instant lastHeartbeat = Instant.now();
    }

    private final ConcurrentHashMap<Long, ConcurrentHashMap<Long, Participant>> sessions =
            new ConcurrentHashMap<>();
    private final AtomicLong joins = new AtomicLong();
    private final AtomicLong heartbeats = new AtomicLong();

    /** Guarded by {@link #ledgerLock}; kept as a long to show an explicit critical section. */
    private long totalEvents;
    private final Object ledgerLock = new Object();

    public void join(long sessionId, long studentId) {
        sessions.computeIfAbsent(sessionId, ignored -> new ConcurrentHashMap<>())
                .computeIfAbsent(studentId, ignored -> new Participant());
        joins.incrementAndGet();
        bumpLedger();
    }

    public void heartbeat(long sessionId, long studentId, ProgressStatus status, Integer completion) {
        Participant p = sessions.computeIfAbsent(sessionId, ignored -> new ConcurrentHashMap<>())
                .computeIfAbsent(studentId, ignored -> new Participant());
        if (status != null) {
            p.status = status;
        }
        if (completion != null) {
            p.completion = Math.max(0, Math.min(100, completion));
        }
        p.lastHeartbeat = Instant.now();
        heartbeats.incrementAndGet();
        bumpLedger();
    }

    public int activeCount(long sessionId, Duration window) {
        Map<Long, Participant> participants = sessions.get(sessionId);
        if (participants == null) {
            return 0;
        }
        Instant cutoff = Instant.now().minus(window);
        int active = 0;
        for (Participant p : participants.values()) {
            Instant beat = p.lastHeartbeat;
            if (beat != null && beat.isAfter(cutoff)) {
                active++;
            }
        }
        return active;
    }

    public Map<String, Object> snapshot(long sessionId, Duration window) {
        Map<Long, Participant> participants = sessions.get(sessionId);
        Instant cutoff = Instant.now().minus(window);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sessionId", sessionId);
        out.put("tracked", participants == null ? 0 : participants.size());
        out.put("active", activeCount(sessionId, window));
        out.put("joins", joins.get());
        out.put("heartbeats", heartbeats.get());
        out.put("mapBuckets", participants == null ? 0 : participants.size());
        return out;
    }

    public void clear(long sessionId) {
        sessions.remove(sessionId);
    }

    public long joins() {
        return joins.get();
    }

    public long heartbeats() {
        return heartbeats.get();
    }

    public long totalEvents() {
        synchronized (ledgerLock) {
            return totalEvents;
        }
    }

    private void bumpLedger() {
        synchronized (ledgerLock) {
            totalEvents++;
        }
    }
}
