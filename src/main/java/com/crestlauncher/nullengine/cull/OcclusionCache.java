package com.crestlauncher.nullengine.cull;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.render.FrameState;
import com.crestlauncher.nullengine.render.RenderCompat;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Per-entity occlusion result cache (render-thread only).
 *
 * <p>Backed by fastutil's {@link Int2ObjectOpenHashMap} to eliminate boxed
 * {@code Integer} keys on every lookup. Pruning uses {@code fastIterator()}
 * for zero-allocation iteration. Honors {@link FrameState#tryConsumeOcclusionRay()}
 * so rapid camera turns never cause CPU frame spikes.
 */
public final class OcclusionCache {
    private static final double CAM_MOVE_SQ_THRESHOLD = 0.5 * 0.5;
    private static final double ENTITY_MOVE_SQ_THRESHOLD = 0.15 * 0.15;
    private static final int MAX_ENTRIES = 16_384;
    private static final long PRUNE_INTERVAL_TICKS = 40L;

    private static final Int2ObjectOpenHashMap<Entry> ENTRIES = new Int2ObjectOpenHashMap<>(512);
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
     * {@link OcclusionRay#isBoxOccluded} (subject to the per-frame ray budget)
     * and stores the result.
     */
    public static boolean isOccludedCached(Level level, int entityId, AABB box,
                                           double camX, double camY, double camZ,
                                           double entityX, double entityY, double entityZ,
                                           int cacheTicks) {
        if (level == null) {
            return false;
        }
        long nowTick = FrameState.isValid() ? FrameState.gameTime() : level.getGameTime();
        // Async path: snapshot here, raycast on the worker (EntityCulling absent only).
        if (Config.get().asyncOcclusion && !RenderCompat.suppressedByEntityCulling()) {
            return AsyncOcclusion.isOccluded(level, entityId, box, camX, camY, camZ,
                    entityX, entityY, entityZ, cacheTicks, nowTick);
        }
        if (cacheTicks <= 0) {
            if (!FrameState.tryConsumeOcclusionRay()) {
                return false;
            }
            return OcclusionRay.isBoxOccluded(level, camX, camY, camZ, box);
        }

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

        // Enforce per-frame ray budget; fail open (visible) when exhausted.
        if (!FrameState.tryConsumeOcclusionRay()) {
            return false;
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
        ObjectIterator<Int2ObjectMap.Entry<Entry>> it = ENTRIES.int2ObjectEntrySet().fastIterator();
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
