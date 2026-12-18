package com.crestlauncher.nullengine.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL31C;
import org.lwjgl.opengl.GL33C;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.function.Consumer;

/**
 * Holds a single GPU-resident {@link VertexBuffer} baked for one {@link RenderType}.
 *
 * <p>Supports two draw paths:
 * <ol>
 *   <li><b>Hardware instancing</b> ({@link #drawInstanced}) via
 *       {@link GL31C#glDrawArraysInstanced} with a per-instance {@code mat4}
 *       buffer when the format is {@link DefaultVertexFormat#NEW_ENTITY} and
 *       the GL 3.3 instanced shader is ready. Draws thousands of identical
 *       resting entities in <b>1 draw call</b>.</li>
 *   <li><b>Fallback batched draw</b> via {@link VertexBuffer#drawWithShader}
 *       for any other vertex format or if hardware instancing fails to init.</li>
 * </ol>
 *
 * <p>All GL operations MUST execute on the Minecraft render thread.
 */
public final class CachedGeometry implements AutoCloseable {
    private final RenderType renderType;
    private final VertexBuffer vertexBuffer;
    private final long memoryBytes;
    private final int vertexCount;
    private final boolean canHardwareInstance;

    // Standalone GL VAO/VBO used only for true hardware instancing (GL_TRIANGLES or GL_QUADS expanded).
    private int rawVao;
    private int rawVbo;
    private int rawVertexCount;
    private boolean closed;

    private CachedGeometry(RenderType renderType, VertexBuffer vertexBuffer,
                           long memoryBytes, int vertexCount,
                           int rawVao, int rawVbo, int rawVertexCount) {
        this.renderType = renderType;
        this.vertexBuffer = vertexBuffer;
        this.memoryBytes = memoryBytes;
        this.vertexCount = vertexCount;
        this.rawVao = rawVao;
        this.rawVbo = rawVbo;
        this.rawVertexCount = rawVertexCount;
        this.canHardwareInstance = (rawVao != 0 && rawVertexCount > 0);
    }

