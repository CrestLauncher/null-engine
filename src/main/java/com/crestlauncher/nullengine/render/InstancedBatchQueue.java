package com.crestlauncher.nullengine.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-frame instanced batch queue for resting entities that share identical
 * {@link CachedGeometry} buffers.
 *
 * <p>When {@code entityInstancing} is enabled, {@link StaticEntityRenderer}
 * queues each instance's model-view matrix here instead of binding/unbinding
 * the VBO and render state per entity. At the end of entity rendering,
 * {@link #flush()} binds each shared GPU buffer exactly once and draws all
 * queued instances with updated model-view matrices.
 */
public final class InstancedBatchQueue {
    private static final Map<CachedGeometry, List<Matrix4f>> QUEUE = new IdentityHashMap<>(64);
    private static int queuedCount;

    private InstancedBatchQueue() {
    }

    public static void enqueue(CachedGeometry geometry, Matrix4f modelView) {
        QUEUE.computeIfAbsent(geometry, k -> new ArrayList<>(16)).add(new Matrix4f(modelView));
        queuedCount++;
    }

    public static boolean isEmpty() {
        return queuedCount == 0;
    }

    /** Binds each shared buffer once and draws all queued instances. */
    public static void flush() {
        if (queuedCount == 0) {
            return;
        }
        Matrix4f projection = RenderSystem.getProjectionMatrix();
        for (Map.Entry<CachedGeometry, List<Matrix4f>> entry : QUEUE.entrySet()) {
            CachedGeometry geom = entry.getKey();
            List<Matrix4f> matrices = entry.getValue();
            if (geom.isClosed() || matrices.isEmpty()) {
                matrices.clear();
                continue;
            }
            ShaderInstance shader = geom.beginInstancedBatch();
            if (shader != null) {
                for (int i = 0; i < matrices.size(); i++) {
                    geom.drawBoundInstance(matrices.get(i), projection, shader);
                }
                geom.endInstancedBatch();
            }
            matrices.clear();
        }
        queuedCount = 0;
    }

    public static void clear() {
        QUEUE.clear();
        queuedCount = 0;
    }
}
