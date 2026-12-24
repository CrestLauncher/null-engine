package com.crestlauncher.nullengine.cull;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests for {@link CullMath}. These run on a plain JVM: no Minecraft
 * classes, no GL context.
 */
class CullMathTest {

    private static final double EPS = 1.0E-9D;

    // --- exceedsDistanceSq -------------------------------------------------

    @Test
    @DisplayName("distance exactly at the limit is not exceeded")
    void distanceAtLimitIsNotExceeded() {
        // 3-4-5 triangle: squared length is exactly 25.
        assertFalse(CullMath.exceedsDistanceSq(3.0D, 4.0D, 0.0D, 5.0D));
        assertFalse(CullMath.exceedsDistanceSq(0.0D, 0.0D, 0.0D, 5.0D));
    }

    @Test
    @DisplayName("distance beyond the limit is exceeded")
    void distanceBeyondLimitIsExceeded() {
        assertTrue(CullMath.exceedsDistanceSq(3.0D, 4.0D, 0.0D, 4.999D));
        assertTrue(CullMath.exceedsDistanceSq(0.0D, 0.0D, 5.001D, 5.0D));
        assertTrue(CullMath.exceedsDistanceSq(-10.0D, 0.0D, 0.0D, 5.0D));
    }

    @Test
    @DisplayName("non-positive max distance disables the check")
    void disabledMaxDistanceNeverExceeds() {
        assertFalse(CullMath.exceedsDistanceSq(1000.0D, 1000.0D, 1000.0D, 0.0D));
        assertFalse(CullMath.exceedsDistanceSq(1000.0D, 1000.0D, 1000.0D, -1.0D));
    }

    // --- projectedHeightPx -------------------------------------------------

    @Test
    @DisplayName("projected height matches the 90 degree FOV reference case")
    void projectedHeightKnownValue() {
        // fov = 90deg => tan(45deg) = 1; 2 blocks tall at 10 blocks:
        // 2 * 1000 / (2 * 10 * 1) = 100 px.
        double px = CullMath.projectedHeightPx(2.0D, 10.0D, 1000.0D, Math.PI / 2.0D);
        assertEquals(100.0D, px, EPS);
    }

    @Test
    @DisplayName("projected height halves when distance doubles")
    void projectedHeightFallsOffWithDistance() {
        double near = CullMath.projectedHeightPx(1.8D, 8.0D, 1080.0D, Math.toRadians(70.0D));
        double far = CullMath.projectedHeightPx(1.8D, 16.0D, 1080.0D, Math.toRadians(70.0D));
        assertEquals(near / 2.0D, far, EPS);
    }

    @Test
    @DisplayName("degenerate input reports infinite size so callers fail open")
    void projectedHeightGuardsBadInput() {
        double fov = Math.PI / 2.0D;
        assertEquals(Double.POSITIVE_INFINITY,
                CullMath.projectedHeightPx(2.0D, 0.0D, 1000.0D, fov));
        assertEquals(Double.POSITIVE_INFINITY,
                CullMath.projectedHeightPx(2.0D, -3.0D, 1000.0D, fov));
        assertEquals(Double.POSITIVE_INFINITY,
                CullMath.projectedHeightPx(2.0D, 10.0D, 1000.0D, 0.0D));
        assertEquals(Double.POSITIVE_INFINITY,
                CullMath.projectedHeightPx(2.0D, 10.0D, 1000.0D, Math.PI));
        assertEquals(Double.POSITIVE_INFINITY,
                CullMath.projectedHeightPx(2.0D, 10.0D, 1000.0D, -1.0D));
    }

    // --- isSubpixel --------------------------------------------------------

    @Test
    @DisplayName("subpixel is true only strictly below the threshold")
    void subpixelTrueBelowThreshold() {
        // Reference case projects to 100 px.
        assertTrue(CullMath.isSubpixel(2.0D, 10.0D, 1000.0D, Math.PI / 2.0D, 100.5D));
        assertTrue(CullMath.isSubpixel(0.1D, 200.0D, 1000.0D, Math.PI / 2.0D, 1.0D));
    }

