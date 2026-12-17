package com.crestlauncher.nullengine.util;

import java.util.function.Supplier;

/**
 * Lightweight bounded object pool for hot-path scratch objects (render-thread
 * or single-threaded use).
 *
 * <p>Avoids repeated heap allocations in per-frame loops without risking
 * unbounded memory retention. Calling {@link #release(Object)} when full
 * simply discards the instance for GC.
 */
public final class ObjectPool<T> {
    private final Object[] items;
    private final Supplier<T> factory;
    private int size;

    public ObjectPool(int maxCapacity, Supplier<T> factory) {
        if (maxCapacity < 1) {
            throw new IllegalArgumentException("maxCapacity must be >= 1");
        }
        this.items = new Object[maxCapacity];
        this.factory = factory;
    }

    @SuppressWarnings("unchecked")
    public T acquire() {
        if (size > 0) {
            int idx = --size;
            T value = (T) items[idx];
            items[idx] = null;
            return value;
        }
        return factory.get();
    }

    public void release(T value) {
        if (value != null && size < items.length) {
            items[size++] = value;
        }
    }

    public void clear() {
        for (int i = 0; i < size; i++) {
            items[i] = null;
        }
        size = 0;
    }

    public int pooledCount() {
        return size;
    }
}
