package com.crestlauncher.nullengine.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 1.21.x variant of {@code RecordingMultiBufferSource}: builders are created
 * from a {@link ByteBufferBuilder} and finished with {@code build()} →
 * {@link MeshData} (the 1.20.x {@code begin/endOrDiscardIfEmpty} API is gone).
 * Selected by build.gradle for {@code minecraft_version} starting with 1.21;
 * the 1.20.x variant lives in {@code src/main/java}.
 */
public final class RecordingMultiBufferSource implements MultiBufferSource {
    private static final int MAX_RENDER_TYPES_PER_ENTRY = 8;

    private final Map<RenderType, BufferBuilder> builders = new LinkedHashMap<>(4);
    private final Map<RenderType, ByteBufferBuilder> byteBuffers = new LinkedHashMap<>(4);
    private boolean aborted;

    @Override
    public VertexConsumer getBuffer(RenderType renderType) {
        BufferBuilder builder = builders.get(renderType);
        if (builder != null) {
            return builder;
        }
        if (builders.size() >= MAX_RENDER_TYPES_PER_ENTRY) {
            // Complex multi-pass/custom entity; abort caching and let vanilla draw.
            aborted = true;
        }
        int capacity = Math.max(256, Math.min(renderType.bufferSize(), 65_536));
        ByteBufferBuilder byteBuffer = new ByteBufferBuilder(capacity);
        builder = new BufferBuilder(byteBuffer, renderType.mode(), renderType.format());
        builders.put(renderType, builder);
        byteBuffers.put(renderType, byteBuffer);
        return builder;
    }

    public boolean isAborted() {
        return aborted;
    }

    /**
     * Uploads all recorded buffers into {@link CachedGeometry} instances and
     * clears internal builders. Returns an empty list if aborted or empty.
     */
    public List<CachedGeometry> bakeAndUpload() {
        if (aborted || builders.isEmpty()) {
            discardAll();
            return List.of();
        }
        // shortcut: GPU caching disabled on 1.21.5+ (VertexBuffer removed in
        // the GpuBuffer rewrite, see era165 CachedGeometry); recorded meshes
        // are discarded and callers fall back to vanilla rendering.
        for (BufferBuilder builder : builders.values()) {
            builder.build();
        }
        closeByteBuffers();
        builders.clear();
        return List.of();
    }

    /** Discards all in-flight builders without uploading to the GPU. */
    public void discardAll() {
        for (ByteBufferBuilder byteBuffer : byteBuffers.values()) {
            byteBuffer.discard();
        }
        closeByteBuffers();
        builders.clear();
    }

    private void closeByteBuffers() {
        for (ByteBufferBuilder byteBuffer : byteBuffers.values()) {
            byteBuffer.close();
        }
        byteBuffers.clear();
    }
}