    @Test
    @DisplayName("subpixel is false at or above the threshold")
    void subpixelFalseAtOrAboveThreshold() {
        assertFalse(CullMath.isSubpixel(2.0D, 10.0D, 1000.0D, Math.PI / 2.0D, 100.0D));
        assertFalse(CullMath.isSubpixel(2.0D, 10.0D, 1000.0D, Math.PI / 2.0D, 99.0D));
        assertFalse(CullMath.isSubpixel(2.0D, 10.0D, 1000.0D, Math.PI / 2.0D, 0.0D));
    }

    @Test
    @DisplayName("subpixel never culls something behind the camera")
    void subpixelFalseForNonPositiveDistance() {
        assertFalse(CullMath.isSubpixel(2.0D, 0.0D, 1000.0D, Math.PI / 2.0D, 1.0D));
        assertFalse(CullMath.isSubpixel(2.0D, -5.0D, 1000.0D, Math.PI / 2.0D, 1.0D));
    }

    // --- isSubpixelSq ------------------------------------------------------

    @Test
    @DisplayName("isSubpixelSq matches isSubpixel without sqrt or tan")
    void subpixelSqMatchesReference() {
        double fov = Math.toRadians(70.0D);
        double viewport = 1080.0D;
        double threshold = 0.5D;
        double k = viewport / (2.0D * Math.tan(fov * 0.5D));
        double scaleSq = (k / threshold) * (k / threshold);

        double[] sizes = {0.2D, 0.5D, 1.0D, 1.8D};
        double[] dists = {16.0D, 64.0D, 256.0D, 800.0D, 2000.0D};
        for (double size : sizes) {
            for (double dist : dists) {
                assertEquals(
                        CullMath.isSubpixel(size, dist, viewport, fov, threshold),
                        CullMath.isSubpixelSq(size, dist * dist, scaleSq));
            }
        }
    }

    @Test
    @DisplayName("isSubpixelSq fails open on degenerate inputs")
    void subpixelSqGuardsBadInput() {
        assertFalse(CullMath.isSubpixelSq(1.0D, 0.0D, 100.0D));
        assertFalse(CullMath.isSubpixelSq(1.0D, -10.0D, 100.0D));
        assertFalse(CullMath.isSubpixelSq(1.0D, 100.0D, 0.0D));
        assertFalse(CullMath.isSubpixelSq(1.0D, 100.0D, Double.NaN));
        assertFalse(CullMath.isSubpixelSq(-1.0D, 100.0D, 100.0D));
    }

    // --- segmentIntersectsBox ---------------------------------------------

    @Test
    @DisplayName("segment crossing the box is a hit")
    void segmentHitThroughBox() {
        // Unit box at origin, ray along +X from the left.
        assertTrue(CullMath.segmentIntersectsBox(
                -1.0D, 0.5D, 0.5D, 2.0D, 0.0D, 0.0D,
                0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D));
    }

    @Test
    @DisplayName("segment ending before the box is a miss")
    void segmentMissBecauseTooShort() {
        // Direction is a displacement, not an infinite ray: this stops at x = -3.
        assertFalse(CullMath.segmentIntersectsBox(
                -5.0D, 0.5D, 0.5D, 2.0D, 0.0D, 0.0D,
                0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D));
    }

    @Test
    @DisplayName("segment passing above the box is a miss")
    void segmentMissBecauseOffset() {
        assertFalse(CullMath.segmentIntersectsBox(
                -1.0D, 2.0D, 0.5D, 3.0D, 0.0D, 0.0D,
                0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D));
    }

    @Test
    @DisplayName("axis-parallel segment outside a slab is a miss, not NaN")
    void parallelMissOutsideSlab() {
        // dz = 0 and z = 2 is outside [0, 1]: the zero-divide path must reject.
        assertFalse(CullMath.segmentIntersectsBox(
                -1.0D, 0.5D, 2.0D, 3.0D, 0.0D, 0.0D,
                0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D));
        // Same but parallel to Z with dy = 0 and y outside the slab.
        assertFalse(CullMath.segmentIntersectsBox(
                0.5D, -2.0D, -1.0D, 0.0D, 0.0D, 3.0D,
                0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D));
    }

