package com.crestlauncher.nullengine.cull;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Allocation-free, zero-reflection voxel traversal (Amanatides &amp; Woo DDA)
 * used by the opt-in occlusion cull.
 *
 * <p>A block occludes only when both {@code canOcclude()} and
 * {@code isCollisionShapeFullBlock(level, pos)} are {@code true} — direct
 * Mojang-mapped calls that Loom remaps cleanly for production Intermediary
 * runtimes on every supported Minecraft era (zero reflection, zero boxing).
 * Glass, slabs, fences, and fancy-mode leaves never occlude.
 *
 * <p>Box occlusion tests the center, unique corners, and horizontal edge
 * midpoints of the entity's inset AABB, short-circuiting as soon as any ray is
 * unoccluded and skipping redundant duplicate rays when thin/flat boxes
 * collapse along an axis.
 */
public final class OcclusionRay {
    private static final int MAX_STEPS = 2048;
    private static final double CORNER_INSET = 0.02;
    private static final double END_EPSILON = 1.0e-6;

    /** Shared mutable block position (render-thread only, avoids per-ray allocation). */
    private static final BlockPos.MutableBlockPos SCRATCH_POS = new BlockPos.MutableBlockPos();

    private OcclusionRay() {
    }

    /**
     * Tests whether the entity's bounding box is fully occluded from the camera.
     * Short-circuits and returns {@code false} on the very first visible sample.
     *
     * @param level world level
     * @param camX  camera X
     * @param camY  camera Y
     * @param camZ  camera Z
     * @param box   entity bounding box
     * @return {@code true} only if every sampled point on the box is hidden
     */
    public static boolean isBoxOccluded(Level level, double camX, double camY, double camZ, AABB box) {
        if (level == null || box == null) {
            return false;
        }
        double minX = box.minX + CORNER_INSET;
        double minY = box.minY + CORNER_INSET;
        double minZ = box.minZ + CORNER_INSET;
        double maxX = box.maxX - CORNER_INSET;
        double maxY = box.maxY - CORNER_INSET;
        double maxZ = box.maxZ - CORNER_INSET;

        boolean flatX = minX >= maxX;
        boolean flatY = minY >= maxY;
        boolean flatZ = minZ >= maxZ;

        // Guard against degenerate/tiny boxes where inset flips bounds.
        if (flatX) {
            minX = maxX = (box.minX + box.maxX) * 0.5;
        }
        if (flatY) {
            minY = maxY = (box.minY + box.maxY) * 0.5;
        }
        if (flatZ) {
            minZ = maxZ = (box.minZ + box.maxZ) * 0.5;
        }

        double midX = (minX + maxX) * 0.5;
        double midY = (minY + maxY) * 0.5;
        double midZ = (minZ + maxZ) * 0.5;

        // 1) Center (fast exit when clearly visible).
        if (!segmentOccluded(level, camX, camY, camZ, midX, midY, midZ)) {
            return false;
        }
        if (flatX && flatY && flatZ) {
            return true;
        }

        // 2) Unique inset corners (skips redundant rays for flat/thin entities like item frames).
        if (!segmentOccluded(level, camX, camY, camZ, minX, minY, minZ)) return false;
        if (!flatZ && !segmentOccluded(level, camX, camY, camZ, minX, minY, maxZ)) return false;
        if (!flatY) {
            if (!segmentOccluded(level, camX, camY, camZ, minX, maxY, minZ)) return false;
            if (!flatZ && !segmentOccluded(level, camX, camY, camZ, minX, maxY, maxZ)) return false;
        }
        if (!flatX) {
            if (!segmentOccluded(level, camX, camY, camZ, maxX, minY, minZ)) return false;
            if (!flatZ && !segmentOccluded(level, camX, camY, camZ, maxX, minY, maxZ)) return false;
            if (!flatY) {
                if (!segmentOccluded(level, camX, camY, camZ, maxX, maxY, minZ)) return false;
                if (!flatZ && !segmentOccluded(level, camX, camY, camZ, maxX, maxY, maxZ)) return false;
            }
        }

        // 3) Four horizontal edge midpoints (catches narrow vertical slits).
        if (!flatX) {
            if (!segmentOccluded(level, camX, camY, camZ, minX, midY, midZ)) return false;
            if (!segmentOccluded(level, camX, camY, camZ, maxX, midY, midZ)) return false;
        }
        if (!flatZ) {
            if (!segmentOccluded(level, camX, camY, camZ, midX, midY, minZ)) return false;
            if (!segmentOccluded(level, camX, camY, camZ, midX, midY, maxZ)) return false;
        }

        return true;
    }

