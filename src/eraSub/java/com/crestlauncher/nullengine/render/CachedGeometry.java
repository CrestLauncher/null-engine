package com.crestlauncher.nullengine.render;

import org.joml.Matrix4f;

import java.nio.FloatBuffer;

/**
 * Submit-era (1.21.9+ / 26.x) stub: GPU geometry caching is disabled here
 * (opt-in feature, default off; the culling gates are unaffected).
 *
 * <p>Intentionally free of {@code RenderType} and {@code VertexFormat}: the
 * {@code RenderType} package moved between Minecraft versions, and nothing on
 * this era creates or reads one.
 *
 * <p>shortcut: upgrade path is reimplementing upload/draw on
 * GpuBuffer/RenderPipeline when the cached pipeline is ported.
 * Blocked on this era: entity rendering goes through submit nodes
 * ({@code EntityRenderer.submit} + {@code SubmitNodeCollector}) instead
 * of an immediate {@code MultiBufferSource} draw, and that API changes
 * again in 26.2+, so there is no stable recording/draw hook to cache
 * through yet. Vanilla rendering always runs here (shader fallback and
 * all culling gates are unaffected).
 */
public final class CachedGeometry implements AutoCloseable {
    private CachedGeometry() {
    }

    public long memoryBytes() {
        return 0;
    }

    public boolean isClosed() {
        return true;
    }

    public boolean canHardwareInstance() {
        return false;
    }

    public boolean drawInstanced(FloatBuffer instanceMatrices, int instanceCount,
                                 int instanceVbo, Matrix4f projection) {
        return false;
    }

    public void draw(Matrix4f modelView, Matrix4f projection) {
    }

    public boolean beginInstancedBatch() {
        return false;
    }

    public void drawBoundInstance(Matrix4f modelView, Matrix4f projection) {
    }

    public void endInstancedBatch() {
    }

    @Override
    public void close() {
    }
}