    @Test
    @DisplayName("axis-parallel segment inside the slab hits")
    void parallelHitInsideSlab() {
        assertTrue(CullMath.segmentIntersectsBox(
                -1.0D, 0.5D, 0.5D, 3.0D, 0.0D, 0.0D,
                0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D));
    }

    @Test
    @DisplayName("origin inside the box always hits")
    void originInsideBox() {
        assertTrue(CullMath.segmentIntersectsBox(
                0.5D, 0.5D, 0.5D, 0.001D, 0.0D, 0.0D,
                0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D));
        // Pointing away from the box still counts, because the origin is inside.
        assertTrue(CullMath.segmentIntersectsBox(
                0.5D, 0.5D, 0.5D, -100.0D, -100.0D, -100.0D,
                0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D));
        // Zero-length segment inside the box.
        assertTrue(CullMath.segmentIntersectsBox(
                0.25D, 0.75D, 0.5D, 0.0D, 0.0D, 0.0D,
                0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D));
    }

    // --- segmentOccludedByVoxels (async worker path) ------------------------

    private static long[] sorted(long... packed) {
        java.util.Arrays.sort(packed);
        return packed;
    }

    @Test
    @DisplayName("snapshot: occluder voxel between camera and target hides the segment")
    void snapshotOccluded() {
        long[] wall = sorted(CullMath.packVoxel(2, 0, 0));
        assertTrue(CullMath.segmentOccludedByVoxels(wall, 0.5, 0.5, 0.5, 3.5, 0.5, 0.5));
        // Empty snapshot and wall off the ray: visible.
        assertFalse(CullMath.segmentOccludedByVoxels(new long[0], 0.5, 0.5, 0.5, 3.5, 0.5, 0.5));
        assertFalse(CullMath.segmentOccludedByVoxels(
                sorted(CullMath.packVoxel(2, 3, 0)), 0.5, 0.5, 0.5, 3.5, 0.5, 0.5));
    }

    @Test
    @DisplayName("snapshot: wall beyond the target does not hide it; camera inside solid never culls")
    void snapshotEndpointAndCameraCell() {
        // Target voxel itself (3,0,0) is entered before t=1 but the point sits
        // inside it; a wall strictly beyond the segment end must not count.
        assertFalse(CullMath.segmentOccludedByVoxels(
                sorted(CullMath.packVoxel(6, 0, 0)), 0.5, 0.5, 0.5, 3.5, 0.5, 0.5));
        // Camera voxel occluded (e.g. third-person clip into a wall): fail open.
        long[] both = sorted(CullMath.packVoxel(0, 0, 0), CullMath.packVoxel(2, 0, 0));
        assertFalse(CullMath.segmentOccludedByVoxels(both, 0.5, 0.5, 0.5, 3.5, 0.5, 0.5));
    }

    @Test
    @DisplayName("packVoxel distinguishes neighbouring voxels including negatives")
    void packVoxelDistinct() {
        assertEquals(CullMath.packVoxel(-1, 64, -2), CullMath.packVoxel(-1, 64, -2));
        assertTrue(CullMath.packVoxel(0, 0, 0) != CullMath.packVoxel(0, 0, 1));
        assertTrue(CullMath.packVoxel(-5, 10, 7) != CullMath.packVoxel(5, 10, 7));
        assertTrue(CullMath.packVoxel(1, -64, 1) != CullMath.packVoxel(1, 64, 1));
    }

    @Test
    @DisplayName("touching a face counts as a hit")
    void touchingSurfaceHits() {
        assertTrue(CullMath.segmentIntersectsBox(
                0.0D, 0.5D, 0.5D, 0.0D, 0.0D, 0.0D,
                0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D));
        assertTrue(CullMath.segmentIntersectsBox(
                -1.0D, 0.0D, 0.5D, 2.0D, 0.0D, 0.0D,
                0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D));
    }
}
