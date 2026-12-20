package com.crestlauncher.nullengine.render;

/**
 * Pre-1.19.3 stub: GPU vertex-buffer caching is disabled on 1.17.x - 1.19.2
 * (before Minecraft adopted {@code org.joml.Matrix4f}).
 */
public final class CachedGeometry implements AutoCloseable {
    private CachedGeometry() {
    }

    public long memoryBytes() {
        return 0L;
    }

    public boolean isClosed() {
        return true;
    }

    public boolean canHardwareInstance() {
        return false;
    }

    @Override
    public void close() {
    }
}
