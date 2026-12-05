package com.eduvision.concurrent;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotificationServiceTest {

    @Test
    void workerConsumesQueuedNotifications() throws Exception {
        NotificationService service = new NotificationService();
        try {
            for (int i = 0; i < 25; i++) {
                service.enqueue("TEST", "message " + i);
            }

            long deadline = System.currentTimeMillis() + 3000;
            while (service.deliveredCount() < 25 && System.currentTimeMillis() < deadline) {
                Thread.sleep(20);
            }

            assertEquals(25, service.deliveredCount());
            List<NotificationService.Notification> drained = service.drain(10);
            assertEquals(10, drained.size());
            assertTrue(drained.get(0).createdAt().isBefore(Instant.now().plusSeconds(1)));
        } finally {
            service.shutdown();
        }
    }
}
