package com.crestlauncher.nullengine.util;

/**
 * Clean-room, zero-allocation 2D simplex-style lattice noise helper.
 *
 * <p>Provided as a standalone utility for client-side procedural effects
 * without allocating objects on the heap. Does <b>not</b> override Minecraft's
 * world-generation noise, so seeds and terrain remain 100% vanilla.
 */
public final class FastNoise {
    private static final double F2 = 0.5 * (Math.sqrt(3.0) - 1.0);
    private static final double G2 = (3.0 - Math.sqrt(3.0)) / 6.0;

    private static final int[] GRAD2_X = {1, -1, 1, -1, 1, -1, 0, 0};
    private static final int[] GRAD2_Y = {1, 1, -1, -1, 0, 0, 1, -1};

    private FastNoise() {
    }

    /** Evaluates 2D simplex-style gradient noise in roughly {@code [-1, 1]}. */
    public static double sample2D(double x, double y, long seed) {
        double s = (x + y) * F2;
        int i = fastFloor(x + s);
        int j = fastFloor(y + s);
        double t = (i + j) * G2;
        double x0 = x - (i - t);
        double y0 = y - (j - t);

        int i1 = x0 > y0 ? 1 : 0;
        int j1 = x0 > y0 ? 0 : 1;

        double x1 = x0 - i1 + G2;
        double y1 = y0 - j1 + G2;
        double x2 = x0 - 1.0 + 2.0 * G2;
        double y2 = y0 - 1.0 + 2.0 * G2;

        double n0 = contrib(x0, y0, hash(i, j, seed));
        double n1 = contrib(x1, y1, hash(i + i1, j + j1, seed));
        double n2 = contrib(x2, y2, hash(i + 1, j + 1, seed));
        return 70.0 * (n0 + n1 + n2);
    }

    private static double contrib(double dx, double dy, int g) {
        double t = 0.5 - dx * dx - dy * dy;
        if (t <= 0.0) {
            return 0.0;
        }
        t *= t;
        int idx = g & 7;
        return t * t * (GRAD2_X[idx] * dx + GRAD2_Y[idx] * dy);
    }

    private static int hash(int x, int y, long seed) {
        long h = seed ^ (x * 0x27d4eb2dL) ^ (y * 0x165667b1L);
        h = (h ^ (h >>> 15)) * 0x85ebca6bL;
        return (int) (h ^ (h >>> 13));
    }

    private static int fastFloor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }
}
