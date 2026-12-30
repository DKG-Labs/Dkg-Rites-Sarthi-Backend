package com.sarthi.util;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Small in-memory cache with a time-to-live, for heavy read-only dashboard queries. Per key, only one caller
 * loads at a time; callers that arrive meanwhile wait and reuse that result instead of running the query again.
 * Per server instance (each App Service instance keeps its own copy).
 */
public final class TtlCache<K, V> {

    private record Entry<V>(V value, long loadedAt) {}

    private final long ttlMillis;
    private final Map<K, Entry<V>> entries = new ConcurrentHashMap<>();
    private final Map<K, Object> locks = new ConcurrentHashMap<>();

    public TtlCache(long ttlMillis) {
        this.ttlMillis = ttlMillis;
    }

    /** Cached value of the key if still fresh, else loads it (once) and caches it. Failures are not cached. */
    public V get(K key, Supplier<V> loader) {
        V fresh = freshValue(key);
        if (fresh != null) return fresh;
        synchronized (locks.computeIfAbsent(key, k -> new Object())) {
            fresh = freshValue(key);
            if (fresh != null) return fresh;
            V value = loader.get();
            if (value != null) entries.put(key, new Entry<>(value, System.currentTimeMillis()));
            return value;
        }
    }

    /** Fresh cached value of the key, or null (no loading). For callers that batch-load many keys in one query. */
    public V peek(K key) {
        return freshValue(key);
    }

    /** Stores a value loaded elsewhere (e.g. one bulk query for many keys). Null values are not stored. */
    public void put(K key, V value) {
        if (value != null) entries.put(key, new Entry<>(value, System.currentTimeMillis()));
    }

    public void clear() {
        entries.clear();
    }

    private V freshValue(K key) {
        Entry<V> e = entries.get(key);
        return e != null && System.currentTimeMillis() - e.loadedAt() < ttlMillis ? e.value() : null;
    }
}
