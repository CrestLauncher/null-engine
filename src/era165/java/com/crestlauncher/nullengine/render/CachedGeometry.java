package com.crestlauncher.nullengine.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderTarget;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Consumer;

/**
 * 1.21.5–1.21.8 cached geometry on the GpuBuffer/RenderPass API
 * ({@code VertexBuffer} was removed in the 1.21.5 GpuBuffer rewrite).
 *
 * <p>Upload (render thread, at bake): the recorded {@link MeshData} vertex
 * and index bytes are copied into persistent {@link GpuBuffer}s. Draw:
 * one manual {@link RenderPass} on the main target using the
 * {@link RenderType}'s pipeline, default uniforms, and a per-draw
 * {@code DynamicTransforms} uniform carrying {@code modelView} — the same
 * shape vanilla's {@code BufferSource} and the Fabric rendering docs use.
 * Samplers are bound from {@code RenderSystem} shader textures (slot 0 =
 * entity texture set up by the render-type state, slot 1 = lightmap).
 * Hardware instancing is not available on this API yet
 * ({@link #drawInstanced} returns {@code false}); the batch queue falls
 * back to per-instance {@link #drawBoundInstance} draws.
 *
 * <p>Callers keep the Iris/shader fallback: {@code tryRenderCached} never
 * reaches this class while a shader pack is active.
 */
public final class CachedGeometry implements AutoCloseable {
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1.0f, 1.0f, 1.0f, 1.0f);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    private final RenderType renderType;
    private final GpuBuffer vertexBuffer;
    private final GpuBuffer indexBuffer;
    private final VertexFormat.IndexType indexType;
    private final int indexCount;
    private final long memoryBytes;
    private boolean closed;

    private CachedGeometry(RenderType renderType, GpuBuffer vertexBuffer, GpuBuffer indexBuffer,
                           VertexFormat.IndexType indexType, int indexCount, long memoryBytes) {
        this.renderType = renderType;
        this.vertexBuffer = vertexBuffer;
        this.indexBuffer = indexBuffer;
        this.indexType = indexType;
        this.indexCount = indexCount;
        this.memoryBytes = memoryBytes;
    }

    /**
     * Uploads recorded vertices/indexes into persistent GPU buffers.
     * {@code uploader} is the era-agnostic callback slot from the shared
     * signature (used by pre-1.21.5 eras to call {@code VertexBuffer.upload});
     * on this era {@code vertices} is the MeshData vertex buffer and the
     * index bytes arrive via {@link #uploadMesh}.
     */
    public static CachedGeometry upload(RenderType renderType, int vCount, VertexFormat format,
                                        VertexFormat.Mode mode, ByteBuffer vertices,
                                        Consumer<?> uploader) {
        return null; // superseded by uploadMesh (RecordingMultiBufferSource era165)
    }

    /** Uploads a finished {@link MeshData} (called by the era165 recorder at bake time). */
    public static CachedGeometry uploadMesh(RenderType renderType, MeshData mesh) {
        if (mesh == null || renderType == null) {
            return null;
        }
        MeshData.DrawState state = mesh.drawState();
        ByteBuffer vertexBytes = mesh.vertexBuffer();
        ByteBuffer indexBytes = mesh.indexBuffer();
        if (state.vertexCount() <= 0 || vertexBytes == null || indexBytes == null) {
            return null;
        }
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBuffer vb = RenderSystem.getDevice().createBuffer(
                () -> "nullengine cached vertices", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                vertexBytes.remaining());
        encoder.writeBuffer(vb.slice(0, vertexBytes.remaining()), vertexBytes);
        GpuBuffer ib = RenderSystem.getDevice().createBuffer(
                () -> "nullengine cached indexes", GpuBuffer.USAGE_INDEX | GpuBuffer.USAGE_COPY_DST,
                indexBytes.remaining());
        encoder.writeBuffer(ib.slice(0, indexBytes.remaining()), indexBytes);
        long bytes = (long) vertexBytes.remaining() + indexBytes.remaining();
        return new CachedGeometry(renderType, vb, ib, state.indexType(), state.indexCount(), bytes);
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
        return false;
    }

    public boolean drawInstanced(FloatBuffer instanceMatrices, int instanceCount,
                                 int instanceVbo, Matrix4f projection) {
        return false; // no instanced draw on the GpuBuffer path yet; queue falls back per-instance
    }

    /** Single-entity draw with the caller's model-view matrix. */
    public void draw(Matrix4f modelView, Matrix4f projection) {
        if (closed || indexCount <= 0) {
            return;
        }
        RenderPipeline pipeline = renderType.getRenderPipeline();
        RenderTarget target = Minecraft.getInstance().getMainRenderTarget();
        GpuBufferSlice dynamicTransforms = RenderSystem.getDynamicUniforms()
                .writeTransform(modelView, COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                target.getColorTexture(), OptionalInt.empty(),
                target.getDepthTexture(), OptionalDouble.empty())) {
            pass.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", dynamicTransforms);
            for (int slot = 0; slot < 2; slot++) {
                var texture = RenderSystem.getShaderTexture(slot);
                if (texture != null) {
                    pass.bindSampler("Sampler" + slot, texture);
                }
            }
            pass.setVertexBuffer(0, vertexBuffer);
            pass.setIndexBuffer(indexBuffer, indexType);
            pass.drawIndexed(0, indexCount);
        }
    }

    public boolean beginInstancedBatch() {
        return !closed;
    }

    public void drawBoundInstance(Matrix4f modelView, Matrix4f projection) {
        draw(modelView, projection);
    }

    public void endInstancedBatch() {
    }

    @Override
    public void close() {
        if (!closed) {
            closed = true;
            vertexBuffer.close();
            indexBuffer.close();
        }
    }
}
