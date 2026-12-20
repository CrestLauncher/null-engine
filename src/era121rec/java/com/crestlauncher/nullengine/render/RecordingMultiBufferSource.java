package com.crestlauncher.nullengine.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import java.util.ArrayList;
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
        List<CachedGeometry> result = new ArrayList<>(builders.size());
        try {
            for (Map.Entry<RenderType, BufferBuilder> entry : builders.entrySet()) {
                MeshData mesh = entry.getValue().build();
                if (mesh != null) {
                    var drawState = mesh.drawState();
                    if (drawState.vertexCount() > 0) {
                        CachedGeometry geom = CachedGeometry.upload(entry.getKey(), drawState.vertexCount(),
                                drawState.format(), drawState.mode(), mesh.vertexBuffer(), vb -> vb.upload(mesh));
                        if (geom != null) {
                            result.add(geom);
                        }
                    } else {
                        mesh.close();
                    }
                }
            }
        } finally {
            closeByteBuffers();
            builders.clear();
        }
        return result;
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
