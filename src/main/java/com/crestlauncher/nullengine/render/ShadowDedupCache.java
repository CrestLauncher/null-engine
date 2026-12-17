package com.crestlauncher.nullengine.render;

/**
 * Zero-allocation, O(1)-reset per-frame shadow deduplication table.
 *
 * <p>When thousands of entities (e.g., stacked armor stands) occupy the exact
 * same spot, vanilla still runs {@code EntityRenderDispatcher.renderShadow}
 * for every single one, wasting CPU and allocation bandwidth to draw identical
 * overlapping blob shadows on the exact same blocks.
 *
 * <p>This open-addressed primitive table packs quantized {@code (x, y, z, radius)}
 * into one {@code long} key. Calling {@link #nextFrame()} increments a
 * generation stamp in O(1) time (zero clearing, zero allocations).
 */
public final class ShadowDedupCache {
    // Power-of-two capacity: 16,384 slots handles up to ~10k unique shadow spots per frame.
    private static final int CAPACITY = 16_384;
    private static final int MASK = CAPACITY - 1;
    private static final int MAX_PROBES = 16;

    private static final long[] KEYS = new long[CAPACITY];
    private static final int[] STAMPS = new int[CAPACITY];
    private static int generation = 1;

    private ShadowDedupCache() {
    }

    /** Advances to a new frame in O(1) time without clearing the arrays. */
    public static void nextFrame() {
        generation++;
        if (generation == 0) {
            // Rare 32-bit wrap (~2 billion frames): reset stamps safely.
            java.util.Arrays.fill(STAMPS, 0);
            generation = 1;
        }
    }

    /**
     * Checks whether a shadow at the given position and radius has already been
     * drawn this frame.
     *
     * @return {@code true} if this is a duplicate and should be skipped,
     *         {@code false} if it is the first shadow here (now recorded)
     */
    public static boolean isDuplicate(double x, double y, double z, float radius) {
        // Quantize position to 1/16th block (12-bit signed-wrapped coords) and radius to 1/4 block.
        long qx = ((long) Math.round(x * 16.0)) & 0xFFFFFL; // 20 bits
        long qy = ((long) Math.round(y * 16.0)) & 0x3FFFL;  // 14 bits
        long qz = ((long) Math.round(z * 16.0)) & 0xFFFFFL; // 20 bits
        long qr = ((long) Math.round(radius * 4.0f)) & 0x3FFL; // 10 bits
        long key = (qx << 44) | (qz << 24) | (qy << 10) | qr;

        // Mix bits for uniform open-addressing probe start.
        long h = key ^ (key >>> 32);
        h = (h ^ (h >>> 16)) * 0x45d9f3bL;
        int idx = ((int) (h ^ (h >>> 16))) & MASK;

        int gen = generation;
        for (int p = 0; p < MAX_PROBES; p++) {
            int slot = (idx + p) & MASK;
            if (STAMPS[slot] != gen) {
                STAMPS[slot] = gen;
                KEYS[slot] = key;
                return false;
            }
            if (KEYS[slot] == key) {
                return true;
            }
        }
        // Probe window full: fail open and draw the shadow rather than drop it.
        return false;
    }
}
