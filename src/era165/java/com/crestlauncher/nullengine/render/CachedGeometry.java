package com.crestlauncher.nullengine.render;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.function.Consumer;

/**
 * 1.21.5+ stub: {@code VertexBuffer} was removed in the GpuBuffer rewrite,
 * so GPU geometry caching is disabled on this era (opt-in feature, default
 * off; the culling gates are unaffected). {@link #upload} always returns
 * null and callers fall back to vanilla rendering.
 *
 * <p>shortcut: upgrade path is reimplementing upload/draw on
 * GpuBuffer/RenderPipeline when the cached pipeline is ported.
 */
public final class CachedGeometry implements AutoCloseable {
    private final RenderType renderType;

    private CachedGeometry(RenderType renderType) {
        this.renderType = renderType;
    }

    public static CachedGeometry upload(RenderType renderType, int vCount, VertexFormat format,
                                        VertexFormat.Mode mode, ByteBuffer vertices,
                                        Consumer<?> uploader) {
        return null;
    }

    public RenderType renderType() {
        return renderType;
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
