package com.crestlauncher.nullengine.cull;

import com.crestlauncher.nullengine.render.FrameState;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * Off-thread occlusion culling (only used when EntityCulling is absent).
 *
 * <p>Threading contract: the render thread snapshots everything up front —
 * sample points as primitive doubles plus the sorted occluder-voxel array
 * from {@link OcclusionRay#snapshotOccluders} — then a single daemon worker
 * evaluates the segments against that immutable snapshot
 * ({@link CullMath#segmentOccludedByVoxels}). The worker never touches the
 * level, entities, or any shared mutable scratch object. While a check is
 * in flight (or the per-frame ray budget is spent) the entity is shown:
 * unsure means visible. Completed results are reused only briefly
 * ({@code occlusionCacheTicks}, and only while camera/entity barely moved).
 * {@link #shutdown()} stops the worker cleanly on disconnect.
 */
public final class AsyncOcclusion {
    private static final double CAM_MOVE_SQ = 0.5 * 0.5;
    private static final double ENTITY_MOVE_SQ = 0.15 * 0.15;
    private static final int MAX_RESULTS = 16_384;

    private static final ConcurrentHashMap<Integer, Entry> RESULTS = new ConcurrentHashMap<>();
    private static final java.util.Set<Integer> IN_FLIGHT = ConcurrentHashMap.newKeySet();
    private static volatile ExecutorService worker;

    private AsyncOcclusion() {
    }

    /**
     * Render-thread entry point (mirrors {@code OcclusionCache}'s contract).
     * Returns a fresh cached verdict when available; otherwise submits a
     * snapshot check and returns {@code false} (visible) until it lands.
     */
    public static boolean isOccluded(Level level, int entityId, AABB box,
                                     double camX, double camY, double camZ,
                                     double entityX, double entityY, double entityZ,
                                     int cacheTicks, long nowTick) {
        if (level == null || box == null) {
            return false;
        }
        if (cacheTicks > 0) {
            Entry e = RESULTS.get(entityId);
            if (e != null && nowTick >= e.tick && (nowTick - e.tick) < cacheTicks
                    && near(camX, camY, camZ, e.camX, e.camY, e.camZ, CAM_MOVE_SQ)
                    && near(entityX, entityY, entityZ, e.ex, e.ey, e.ez, ENTITY_MOVE_SQ)) {
                return e.occluded;
            }
        }
        if (IN_FLIGHT.contains(entityId) || !FrameState.tryConsumeOcclusionRay()) {
            return false;
        }
        ExecutorService exec = worker();
        if (exec == null) {
            return false;
        }
        // Snapshot on the render thread: primitive points + occluder voxels.
        double[] points = new double[OcclusionRay.MAX_SAMPLE_POINTS * 3];
        int pointCount = OcclusionRay.writeSamplePoints(box, points);
        long[] occluders = OcclusionRay.snapshotOccluders(level, camX, camY, camZ, points, pointCount);
        double[] segments = Arrays.copyOf(points, pointCount * 3);
        IN_FLIGHT.add(entityId);
        try {
            exec.execute(() -> {
                try {
                    boolean occluded = true;
                    for (int p = 0; occluded && p < pointCount; p++) {
                        occluded = CullMath.segmentOccludedByVoxels(occluders,
                                camX, camY, camZ, segments[p * 3], segments[p * 3 + 1], segments[p * 3 + 2]);
                    }
                    if (RESULTS.size() >= MAX_RESULTS) {
                        RESULTS.clear();
                    }
                    RESULTS.put(entityId, new Entry(nowTick, camX, camY, camZ,
                            entityX, entityY, entityZ, occluded));
                } finally {
                    IN_FLIGHT.remove(entityId);
                }
            });
        } catch (RejectedExecutionException e) {
            IN_FLIGHT.remove(entityId);
            return false;
        }
        return false;
    }

    /** Stops the worker and drops all pending/cached results (call on disconnect). */
    public static void shutdown() {
        ExecutorService exec = worker;
        worker = null;
        RESULTS.clear();
        IN_FLIGHT.clear();
        if (exec != null) {
            exec.shutdownNow();
        }
    }

    private static ExecutorService worker() {
        ExecutorService exec = worker;
        if (exec != null && !exec.isShutdown()) {
            return exec;
        }
        synchronized (AsyncOcclusion.class) {
            if (worker == null || worker.isShutdown()) {
                worker = Executors.newSingleThreadExecutor(r -> {
                    Thread t = new Thread(r, "nullengine-occlusion");
                    t.setDaemon(true);
                    return t;
                });
            }
            return worker;
        }
    }

    private static boolean near(double ax, double ay, double az, double bx, double by, double bz, double limitSq) {
        double dx = ax - bx;
        double dy = ay - by;
        double dz = az - bz;
        return dx * dx + dy * dy + dz * dz <= limitSq;
    }

    private static final class Entry {
        final long tick;
        final double camX;
        final double camY;
        final double camZ;
        final double ex;
        final double ey;
        final double ez;
        final boolean occluded;

        Entry(long tick, double camX, double camY, double camZ,
              double ex, double ey, double ez, boolean occluded) {
            this.tick = tick;
            this.camX = camX;
            this.camY = camY;
            this.camZ = camZ;
            this.ex = ex;
            this.ey = ey;
            this.ez = ez;
            this.occluded = occluded;
        }
    }
}
