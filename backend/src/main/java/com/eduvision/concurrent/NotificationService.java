package com.eduvision.concurrent;

import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Producer/consumer notification pipeline.
 *
 * <p>Requests enqueue onto a bounded {@link BlockingQueue}; a single daemon worker thread takes
 * them off and appends them to a delivered list. This is the classic BlockingQueue hand-off and
 * demonstrates safe coordination between threads without busy-waiting.
 */
@Component
public class NotificationService {

    public record Notification(long id, String type, String message, Instant createdAt) {
    }

    private static final int CAPACITY = 1000;

    private final BlockingQueue<Notification> queue = new LinkedBlockingQueue<>(CAPACITY);
    private final ConcurrentLinkedQueue<Notification> delivered = new ConcurrentLinkedQueue<>();
    private final AtomicLong sequence = new AtomicLong();
    private final AtomicLong deliveredCount = new AtomicLong();
    private final Thread worker;

    public NotificationService() {
        this.worker = new Thread(this::consume, "eduvision-notification-worker");
        this.worker.setDaemon(true);
        this.worker.start();
    }

    /** Adds a notification. Returns the created record (never blocks; queue is bounded). */
    public Notification enqueue(String type, String message) {
        Notification n = new Notification(sequence.incrementAndGet(), type, message, Instant.now());
        if (!queue.offer(n)) {
            // Queue full: drop the oldest notification so new ones keep flowing.
            queue.poll();
            queue.offer(n);
        }
        return n;
    }

    /** Removes and returns up to {@code max} delivered notifications (oldest first). */
    public List<Notification> drain(int max) {
        List<Notification> out = new ArrayList<>(Math.min(max, 32));
        for (int i = 0; i < max; i++) {
            Notification n = delivered.poll();
            if (n == null) {
                break;
            }
            out.add(n);
        }
        return out;
    }

    public int pending() {
        return queue.size();
    }

    public long deliveredCount() {
        return deliveredCount.get();
    }

    private void consume() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                Notification n = queue.take();
                delivered.add(n);
                deliveredCount.incrementAndGet();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    @PreDestroy
    void shutdown() {
        worker.interrupt();
    }
}
