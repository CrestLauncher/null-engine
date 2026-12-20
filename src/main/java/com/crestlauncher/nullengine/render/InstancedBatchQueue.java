package com.crestlauncher.nullengine.render;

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
 * <p>Callers on pre-1.21.6 eras pass the live {@code RenderSystem.getProjectionMatrix()}
 * so sprint, speed potion, spyglass, and underwater FOV modifiers stay accurate.
 * Automatically falls back to {@link CachedGeometry#drawBoundInstance} if the
 * geometry format isn't eligible for hardware instancing or the GL 3.3 shader
 * is unavailable.
 */
public final class InstancedBatchQueue {
    private static final int FLOATS_PER_MAT4 = 16;
    private static final Map<CachedGeometry, MatrixList> QUEUE = new IdentityHashMap<>(64);
    private static final Matrix4f SCRATCH_MAT = new Matrix4f();
    private static final Matrix4f CACHED_PROJ = new Matrix4f();

    private static boolean hasCachedProj;
    private static int queuedCount;
    private static int instanceVbo;
    private static FloatBuffer uploadBuf;

    private InstancedBatchQueue() {
    }

    /** Enqueues an instance using the last captured or fallback projection matrix. */
    public static void enqueue(CachedGeometry geometry, Matrix4f modelView) {
        MatrixList list = QUEUE.get(geometry);
        if (list == null) {
            list = new MatrixList(64);
            QUEUE.put(geometry, list);
        }
        list.add(modelView);
        queuedCount++;
    }

    /** Enqueues an instance and records the live projection matrix for this flush. */
    public static void enqueue(CachedGeometry geometry, Matrix4f modelView, Matrix4f projection) {
        if (projection != null) {
            CACHED_PROJ.set(projection);
            hasCachedProj = true;
        }
        enqueue(geometry, modelView);
    }

    /** Returns {@code true} if {@code geometry} has pending draws in the current frame. */
    public static boolean isQueued(CachedGeometry geometry) {
        if (queuedCount == 0 || geometry == null) {
            return false;
        }
        MatrixList list = QUEUE.get(geometry);
        return list != null && list.count > 0;
    }

    public static boolean isEmpty() {
        return queuedCount == 0;
    }

    /** Uploads each shared group once and draws all instances in 1 GL call. */
    public static void flush() {
        if (queuedCount == 0) {
            return;
        }
        // Prefer the live projection matrix captured from RenderSystem.getProjectionMatrix()
        // so sprint/spyglass/potion FOV modifiers are preserved; fall back cleanly on 1.21.6+.
        Matrix4f projection = hasCachedProj
                ? CACHED_PROJ
                : Minecraft.getInstance().gameRenderer.getProjectionMatrix((int) Math.round(VersionCompat.getFovDegrees(Minecraft.getInstance())));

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
        hasCachedProj = false;
    }

    public static void clear() {
        for (MatrixList list : QUEUE.values()) {
            list.clear();
        }
        queuedCount = 0;
        hasCachedProj = false;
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
