package com.crestlauncher.nullengine.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;

/**
 * Holds a single GPU-resident {@link VertexBuffer} baked for one {@link RenderType}.
 *
 * <p>All GL operations ({@link #upload}, {@link #draw}, {@link #close}) MUST
 * execute on the Minecraft render thread.
 */
public final class CachedGeometry implements AutoCloseable {
    private final RenderType renderType;
    private final VertexBuffer vertexBuffer;
    private final long memoryBytes;
    private boolean closed;

    private CachedGeometry(RenderType renderType, VertexBuffer vertexBuffer, long memoryBytes) {
        this.renderType = renderType;
        this.vertexBuffer = vertexBuffer;
        this.memoryBytes = memoryBytes;
    }

    /**
     * Uploads a completed {@link BufferBuilder.RenderedBuffer} to a static GPU
     * {@link VertexBuffer}. Returns {@code null} if the buffer is empty.
     */
    public static CachedGeometry upload(RenderType renderType, BufferBuilder.RenderedBuffer rendered) {
        if (rendered == null || rendered.isEmpty()) {
            if (rendered != null) {
                rendered.release();
            }
            return null;
        }
        BufferBuilder.DrawState drawState = rendered.drawState();
        long bytes = (long) drawState.vertexCount() * drawState.format().getVertexSize();
        VertexBuffer vbo = new VertexBuffer(VertexBuffer.Usage.STATIC);
        vbo.bind();
        vbo.upload(rendered);
        VertexBuffer.unbind();
        return new CachedGeometry(renderType, vbo, bytes);
    }

    public RenderType renderType() {
        return renderType;
    }

    public long memoryBytes() {
        return memoryBytes;
    }

    public boolean isClosed() {
        return closed;
    }

    /**
     * Draws this cached buffer with the given model-view matrix using the
     * {@link RenderType}'s own render state and active shader.
     */
    public void draw(Matrix4f modelView, Matrix4f projection) {
        if (closed) {
            return;
        }
        renderType.setupRenderState();
        ShaderInstance shader = RenderSystem.getShader();
        if (shader != null) {
            vertexBuffer.bind();
            vertexBuffer.drawWithShader(modelView, projection, shader);
            VertexBuffer.unbind();
        }
        renderType.clearRenderState();
    }

    /**
     * Binds this buffer and sets up render state once for instanced / batched
     * drawing of many identical entities sharing the same mesh.
     */
    public ShaderInstance beginInstancedBatch() {
        if (closed) {
            return null;
        }
        renderType.setupRenderState();
        ShaderInstance shader = RenderSystem.getShader();
        if (shader == null) {
            renderType.clearRenderState();
            return null;
        }
        vertexBuffer.bind();
        return shader;
    }

    /** Draws one instance while bound via {@link #beginInstancedBatch()}. */
    public void drawBoundInstance(Matrix4f modelView, Matrix4f projection, ShaderInstance shader) {
        if (!closed && shader != null) {
            vertexBuffer.drawWithShader(modelView, projection, shader);
        }
    }

    /** Unbinds the buffer and restores render state after an instanced batch. */
    public void endInstancedBatch() {
        VertexBuffer.unbind();
        renderType.clearRenderState();
    }

    @Override
    public void close() {
        if (!closed) {
            closed = true;
            vertexBuffer.close();
        }
    }
}
