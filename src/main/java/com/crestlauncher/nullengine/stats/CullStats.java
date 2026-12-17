package com.crestlauncher.nullengine.stats;

import com.crestlauncher.nullengine.NullEngineClient;

/**
 * Cull and render-cache decision counters for benchmarking (see docs/BENCHMARKS.md).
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
    private static long entityCacheHit;
    private static long entityCacheMiss;
    private static long entityCacheFallback;
    private static long blockEntityCacheHit;
    private static long blockEntityCacheMiss;
    private static long blockEntityCacheFallback;
    private static long cacheEvictions;
    private static long lastLogMs;

    private CullStats() {
    }

    public static void considered() { considered++; }
    public static void distanceCulled() { distanceCulled++; }
    public static void occlusionCulled() { occlusionCulled++; }
    public static void subpixelCulled() { subpixelCulled++; }
    public static void shadowCulled() { shadowCulled++; }
    public static void blockEntityCulled() { blockEntityCulled++; }
    public static void nametagCulled() { nametagCulled++; }
    public static void entityCacheHit() { entityCacheHit++; }
    public static void entityCacheMiss() { entityCacheMiss++; }
    public static void entityCacheFallback() { entityCacheFallback++; }
    public static void blockEntityCacheHit() { blockEntityCacheHit++; }
    public static void blockEntityCacheMiss() { blockEntityCacheMiss++; }
    public static void blockEntityCacheFallback() { blockEntityCacheFallback++; }
    public static void cacheEvictions() { cacheEvictions++; }

    /** Log a summary at most every 10 s; safe to call from any render gate. */
    public static void maybeLog(long nowMs) {
        if (nowMs - lastLogMs < 10_000L) {
            return;
        }
        lastLogMs = nowMs;
        NullEngineClient.LOGGER.info(
                "[bench] considered={} distance={} occlusion={} subpixel={} shadow={} blockEntity={} nametag={} "
                        + "eCacheHit={} eCacheMiss={} eFallback={} beCacheHit={} beCacheMiss={} beFallback={} evictions={}",
                considered, distanceCulled, occlusionCulled, subpixelCulled,
                shadowCulled, blockEntityCulled, nametagCulled,
                entityCacheHit, entityCacheMiss, entityCacheFallback,
                blockEntityCacheHit, blockEntityCacheMiss, blockEntityCacheFallback,
                cacheEvictions);
        considered = 0;
        distanceCulled = 0;
        occlusionCulled = 0;
        subpixelCulled = 0;
        shadowCulled = 0;
        blockEntityCulled = 0;
        nametagCulled = 0;
        entityCacheHit = 0;
        entityCacheMiss = 0;
        entityCacheFallback = 0;
        blockEntityCacheHit = 0;
        blockEntityCacheMiss = 0;
        blockEntityCacheFallback = 0;
        cacheEvictions = 0;
    }
}
