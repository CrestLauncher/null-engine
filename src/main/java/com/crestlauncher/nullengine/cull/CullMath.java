package com.crestlauncher.nullengine.cull;

/**
 * Pure geometry helpers for render culling.
 *
 * <p>This class deliberately has no Minecraft or rendering-API dependency so the
 * maths can be unit tested on a plain JVM. Every method is static, allocation
 * free, and safe against the degenerate inputs that show up in practice (zero
 * distances, broken FOV values, axis-aligned rays).</p>
 *
 * <p>Units are caller-defined but must be consistent: distances in blocks and
 * viewport sizes in pixels are the usual mix.</p>
 */
public final class CullMath {

    private CullMath() {
    }

    /**
     * Tests whether a squared offset exceeds a maximum squared distance.
     *
     * <p>Comparing squared lengths avoids a {@link Math#sqrt(double)} per entity.
     * A non-positive {@code maxDistance} means "no limit", which keeps the
     * config semantics simple: {@code 0} disables culling instead of culling
     * everything.</p>
     *
     * @param dx          offset on X
     * @param dy          offset on Y
     * @param dz          offset on Z
     * @param maxDistance maximum allowed distance; {@code <= 0} disables the test
     * @return {@code true} only if the squared length is strictly greater than
     *         {@code maxDistance * maxDistance}
     */
    public static boolean exceedsDistanceSq(double dx, double dy, double dz, double maxDistance) {
        if (maxDistance <= 0.0D) {
            return false;
        }
        double limit = maxDistance * maxDistance;
        double distSq = dx * dx + dy * dy + dz * dz;
        // Written as a negation so NaN input never reports "exceeded".
        return distSq > limit;
    }

    /**
     * Squared-distance variant of {@link #isSubpixel} with a precomputed
     * {@code scaleSq = (viewportPx / (2 * tan(fov / 2) * thresholdPx))^2}.
     * Zero {@code sqrt}, zero {@code tan}, zero division on the hot path.
     *
     * @param worldSize object extent in world units
     * @param distSq    squared distance from camera
     * @param scaleSq   precomputed squared projection ratio ({@code > 0})
     * @return {@code true} if projected size is strictly below threshold
     */
    public static boolean isSubpixelSq(double worldSize, double distSq, double scaleSq) {
        if (!(distSq > 0.0D) || !(scaleSq > 0.0D) || !(worldSize >= 0.0D)) {
            return false;
        }
        return worldSize * worldSize * scaleSq < distSq;
    }

    /**
     * Projects a world-space height to an approximate on-screen height in pixels.
     *
     * <p>Uses the small-angle pinhole relation
     * {@code h_px = h_world * viewport_px / (2 * d * tan(fov / 2))}. This is the
     * standard perspective projection of a segment perpendicular to the view
     * axis at distance {@code d}; it is exact for the screen centre and a good
     * enough approximation for culling decisions elsewhere.</p>
     *
     * <p>Invalid input returns {@link Double#POSITIVE_INFINITY} so callers that
     * cull below a pixel threshold fail open and keep rendering.</p>
     *
     * @param worldHeight         object height in world units (blocks)
     * @param distance            distance from the camera in the same units
     * @param viewportHeightPx    viewport height in pixels
     * @param verticalFovRadians  vertical field of view in radians
     * @return apparent height in pixels, or {@link Double#POSITIVE_INFINITY} for
     *         unusable input
     */
    public static double projectedHeightPx(double worldHeight, double distance,
                                           double viewportHeightPx, double verticalFovRadians) {
        if (!(distance > 0.0D)) {
            return Double.POSITIVE_INFINITY;
        }
        if (!(verticalFovRadians > 0.0D) || verticalFovRadians >= Math.PI) {
            return Double.POSITIVE_INFINITY;
        }
        double halfTan = Math.tan(verticalFovRadians * 0.5D);
        if (!(halfTan > 0.0D)) {
            return Double.POSITIVE_INFINITY;
        }
        double result = worldHeight * viewportHeightPx / (2.0D * distance * halfTan);
        return Double.isNaN(result) ? Double.POSITIVE_INFINITY : result;
    }

