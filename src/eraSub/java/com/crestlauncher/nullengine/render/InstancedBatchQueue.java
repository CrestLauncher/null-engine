package com.crestlauncher.nullengine.render;

/**
 * Submit-era (1.21.9+ / 26.x) stub: nothing is ever enqueued because GPU
 * geometry caching is disabled, so there is nothing to flush. Replaces the
 * shared JOML implementation, which relied on projection-matrix APIs that
 * changed in 1.21.6+.
 */
public final class InstancedBatchQueue {
    private InstancedBatchQueue() {
    }

    public static boolean isQueued(CachedGeometry geometry) {
        return false;
    }

    public static boolean isEmpty() {
        return true;
    }

    public static void flush() {
    }

    public static void clear() {
    }

    public static void releaseGl() {
    }
}
