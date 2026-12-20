package com.crestlauncher.nullengine.render;

import java.util.Arrays;

/**
 * Zero-allocation, O(1)-reset per-frame shadow deduplication table.
 *
 * <p>Uses two primitive {@code long[]} key arrays to store full quantized
 * {@code (x, y, z, radius)} coordinates with no ±512 Y or ±32,768 X/Z wrapping.
 * Calling {@link #nextFrame()} increments a generation stamp in O(1) time
 * (zero clearing, zero allocations).
 */
public final class ShadowDedupCache {
    private static final int CAPACITY = 16_384;
    private static final int MASK = CAPACITY - 1;
    private static final int MAX_PROBES = 16;

    private static final long[] KEYS_XZ = new long[CAPACITY];
    private static final long[] KEYS_YR = new long[CAPACITY];
    private static final int[] STAMPS = new int[CAPACITY];
    private static int generation = 1;

    private ShadowDedupCache() {
    }

    /** Advances to a new frame in O(1) time without clearing the arrays. */
    public static void nextFrame() {
        generation++;
        if (generation == 0) {
            Arrays.fill(STAMPS, 0);
            generation = 1;
        }
    }

    /** Fully resets the table (call on world disconnect / reload). */
    public static void clear() {
        Arrays.fill(STAMPS, 0);
        generation = 1;
    }

    /**
     * Checks whether a shadow at the given position and radius has already been
     * drawn this frame.
     *
     * @return {@code true} if this is a duplicate and should be skipped,
     *         {@code false} if it is the first shadow here (now recorded)
     */
    public static boolean isDuplicate(double x, double y, double z, float radius) {
        int qx = (int) Math.round(x * 16.0);
        int qy = (int) Math.round(y * 16.0);
        int qz = (int) Math.round(z * 16.0);
        int qr = Math.round(radius * 4.0f);

        long keyXZ = (qx & 0xFFFFFFFFL) | ((qz & 0xFFFFFFFFL) << 32);
        long keyYR = (qy & 0xFFFFFFFFL) | ((qr & 0xFFFFFFFFL) << 32);

        long h = keyXZ ^ (keyYR * 0x9e3779b97f4a7c15L);
        h ^= (h >>> 32);
        h = (h ^ (h >>> 16)) * 0x45d9f3bL;
        int idx = ((int) (h ^ (h >>> 16))) & MASK;

        int gen = generation;
        for (int p = 0; p < MAX_PROBES; p++) {
            int slot = (idx + p) & MASK;
            if (STAMPS[slot] != gen) {
                STAMPS[slot] = gen;
                KEYS_XZ[slot] = keyXZ;
                KEYS_YR[slot] = keyYR;
                return false;
            }
            if (KEYS_XZ[slot] == keyXZ && KEYS_YR[slot] == keyYR) {
                return true;
            }
        }
        return false;
    }
}
