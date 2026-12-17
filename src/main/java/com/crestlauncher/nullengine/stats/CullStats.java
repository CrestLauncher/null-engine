package com.crestlauncher.nullengine.stats;

import com.crestlauncher.nullengine.NullEngineClient;

/**
 * Cull-decision counters for benchmarking (see docs/BENCHMARKS.md).
 *
 * <p>Only touched when {@code benchStats} is enabled, so the hot path pays
 * one predictable branch. Render-thread only; the periodic summary resets
 * the counters so each log line is a per-interval rate.
 */
public final class CullStats {
    private static long considered;
    private static long distanceCulled;
    private static long occlusionCulled;
    private static long subpixelCulled;
    private static long shadowCulled;
    private static long blockEntityCulled;
    private static long nametagCulled;
    private static long lastLogMs;

    private CullStats() {
    }

    public static void considered() {
        considered++;
    }

    public static void distanceCulled() {
        distanceCulled++;
    }

    public static void occlusionCulled() {
        occlusionCulled++;
    }

    public static void subpixelCulled() {
        subpixelCulled++;
    }

    public static void shadowCulled() {
        shadowCulled++;
    }

    public static void blockEntityCulled() {
        blockEntityCulled++;
    }

    public static void nametagCulled() {
        nametagCulled++;
    }

    /** Log a summary at most every 10 s; called from the entity cull gate. */
    public static void maybeLog(long nowMs) {
        if (nowMs - lastLogMs < 10_000L) {
            return;
        }
        lastLogMs = nowMs;
        NullEngineClient.LOGGER.info(
                "[bench] considered={} distance={} occlusion={} subpixel={} shadow={} blockEntity={} nametag={}",
                considered, distanceCulled, occlusionCulled, subpixelCulled,
                shadowCulled, blockEntityCulled, nametagCulled);
        considered = 0;
        distanceCulled = 0;
        occlusionCulled = 0;
        subpixelCulled = 0;
        shadowCulled = 0;
        blockEntityCulled = 0;
        nametagCulled = 0;
    }
}
