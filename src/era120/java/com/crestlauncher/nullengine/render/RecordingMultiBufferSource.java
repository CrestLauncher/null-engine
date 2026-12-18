package com.crestlauncher.nullengine.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A {@link MultiBufferSource} that records geometry emitted by a vanilla
 * entity or block-entity renderer into per-{@link RenderType}
 * {@link BufferBuilder}s, then uploads each non-empty batch into a GPU
 * {@link CachedGeometry}.
 *
 * <p>Preserves insertion order of {@link RenderType}s so translucent layers
 * (such as sign text or overlays) draw in the same order as vanilla.
 */
public final class RecordingMultiBufferSource implements MultiBufferSource {
    private static final int MAX_RENDER_TYPES_PER_ENTRY = 8;

    private final Map<RenderType, BufferBuilder> builders = new LinkedHashMap<>(4);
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
        builder = new BufferBuilder(capacity);
        builder.begin(renderType.mode(), renderType.format());
        builders.put(renderType, builder);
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
        for (Map.Entry<RenderType, BufferBuilder> entry : builders.entrySet()) {
            BufferBuilder builder = entry.getValue();
            if (!builder.building()) {
                continue;
            }
            var rendered = builder.endOrDiscardIfEmpty();
            if (rendered != null) {
                var drawState = rendered.drawState();
                CachedGeometry geom = CachedGeometry.upload(entry.getKey(), drawState.vertexCount(),
                        drawState.format(), drawState.mode(), rendered.vertexBuffer(), vb -> vb.upload(rendered));
                if (geom != null) {
                    result.add(geom);
                }
            }
        }
        builders.clear();
        return result;
    }

    /** Discards all in-flight builders without uploading to the GPU. */
    public void discardAll() {
        for (BufferBuilder builder : builders.values()) {
            if (builder.building()) {
                builder.discard();
            }
        }
        builders.clear();
    }
}
