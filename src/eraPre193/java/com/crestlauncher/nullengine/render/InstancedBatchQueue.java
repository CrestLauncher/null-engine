package com.crestlauncher.nullengine.render;

/**
 * Pre-1.19.3 stub (Minecraft 1.17.x - 1.19.2 lack {@code org.joml.Matrix4f}).
 * Keeps all culling, subpixel, occlusion, shadow, nametag, particle, and
 * Anim LOD optimizations active without requiring JOML.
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
