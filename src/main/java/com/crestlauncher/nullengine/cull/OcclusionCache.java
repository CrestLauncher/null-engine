package com.crestlauncher.nullengine.cull;

import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Per-entity occlusion result cache (render-thread only).
 *
 * <p>Stores the last occluded/visible result for each entity for a small number
 * of game ticks (configurable via {@code occlusionCacheTicks}). Entries are
 * invalidated immediately if:
 * <ul>
 *   <li>the game tick delta exceeds {@code cacheTicks},</li>
 *   <li>the camera moves more than {@link #CAM_MOVE_SQ_THRESHOLD} blocks^2,</li>
 *   <li>the entity moves more than {@link #ENTITY_MOVE_SQ_THRESHOLD} blocks^2,</li>
 *   <li>the active {@link Level} instance changes, or {@link #clear()} is called.</li>
 * </ul>
 *
 * <p>Bounded by {@link #MAX_ENTRIES}; stale entries are pruned periodically so
 * long sessions never leak memory.
 */
public final class OcclusionCache {
    private static final double CAM_MOVE_SQ_THRESHOLD = 0.25 * 0.25;
    private static final double ENTITY_MOVE_SQ_THRESHOLD = 0.15 * 0.15;
    private static final int MAX_ENTRIES = 16_384;
    private static final long PRUNE_INTERVAL_TICKS = 40L;

    private static final Map<Integer, Entry> ENTRIES = new HashMap<>(512);
    private static Level lastLevel;
    private static double lastCamX;
    private static double lastCamY;
    private static double lastCamZ;
    private static long lastPruneTick = Long.MIN_VALUE;

    private OcclusionCache() {
    }

    /** Clear all cached occlusion decisions (call on world leave/reload). */
    public static void clear() {
        ENTRIES.clear();
        lastLevel = null;
        lastPruneTick = Long.MIN_VALUE;
    }

    /**
     * Checks occlusion using the cache when valid, otherwise runs
     * {@link OcclusionRay#isBoxOccluded} and stores the result.
     */
    public static boolean isOccludedCached(Level level, int entityId, AABB box,
                                           double camX, double camY, double camZ,
                                           double entityX, double entityY, double entityZ,
                                           int cacheTicks) {
        if (level == null || cacheTicks <= 0) {
            return OcclusionRay.isBoxOccluded(level, camX, camY, camZ, box);
        }

        long nowTick = level.getGameTime();
        if (level != lastLevel) {
            clear();
            lastLevel = level;
            lastCamX = camX;
            lastCamY = camY;
            lastCamZ = camZ;
        } else {
            double dcx = camX - lastCamX;
            double dcy = camY - lastCamY;
            double dcz = camZ - lastCamZ;
            if (dcx * dcx + dcy * dcy + dcz * dcz > CAM_MOVE_SQ_THRESHOLD) {
                ENTRIES.clear();
                lastCamX = camX;
                lastCamY = camY;
                lastCamZ = camZ;
            }
        }

        if (nowTick - lastPruneTick >= PRUNE_INTERVAL_TICKS || ENTRIES.size() > MAX_ENTRIES) {
            prune(nowTick, cacheTicks);
            lastPruneTick = nowTick;
        }

        Entry entry = ENTRIES.get(entityId);
        if (entry != null && nowTick >= entry.tick && (nowTick - entry.tick) < cacheTicks) {
            double dex = entityX - entry.ex;
            double dey = entityY - entry.ey;
            double dez = entityZ - entry.ez;
            if (dex * dex + dey * dey + dez * dez <= ENTITY_MOVE_SQ_THRESHOLD) {
                return entry.occluded;
            }
        }

        boolean occluded = OcclusionRay.isBoxOccluded(level, camX, camY, camZ, box);
        if (entry == null) {
            if (ENTRIES.size() >= MAX_ENTRIES) {
                prune(nowTick, cacheTicks);
            }
            ENTRIES.put(entityId, new Entry(nowTick, entityX, entityY, entityZ, occluded));
        } else {
            entry.tick = nowTick;
            entry.ex = entityX;
            entry.ey = entityY;
            entry.ez = entityZ;
            entry.occluded = occluded;
        }
        return occluded;
    }

    private static void prune(long nowTick, int cacheTicks) {
        Iterator<Map.Entry<Integer, Entry>> it = ENTRIES.entrySet().iterator();
        while (it.hasNext()) {
            Entry e = it.next().getValue();
            if (nowTick < e.tick || (nowTick - e.tick) >= cacheTicks) {
                it.remove();
            }
        }
        if (ENTRIES.size() > MAX_ENTRIES) {
            ENTRIES.clear();
        }
    }

    private static final class Entry {
        long tick;
        double ex;
        double ey;
        double ez;
        boolean occluded;

        Entry(long tick, double ex, double ey, double ez, boolean occluded) {
            this.tick = tick;
            this.ex = ex;
            this.ey = ey;
            this.ez = ez;
            this.occluded = occluded;
        }
    }
}
