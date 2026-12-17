package com.crestlauncher.nullengine.cull;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Allocation-free voxel traversal (Amanatides &amp; Woo DDA) used by the
 * opt-in occlusion cull. A block occludes only when it fully occludes light
 * in the game's own terms — {@code canOcclude()} plus a full opaque cube —
 * so glass, slabs, fences and fancy-mode leaves never hide anything.
 */
public final class OcclusionRay {
    private static final int MAX_STEPS = 2048;

    private OcclusionRay() {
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

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        pos.set(x, y, z);
        // Camera inside a solid block (spectator/third-person clipping):
        // nothing is reliably occluded from here, so never cull.
        if (isOccluder(level, pos)) {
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
            pos.set(x, y, z);
            if (isOccluder(level, pos)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isOccluder(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.canOcclude() && state.isOpaqueFullCube(level, pos);
    }
}