    /**
     * @return true if an occluding block sits on the open segment from the
     *         camera point to the target point (both endpoints excluded)
     */
    public static boolean segmentOccluded(Level level, double ox, double oy, double oz,
                                          double tx, double ty, double tz) {
        if (level == null) {
            return false;
        }
        double dx = tx - ox;
        double dy = ty - oy;
        double dz = tz - oz;
        if (dx == 0.0 && dy == 0.0 && dz == 0.0) {
            return false;
        }

        int x = (int) Math.floor(ox);
        int y = (int) Math.floor(oy);
        int z = (int) Math.floor(oz);

        int stepX = dx > 0 ? 1 : -1;
        int stepY = dy > 0 ? 1 : -1;
        int stepZ = dz > 0 ? 1 : -1;

        double tDeltaX = dx == 0.0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dx);
        double tDeltaY = dy == 0.0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dy);
        double tDeltaZ = dz == 0.0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dz);

        double tMaxX = tDeltaX == Double.POSITIVE_INFINITY ? Double.POSITIVE_INFINITY
                : (stepX > 0 ? (x + 1.0 - ox) : (ox - x)) * tDeltaX;
        double tMaxY = tDeltaY == Double.POSITIVE_INFINITY ? Double.POSITIVE_INFINITY
                : (stepY > 0 ? (y + 1.0 - oy) : (oy - y)) * tDeltaY;
        double tMaxZ = tDeltaZ == Double.POSITIVE_INFINITY ? Double.POSITIVE_INFINITY
                : (stepZ > 0 ? (z + 1.0 - oz) : (oz - z)) * tDeltaZ;

        SCRATCH_POS.set(x, y, z);
        // Camera inside a solid block (spectator/third-person clipping):
        // nothing is reliably occluded from here, so never cull.
        if (isOccluder(level, SCRATCH_POS)) {
            return false;
        }

        for (int i = 0; i < MAX_STEPS; i++) {
            double t;
            if (tMaxX <= tMaxY && tMaxX <= tMaxZ) {
                x += stepX;
                t = tMaxX;
                tMaxX += tDeltaX;
            } else if (tMaxY <= tMaxZ) {
                y += stepY;
                t = tMaxY;
                tMaxY += tDeltaY;
            } else {
                z += stepZ;
                t = tMaxZ;
                tMaxZ += tDeltaZ;
            }
            if (t >= 1.0 - END_EPSILON) {
                return false;
            }
            SCRATCH_POS.set(x, y, z);
            if (isOccluder(level, SCRATCH_POS)) {
                return true;
            }
        }
        return false;
    }

    /** Max sample points {@link #writeSamplePoints} can emit (center + 8 corners + 4 edge midpoints). */
    public static final int MAX_SAMPLE_POINTS = 13;

    /**
     * Writes the same sample points {@link #isBoxOccluded} tests (inset box
     * center, unique corners, horizontal edge midpoints) as flat xyz triples
     * starting at {@code out[0]}; {@code out} must hold at least
     * {@code MAX_SAMPLE_POINTS * 3} doubles. Returns the point count.
     * Pure math on primitive box bounds — safe to call on the render thread
     * while snapshotting for {@code AsyncOcclusion}.
     */
    public static int writeSamplePoints(AABB box, double[] out) {
        double minX = box.minX + CORNER_INSET;
        double minY = box.minY + CORNER_INSET;
        double minZ = box.minZ + CORNER_INSET;
        double maxX = box.maxX - CORNER_INSET;
        double maxY = box.maxY - CORNER_INSET;
        double maxZ = box.maxZ - CORNER_INSET;
        boolean flatX = minX >= maxX;
        boolean flatY = minY >= maxY;
        boolean flatZ = minZ >= maxZ;
        if (flatX) minX = maxX = (box.minX + box.maxX) * 0.5;
        if (flatY) minY = maxY = (box.minY + box.maxY) * 0.5;
        if (flatZ) minZ = maxZ = (box.minZ + box.maxZ) * 0.5;
        double midX = (minX + maxX) * 0.5;
        double midY = (minY + maxY) * 0.5;
        double midZ = (minZ + maxZ) * 0.5;
        int n = 0;
        out[n++] = midX; out[n++] = midY; out[n++] = midZ;
        if (!(flatX && flatY && flatZ)) {
            out[n++] = minX; out[n++] = minY; out[n++] = minZ;
            if (!flatZ) { out[n++] = minX; out[n++] = minY; out[n++] = maxZ; }
            if (!flatY) {
                out[n++] = minX; out[n++] = maxY; out[n++] = minZ;
                if (!flatZ) { out[n++] = minX; out[n++] = maxY; out[n++] = maxZ; }
            }
            if (!flatX) {
                out[n++] = maxX; out[n++] = minY; out[n++] = minZ;
                if (!flatZ) { out[n++] = maxX; out[n++] = minY; out[n++] = maxZ; }
                if (!flatY) {
                    out[n++] = maxX; out[n++] = maxY; out[n++] = minZ;
                    if (!flatZ) { out[n++] = maxX; out[n++] = maxY; out[n++] = maxZ; }
                }
            }
            if (!flatX) {
                out[n++] = minX; out[n++] = midY; out[n++] = midZ;
                out[n++] = maxX; out[n++] = midY; out[n++] = midZ;
            }
            if (!flatZ) {
                out[n++] = midX; out[n++] = midY; out[n++] = minZ;
                out[n++] = midX; out[n++] = midY; out[n++] = maxZ;
            }
        }
        return n / 3;
    }

    /**
     * Render-thread snapshot for async occlusion: walks every sample segment
     * once, collecting each occluder voxel (packed, sorted, de-duplicated)
     * into a fresh array the worker can read without touching the level.
     * Uses the shared scratch pos — render thread only, never call off-thread.
     */
    public static long[] snapshotOccluders(Level level, double camX, double camY, double camZ,
                                           double[] points, int pointCount) {
        it.unimi.dsi.fastutil.longs.LongArrayList hits = new it.unimi.dsi.fastutil.longs.LongArrayList();
        for (int p = 0; p < pointCount; p++) {
            collectSegment(level, camX, camY, camZ,
                    points[p * 3], points[p * 3 + 1], points[p * 3 + 2], hits);
        }
        long[] sorted = hits.toLongArray();
        java.util.Arrays.sort(sorted);
        int unique = 0;
        for (int i = 0; i < sorted.length; i++) {
            if (unique == 0 || sorted[i] != sorted[unique - 1]) {
                sorted[unique++] = sorted[i];
            }
        }
        return unique == sorted.length ? sorted : java.util.Arrays.copyOf(sorted, unique);
    }

    private static void collectSegment(Level level, double ox, double oy, double oz,
                                       double tx, double ty, double tz,
                                       it.unimi.dsi.fastutil.longs.LongArrayList hits) {
        double dx = tx - ox;
        double dy = ty - oy;
        double dz = tz - oz;
        if (dx == 0.0 && dy == 0.0 && dz == 0.0) {
            return;
        }
        int x = (int) Math.floor(ox);
        int y = (int) Math.floor(oy);
        int z = (int) Math.floor(oz);
        int stepX = dx > 0 ? 1 : -1;
        int stepY = dy > 0 ? 1 : -1;
        int stepZ = dz > 0 ? 1 : -1;
        double tDeltaX = dx == 0.0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dx);
        double tDeltaY = dy == 0.0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dy);
        double tDeltaZ = dz == 0.0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dz);
        double tMaxX = tDeltaX == Double.POSITIVE_INFINITY ? Double.POSITIVE_INFINITY
                : (stepX > 0 ? (x + 1.0 - ox) : (ox - x)) * tDeltaX;
        double tMaxY = tDeltaY == Double.POSITIVE_INFINITY ? Double.POSITIVE_INFINITY
                : (stepY > 0 ? (y + 1.0 - oy) : (oy - y)) * tDeltaY;
        double tMaxZ = tDeltaZ == Double.POSITIVE_INFINITY ? Double.POSITIVE_INFINITY
                : (stepZ > 0 ? (z + 1.0 - oz) : (oz - z)) * tDeltaZ;
        SCRATCH_POS.set(x, y, z);
        if (isOccluder(level, SCRATCH_POS)) {
            hits.add(CullMath.packVoxel(x, y, z));
        }
        for (int i = 0; i < MAX_STEPS; i++) {
            double t;
            if (tMaxX <= tMaxY && tMaxX <= tMaxZ) {
                x += stepX;
                t = tMaxX;
                tMaxX += tDeltaX;
            } else if (tMaxY <= tMaxZ) {
                y += stepY;
                t = tMaxY;
                tMaxY += tDeltaY;
            } else {
                z += stepZ;
                t = tMaxZ;
                tMaxZ += tDeltaZ;
            }
            if (t >= 1.0 - END_EPSILON) {
                return;
            }
            SCRATCH_POS.set(x, y, z);
            if (isOccluder(level, SCRATCH_POS)) {
                hits.add(CullMath.packVoxel(x, y, z));
            }
        }
    }

    /**
     * Direct, zero-reflection occlusion test remapped cleanly by Loom in both
     * dev and production Intermediary runtimes across all supported MC eras.
     */
    private static boolean isOccluder(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.canOcclude() && state.isCollisionShapeFullBlock(level, pos);
    }
}
