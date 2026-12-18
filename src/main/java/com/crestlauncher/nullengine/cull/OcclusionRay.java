package com.crestlauncher.nullengine.cull;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Allocation-free voxel traversal (Amanatides &amp; Woo DDA) used by the
 * opt-in occlusion cull. A block occludes only when it fully occludes light
 * in the game's own terms — {@code canOcclude()} plus {@code isSolidRender}
 * (Mojang 1.20.1 mapping) — so glass, slabs, fences and fancy-mode leaves
 * never hide anything.
 *
 * <p>Box occlusion tests the center, 8 inset corners, and 4 horizontal edge
 * midpoints of the entity's AABB, short-circuiting as soon as any ray is
 * unoccluded so partially visible entities are not falsely hidden.
 */
public final class OcclusionRay {
    private static final int MAX_STEPS = 2048;
    private static final double CORNER_INSET = 0.02;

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

        // Guard against degenerate/tiny boxes where inset flips bounds.
        if (minX > maxX) {
            minX = maxX = (box.minX + box.maxX) * 0.5;
        }
        if (minY > maxY) {
            minY = maxY = (box.minY + box.maxY) * 0.5;
        }
        if (minZ > maxZ) {
            minZ = maxZ = (box.minZ + box.maxZ) * 0.5;
        }

        double midX = (minX + maxX) * 0.5;
        double midY = (minY + maxY) * 0.5;
        double midZ = (minZ + maxZ) * 0.5;

        // 1) Center (fast exit when clearly visible).
        if (!segmentOccluded(level, camX, camY, camZ, midX, midY, midZ)) {
            return false;
        }

        // 2) Eight corners of the inset bounding box.
        if (!segmentOccluded(level, camX, camY, camZ, minX, minY, minZ)) return false;
        if (!segmentOccluded(level, camX, camY, camZ, minX, minY, maxZ)) return false;
        if (!segmentOccluded(level, camX, camY, camZ, minX, maxY, minZ)) return false;
        if (!segmentOccluded(level, camX, camY, camZ, minX, maxY, maxZ)) return false;
        if (!segmentOccluded(level, camX, camY, camZ, maxX, minY, minZ)) return false;
        if (!segmentOccluded(level, camX, camY, camZ, maxX, minY, maxZ)) return false;
        if (!segmentOccluded(level, camX, camY, camZ, maxX, maxY, minZ)) return false;
        if (!segmentOccluded(level, camX, camY, camZ, maxX, maxY, maxZ)) return false;

        // 3) Four horizontal edge midpoints (catches narrow vertical slits).
        if (!segmentOccluded(level, camX, camY, camZ, minX, midY, midZ)) return false;
        if (!segmentOccluded(level, camX, camY, camZ, maxX, midY, midZ)) return false;
        if (!segmentOccluded(level, camX, camY, camZ, midX, midY, minZ)) return false;
        if (!segmentOccluded(level, camX, camY, camZ, midX, midY, maxZ)) return false;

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
            if (t >= 1.0) {
                return false;
            }
            SCRATCH_POS.set(x, y, z);
            if (isOccluder(level, SCRATCH_POS)) {
                return true;
            }
        }
        return false;
    }

    // shortcut: isSolidRender(BlockAndTintGetter, BlockPos) pre-1.21.2 vs
    // no-arg 1.21.2+ via cached reflection (method scan avoids era-specific
    // parameter types); upgrade to per-era sources if occlusion profiling shows cost.
    private static final java.lang.reflect.Method IS_SOLID_RENDER_2 = lookupSolidRender(2);
    private static final java.lang.reflect.Method IS_SOLID_RENDER_0 = lookupSolidRender(0);

    private static java.lang.reflect.Method lookupSolidRender(int params) {
        for (java.lang.reflect.Method m : BlockState.class.getMethods()) {
            if (m.getName().equals("isSolidRender") && m.getParameterCount() == params) {
                return m;
            }
        }
        return null;
    }

    private static boolean isOccluder(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.canOcclude()) {
            return false;
        }
        try {
            if (IS_SOLID_RENDER_2 != null) {
                return (Boolean) IS_SOLID_RENDER_2.invoke(state, level, pos);
            }
            if (IS_SOLID_RENDER_0 != null) {
                return (Boolean) IS_SOLID_RENDER_0.invoke(state);
            }
            return false;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }
}
