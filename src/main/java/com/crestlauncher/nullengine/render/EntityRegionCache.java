package com.crestlauncher.nullengine.render;

import java.util.HashMap;
import java.util.Map;

/**
 * Spatial chunk-region tracker for grouping resting entity statistics and
 * invalidating static batches per chunk when positions change.
 *
 * <p>Stores only lightweight primitive counts keyed by packed chunk coords
 * {@code (chunkX, chunkZ)}. Bounded at {@link #MAX_REGIONS} and cleared on
 * world disconnect or resource reload.
 */
public final class EntityRegionCache {
    private static final int MAX_REGIONS = 4096;
    private static final Map<Long, RegionState> REGIONS = new HashMap<>(128);

    private EntityRegionCache() {
    }

    public static void recordStatic(double x, double z, long gameTime) {
        long key = packChunk(((int) Math.floor(x)) >> 4, ((int) Math.floor(z)) >> 4);
        RegionState state = REGIONS.get(key);
        if (state == null) {
            if (REGIONS.size() >= MAX_REGIONS) {
                REGIONS.clear();
            }
            REGIONS.put(key, new RegionState(gameTime, 1));
            return;
        }
        if (state.lastTick != gameTime) {
            state.lastTick = gameTime;
            state.count = 1;
        } else {
            state.count++;
        }
    }

    public static int activeRegionCount() {
        return REGIONS.size();
    }

    public static void clear() {
        REGIONS.clear();
    }

    private static long packChunk(int cx, int cz) {
        return (cx & 0xFFFFFFFFL) | ((cz & 0xFFFFFFFFL) << 32);
    }

    private static final class RegionState {
        long lastTick;
        int count;

        RegionState(long lastTick, int count) {
            this.lastTick = lastTick;
            this.count = count;
        }
    }
}
