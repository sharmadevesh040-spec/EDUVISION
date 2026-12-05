package com.eduvision.util;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;

/**
 * Small bounded, thread-safe cache whose entries expire after a fixed time-to-live.
 *
 * <p>Reads are lock-free ({@link ConcurrentHashMap}). Expired entries are removed lazily on read
 * and eagerly by {@link #cleanupExpired()}; writes are serialised only long enough to enforce the
 * bound and evict the oldest entry when the cache is full.
 *
 * @param <K> key type
 * @param <V> value type
 */
public final class TTLCache<K, V> {

    private final ConcurrentHashMap<K, Entry<V>> entries = new ConcurrentHashMap<>();
    private final Object evictionLock = new Object();
    private final AtomicLong sequence = new AtomicLong();
    private final long ttlMillis;
    private final int maxSize;
    private final LongSupplier clock;

    public TTLCache(long ttlMillis, int maxSize) {
        this(ttlMillis, maxSize, System::currentTimeMillis);
    }

    /** Visible for deterministic tests; production callers use the two-argument constructor. */
    TTLCache(long ttlMillis, int maxSize, LongSupplier clock) {
        if (ttlMillis <= 0) {
            throw new IllegalArgumentException("ttlMillis must be positive");
        }
        if (maxSize <= 0) {
            throw new IllegalArgumentException("maxSize must be positive");
        }
        this.ttlMillis = ttlMillis;
        this.maxSize = maxSize;
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public void put(K key, V value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        long now = clock.getAsLong();
        Entry<V> entry = new Entry<>(value, now + ttlMillis, sequence.incrementAndGet());
        synchronized (evictionLock) {
            entries.put(key, entry);
            removeExpired(now);
            while (entries.size() > maxSize) {
                K oldestKey = null;
                long oldestSequence = Long.MAX_VALUE;
                for (Map.Entry<K, Entry<V>> candidate : entries.entrySet()) {
                    if (candidate.getValue().sequence() < oldestSequence) {
                        oldestSequence = candidate.getValue().sequence();
                        oldestKey = candidate.getKey();
                    }
                }
                if (oldestKey == null) {
                    break;
                }
                entries.remove(oldestKey);
            }
        }
    }

    public V get(K key) {
        Entry<V> entry = entries.get(key);
        if (entry == null) {
            return null;
        }
        if (entry.expiresAt() <= clock.getAsLong()) {
            entries.remove(key, entry);
            return null;
        }
        return entry.value();
    }

    public V remove(K key) {
        Entry<V> removed = entries.remove(key);
        return removed == null ? null : removed.value();
    }

    /** @return number of live entries after purging anything that has expired. */
    public int size() {
        cleanupExpired();
        return entries.size();
    }

    /** @return number of expired entries purged by this call. */
    public int cleanupExpired() {
        synchronized (evictionLock) {
            return removeExpired(clock.getAsLong());
        }
    }

    public void clear() {
        entries.clear();
    }

    private int removeExpired(long now) {
        int removed = 0;
        for (Map.Entry<K, Entry<V>> candidate : entries.entrySet()) {
            if (candidate.getValue().expiresAt() <= now
                    && entries.remove(candidate.getKey(), candidate.getValue())) {
                removed++;
            }
        }
        return removed;
    }

    private record Entry<V>(V value, long expiresAt, long sequence) {
    }
}