    /**
     * Uploads baked vertices to a static GPU {@link VertexBuffer} and (when
     * eligible) copies them into a GL-instancing VAO so identical entities
     * draw in one GL call. Era-agnostic: callers pass the draw metrics plus
     * an {@code uploader} performing the version-specific
     * {@code VertexBuffer.upload(...)} on their finished buffer object.
     */
    public static CachedGeometry upload(RenderType renderType, int vCount, VertexFormat format,
                                        VertexFormat.Mode mode, ByteBuffer vertices,
                                        Consumer<VertexBuffer> uploader) {
        if (vCount <= 0 || vertices == null) {
            return null;
        }
        long bytes = (long) vCount * format.getVertexSize();

        int vao = 0;
        int vbo = 0;
        int triVertCount = 0;

        // If NEW_ENTITY + QUADS, expand quads to triangles once on bake for true glDrawArraysInstanced.
        if (format == DefaultVertexFormat.NEW_ENTITY
                && mode == VertexFormat.Mode.QUADS
                && vCount >= 4 && (vCount % 4 == 0)) {
            int stride = 36;
            ByteBuffer dup = vertices.duplicate();
            int start = dup.position();
            if (format.getVertexSize() == stride && dup.remaining() >= vCount * stride) {
                int quadCount = vCount / 4;
                triVertCount = quadCount * 6;
                ByteBuffer triBuf = org.lwjgl.BufferUtils.createByteBuffer(triVertCount * stride);
                byte[] vert = new byte[stride];
                int[] order = {0, 1, 2, 0, 2, 3};
                for (int q = 0; q < quadCount; q++) {
                    int base = start + q * 4 * stride;
                    for (int k = 0; k < 6; k++) {
                        dup.position(base + order[k] * stride);
                        dup.get(vert, 0, stride);
                        triBuf.put(vert, 0, stride);
                    }
                }
                triBuf.flip();

                vao = GL30C.glGenVertexArrays();
                vbo = GL15C.glGenBuffers();
                GL30C.glBindVertexArray(vao);
                GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER, vbo);
                GL15C.glBufferData(GL15C.GL_ARRAY_BUFFER, triBuf, GL15C.GL_STATIC_DRAW);

                // Attribute 0: Position (3 floats, offset 0)
                GL20C.glEnableVertexAttribArray(0);
                GL20C.glVertexAttribPointer(0, 3, GL11C.GL_FLOAT, false, stride, 0L);
                // Attribute 1: Color (4 ubytes normalized, offset 12)
                GL20C.glEnableVertexAttribArray(1);
                GL20C.glVertexAttribPointer(1, 4, GL11C.GL_UNSIGNED_BYTE, true, stride, 12L);
                // Attribute 2: UV0 (2 floats, offset 16)
                GL20C.glEnableVertexAttribArray(2);
                GL20C.glVertexAttribPointer(2, 2, GL11C.GL_FLOAT, false, stride, 16L);
                // Attribute 3: UV2 lightmap (2 shorts, offset 28)
                GL20C.glEnableVertexAttribArray(3);
                GL30C.glVertexAttribIPointer(3, 2, GL11C.GL_SHORT, stride, 28L);

                GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER, 0);
                GL30C.glBindVertexArray(0);
                bytes += (long) triVertCount * stride;
            }
        }

        VertexBuffer mcVbo = new VertexBuffer(VertexBuffer.Usage.STATIC);
        mcVbo.bind();
        uploader.accept(mcVbo);
        VertexBuffer.unbind();
        return new CachedGeometry(renderType, mcVbo, bytes, vCount, vao, vbo, triVertCount);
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

    public boolean canHardwareInstance() {
        return canHardwareInstance;
    }

    /**
     * Draws {@code instanceCount} copies in ONE {@code glDrawArraysInstanced}
     * call using {@code instanceMatrices} (16 floats per instance).
     *
     * @return {@code true} if drawn via hardware instancing, {@code false} to fall back
     */
    public boolean drawInstanced(FloatBuffer instanceMatrices, int instanceCount,
                                 int instanceVbo, Matrix4f projection) {
        if (closed || !canHardwareInstance || instanceCount <= 0) {
            return false;
        }
        int program = InstancedShader.ensureProgram();
        if (program == 0) {
            return false;
        }

        renderType.setupRenderState();
        int prevProgram = GL11C.glGetInteger(GL20C.GL_CURRENT_PROGRAM);
        int prevVao = GL11C.glGetInteger(GL30C.GL_VERTEX_ARRAY_BINDING);
        int prevArrayBuf = GL11C.glGetInteger(GL15C.GL_ARRAY_BUFFER_BINDING);

        GL20C.glUseProgram(program);
        InstancedShader.uploadUniforms(projection);

        GL30C.glBindVertexArray(rawVao);
        GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER, instanceVbo);
        GL15C.glBufferData(GL15C.GL_ARRAY_BUFFER, instanceMatrices, GL15C.GL_STREAM_DRAW);

        // Bind per-instance mat4 across attribute locations 4, 5, 6, 7.
        int matStride = 64;
        for (int col = 0; col < 4; col++) {
            int loc = 4 + col;
            GL20C.glEnableVertexAttribArray(loc);
            GL20C.glVertexAttribPointer(loc, 4, GL11C.GL_FLOAT, false, matStride, col * 16L);
            GL33C.glVertexAttribDivisor(loc, 1);
        }

        GL31C.glDrawArraysInstanced(GL11C.GL_TRIANGLES, 0, rawVertexCount, instanceCount);

        for (int col = 0; col < 4; col++) {
            GL33C.glVertexAttribDivisor(4 + col, 0);
            GL20C.glDisableVertexAttribArray(4 + col);
        }

        GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER, prevArrayBuf);
        GL30C.glBindVertexArray(prevVao);
        GL20C.glUseProgram(prevProgram);
        renderType.clearRenderState();
        return true;
    }

    /** Fallback single-entity draw. */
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

    public boolean beginInstancedBatch() {
        if (closed) {
            return false;
        }
        renderType.setupRenderState();
        if (RenderSystem.getShader() == null) {
            renderType.clearRenderState();
            return false;
        }
        vertexBuffer.bind();
        return true;
    }

    public void drawBoundInstance(Matrix4f modelView, Matrix4f projection) {
        if (!closed) {
            ShaderInstance shader = RenderSystem.getShader();
            if (shader != null) {
                vertexBuffer.drawWithShader(modelView, projection, shader);
            }
        }
    }

    public void endInstancedBatch() {
        VertexBuffer.unbind();
        renderType.clearRenderState();
    }

    @Override
    public void close() {
        if (!closed) {
            closed = true;
            vertexBuffer.close();
            if (rawVbo != 0) {
                GL15C.glDeleteBuffers(rawVbo);
                rawVbo = 0;
            }
            if (rawVao != 0) {
                GL30C.glDeleteVertexArrays(rawVao);
                rawVao = 0;
            }
        }
    }
}
