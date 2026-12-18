package com.crestlauncher.nullengine.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL15C;

import java.nio.FloatBuffer;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Zero-allocation per-frame hardware-instanced batch queue.
 *
 * <p>Stores instance matrices in a reusable flat {@code float[]} buffer
 * (16 floats per instance — <b>zero {@code new Matrix4f()} allocations</b> per
 * frame). At {@link #flush()}, uploads each mesh group's instance buffer once
 * and calls {@link CachedGeometry#drawInstanced} to render all identical
 * resting entities in <b>one {@code glDrawArraysInstanced} call</b>.
 *
 * <p>Automatically falls back to {@link CachedGeometry#drawBoundInstance} if
 * the geometry format isn't eligible for hardware instancing or the GL 3.3
 * instanced shader is unavailable.
 */
public final class InstancedBatchQueue {
    private static final int FLOATS_PER_MAT4 = 16;
    private static final Map<CachedGeometry, MatrixList> QUEUE = new IdentityHashMap<>(64);
    private static final Matrix4f SCRATCH_MAT = new Matrix4f();

    private static int queuedCount;
    private static int instanceVbo;
    private static FloatBuffer uploadBuf;

    private InstancedBatchQueue() {
    }

    public static void enqueue(CachedGeometry geometry, Matrix4f modelView) {
        MatrixList list = QUEUE.get(geometry);
        if (list == null) {
            list = new MatrixList(64);
            QUEUE.put(geometry, list);
        }
        list.add(modelView);
        queuedCount++;
    }

    public static boolean isEmpty() {
        return queuedCount == 0;
    }

    /** Uploads each shared group once and draws all instances in 1 GL call. */
    public static void flush() {
        if (queuedCount == 0) {
            return;
        }
        // RenderSystem.getProjectionMatrix() removed in 1.21.6; GameRenderer
        // variant exists on all eras (int fov widens to its float/double param).
        Matrix4f projection = Minecraft.getInstance().gameRenderer.getProjectionMatrix(Minecraft.getInstance().options.fov().get());
        for (Map.Entry<CachedGeometry, MatrixList> entry : QUEUE.entrySet()) {
            CachedGeometry geom = entry.getKey();
            MatrixList list = entry.getValue();
            int count = list.count;
            if (geom.isClosed() || count == 0) {
                list.clear();
                continue;
            }

            boolean drewInstanced = false;
            if (geom.canHardwareInstance()) {
                ensureInstanceVbo();
                FloatBuffer buf = ensureUploadBuffer(count * FLOATS_PER_MAT4);
                buf.clear();
                buf.put(list.data, 0, count * FLOATS_PER_MAT4);
                buf.flip();
                drewInstanced = geom.drawInstanced(buf, count, instanceVbo, projection);
            }

            if (!drewInstanced) {
                // Fallback path: shared VBO bind + per-instance draw.
                if (geom.beginInstancedBatch()) {
                    for (int i = 0; i < count; i++) {
                        SCRATCH_MAT.set(list.data, i * FLOATS_PER_MAT4);
                        geom.drawBoundInstance(SCRATCH_MAT, projection);
                    }
                    geom.endInstancedBatch();
                }
            }
            list.clear();
        }
        queuedCount = 0;
    }

    public static void clear() {
        for (MatrixList list : QUEUE.values()) {
            list.clear();
        }
        queuedCount = 0;
    }

    public static void releaseGl() {
        clear();
        QUEUE.clear();
        if (instanceVbo != 0) {
            GL15C.glDeleteBuffers(instanceVbo);
            instanceVbo = 0;
        }
        uploadBuf = null;
    }

    private static void ensureInstanceVbo() {
        if (instanceVbo == 0) {
            instanceVbo = GL15C.glGenBuffers();
        }
    }

    private static FloatBuffer ensureUploadBuffer(int floatCount) {
        if (uploadBuf == null || uploadBuf.capacity() < floatCount) {
            int newCap = Math.max(floatCount, uploadBuf == null ? 1024 * FLOATS_PER_MAT4 : uploadBuf.capacity() * 2);
            uploadBuf = BufferUtils.createFloatBuffer(newCap);
        }
        return uploadBuf;
    }

    private static final class MatrixList {
        float[] data;
        int count;

        MatrixList(int initialInstances) {
            this.data = new float[initialInstances * FLOATS_PER_MAT4];
        }

        void add(Matrix4f mat) {
            int offset = count * FLOATS_PER_MAT4;
            if (offset + FLOATS_PER_MAT4 > data.length) {
                data = Arrays.copyOf(data, Math.max(data.length * 2, offset + FLOATS_PER_MAT4));
            }
            mat.get(data, offset);
            count++;
        }

        void clear() {
            count = 0;
        }
    }
}
