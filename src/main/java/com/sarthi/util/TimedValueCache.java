package com.sarthi.util;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * One cached value with a time-to-live, for read-heavy summaries that hold no per-user data
 * (e.g. Railway Board rejection summaries). Concurrent callers during a refresh share one load.
 */
public final class TimedValueCache<T> {

    private final long ttlNanos;
    private T value;
    private long loadedAt;

    public TimedValueCache(Duration ttl) {
        this.ttlNanos = ttl.toNanos();
    }

    /** Cached value while fresh, else loads it once (other callers wait for that load). */
    public synchronized T get(Supplier<T> loader) {
        if (value == null || System.nanoTime() - loadedAt > ttlNanos) {
            value = loader.get();
            loadedAt = System.nanoTime();
        }
        return value;
    }

    /** Drops the value so the next call reloads (call after any write that changes it). */
    public synchronized void evict() {
        value = null;
    }
}
