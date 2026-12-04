package com.eduvision.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

/** Expiry, bound enforcement and basic concurrency safety for the generic TTL cache. */
class TTLCacheTest {

    @Test
    void entriesExpireAfterTtl() {
        AtomicLong clock = new AtomicLong(0L);
        TTLCache<String, Integer> cache = new TTLCache<>(100L, 10, clock::get);

        cache.put("a", 1);
        cache.put("b", 2);
        assertEquals(Integer.valueOf(1), cache.get("a"));

        clock.addAndGet(100L);
        assertNull(cache.get("a"));
        assertEquals(1, cache.cleanupExpired()); // "a" was already purged by the failed get
        assertEquals(0, cache.size());
    }

    @Test
    void cacheNeverExceedsBoundAndEvictsOldest() {
        TTLCache<String, Integer> cache = new TTLCache<>(10_000L, 2);

        cache.put("a", 1);
        cache.put("b", 2);
        cache.put("c", 3);

        assertEquals(2, cache.size());
        assertNull(cache.get("a"));
        assertEquals(Integer.valueOf(3), cache.get("c"));
    }

    @Test
    void removeAndClearWork() {
        TTLCache<String, Integer> cache = new TTLCache<>(1_000L, 4);
        cache.put("a", 1);
        assertEquals(Integer.valueOf(1), cache.remove("a"));
        assertNull(cache.remove("a"));
        cache.put("b", 2);
        cache.clear();
        assertEquals(0, cache.size());
    }

    @Test
    void concurrentPutGetDoesNotThrowOrBreakTheBound() throws Exception {
        TTLCache<Integer, Integer> cache = new TTLCache<>(60_000L, 32);
        ExecutorService pool = Executors.newFixedThreadPool(4);
        List<Future<?>> futures = new ArrayList<>();
        for (int thread = 0; thread < 4; thread++) {
            final int seed = thread;
            futures.add(pool.submit(() -> {
                ThreadLocalRandom random = ThreadLocalRandom.current();
                for (int i = 0; i < 500; i++) {
                    int key = random.nextInt(200) + seed;
                    cache.put(key, i);
                    cache.get(key);
                    if (i % 17 == 0) {
                        cache.remove(key);
                    }
                }
            }));
        }
        for (Future<?> future : futures) {
            future.get(15, TimeUnit.SECONDS);
        }
        pool.shutdownNow();
        assertTrue(cache.size() <= 32);
    }

    @Test
    void rejectsInvalidConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> new TTLCache<>(0L, 1));
        assertThrows(IllegalArgumentException.class, () -> new TTLCache<>(1L, 0));
    }
}