    /**
     * Decides whether an object is small enough on screen to be skipped.
     *
     * <p>Only meaningful for objects that are actually in front of the camera:
     * a non-positive distance returns {@code false} rather than claiming the
     * object is subpixel.</p>
     *
     * @param worldHeight        object height in world units
     * @param distance           distance from the camera in the same units
     * @param viewportHeightPx   viewport height in pixels
     * @param verticalFovRadians vertical field of view in radians
     * @param thresholdPx        minimum height in pixels worth drawing
     * @return {@code true} if the projected height is strictly below
     *         {@code thresholdPx} and the object is in front of the camera
     */
    public static boolean isSubpixel(double worldHeight, double distance,
                                     double viewportHeightPx, double verticalFovRadians,
                                     double thresholdPx) {
        if (!(distance > 0.0D)) {
            return false;
        }
        double px = projectedHeightPx(worldHeight, distance, viewportHeightPx, verticalFovRadians);
        return px < thresholdPx;
    }

    /**
     * Tests a finite segment against an axis-aligned box using the slab method.
     *
     * <p>The direction vector is not required to be normalized: it is treated as
     * a displacement and the hit is clipped to {@code t} in {@code [0, 1]}, so
     * the segment may start, end, or lie entirely inside the box. Zero-length
     * axes are handled explicitly instead of dividing by zero, which avoids the
     * NaN comparisons that make naive slab code report false hits.</p>
     *
     * <p>Touching the surface counts as a hit, matching the "visible if it
     * grazes the frustum" convention used by culling.</p>
     *
     * @param ox   segment origin X
     * @param oy   segment origin Y
     * @param oz   segment origin Z
     * @param dx   segment displacement X (direction, any magnitude)
     * @param dy   segment displacement Y
     * @param dz   segment displacement Z
     * @param minX box minimum X
     * @param minY box minimum Y
     * @param minZ box minimum Z
     * @param maxX box maximum X
     * @param maxY box maximum Y
     * @param maxZ box maximum Z
     * @return {@code true} if any point of the segment lies inside or on the box
     */
    public static boolean segmentIntersectsBox(double ox, double oy, double oz,
                                               double dx, double dy, double dz,
                                               double minX, double minY, double minZ,
                                               double maxX, double maxY, double maxZ) {
        double tMin = 0.0D;
        double tMax = 1.0D;

        // Slab X.
        if (dx == 0.0D) {
            if (ox < minX || ox > maxX) {
                return false;
            }
        } else {
            double inv = 1.0D / dx;
            double t1 = (minX - ox) * inv;
            double t2 = (maxX - ox) * inv;
            if (t1 > t2) {
                double swap = t1;
                t1 = t2;
                t2 = swap;
            }
            if (t1 > tMin) {
                tMin = t1;
            }
            if (t2 < tMax) {
                tMax = t2;
            }
            if (tMin > tMax) {
                return false;
            }
        }

        // Slab Y.
        if (dy == 0.0D) {
            if (oy < minY || oy > maxY) {
                return false;
            }
        } else {
            double inv = 1.0D / dy;
            double t1 = (minY - oy) * inv;
            double t2 = (maxY - oy) * inv;
            if (t1 > t2) {
                double swap = t1;
                t1 = t2;
                t2 = swap;
            }
            if (t1 > tMin) {
                tMin = t1;
            }
            if (t2 < tMax) {
                tMax = t2;
            }
            if (tMin > tMax) {
                return false;
            }
        }

        // Slab Z.
        if (dz == 0.0D) {
            if (oz < minZ || oz > maxZ) {
                return false;
            }
        } else {
            double inv = 1.0D / dz;
            double t1 = (minZ - oz) * inv;
            double t2 = (maxZ - oz) * inv;
            if (t1 > t2) {
                double swap = t1;
                t1 = t2;
                t2 = swap;
            }
            if (t1 > tMin) {
                tMin = t1;
            }
            if (t2 < tMax) {
                tMax = t2;
            }
            if (tMin > tMax) {
                return false;
            }
        }

        return true;
    }
}
