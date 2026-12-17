package com.crestlauncher.nullengine.render;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.stats.CullStats;
import net.minecraft.world.level.Level;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Central memory-capped LRU manager for cached GPU vertex buffers
 * (render-thread only).
 *
 * <p>Manages two LRU pools sharing a single byte budget derived from
 * {@link Config#maxCacheMemoryMb}:
 * <ul>
 *   <li>Entity geometry caches keyed by {@link EntityCacheKey} (used directly
 *       and shared across identical resting entities when instancing is on).</li>
 *   <li>Block-entity geometry caches keyed by {@link BlockEntityCacheKey}
 *       (chests and signs including their text).</li>
 * </ul>
 *
 * <p>Every GPU buffer is closed on eviction, world change, disconnect, and
 * resource reload so VRAM cannot leak.
 */
public final class RenderCacheManager {
    private static final long BYTES_PER_MIB = 1024L * 1024L;

    private static final LinkedHashMap<EntityCacheKey, Entry> ENTITY_CACHE =
            new LinkedHashMap<>(256, 0.75f, true);
    private static final LinkedHashMap<BlockEntityCacheKey, Entry> BLOCK_ENTITY_CACHE =
            new LinkedHashMap<>(256, 0.75f, true);

    private static long totalMemoryBytes;
    private static Level lastLevel;

    private RenderCacheManager() {
    }

    /** Ensure cache belongs to the active level; clears if the level changed. */
    public static void checkLevel(Level level) {
        if (level != lastLevel) {
            clearAll();
            lastLevel = level;
        }
    }

    public static List<CachedGeometry> getEntity(EntityCacheKey key) {
        Entry e = ENTITY_CACHE.get(key);
        return e == null ? null : e.geometries;
    }

    public static void putEntity(EntityCacheKey key, List<CachedGeometry> geometries) {
        if (geometries == null || geometries.isEmpty()) {
            return;
        }
        long bytes = sumBytes(geometries);
        Entry prev = ENTITY_CACHE.put(key, new Entry(geometries, bytes));
        if (prev != null) {
            totalMemoryBytes -= prev.bytes;
            closeAll(prev.geometries);
        }
        totalMemoryBytes += bytes;
        enforceBudget();
    }

    public static List<CachedGeometry> getBlockEntity(BlockEntityCacheKey key) {
        Entry e = BLOCK_ENTITY_CACHE.get(key);
        return e == null ? null : e.geometries;
    }

    public static void putBlockEntity(BlockEntityCacheKey key, List<CachedGeometry> geometries) {
        if (geometries == null || geometries.isEmpty()) {
            return;
        }
        long bytes = sumBytes(geometries);
        Entry prev = BLOCK_ENTITY_CACHE.put(key, new Entry(geometries, bytes));
        if (prev != null) {
            totalMemoryBytes -= prev.bytes;
            closeAll(prev.geometries);
        }
        totalMemoryBytes += bytes;
        enforceBudget();
    }

    public static long totalMemoryBytes() {
        return totalMemoryBytes;
    }

    public static int entityEntryCount() {
        return ENTITY_CACHE.size();
    }

    public static int blockEntityEntryCount() {
        return BLOCK_ENTITY_CACHE.size();
    }

    /** Frees all GPU vertex buffers immediately (call on render thread). */
    public static void clearAll() {
        for (Entry e : ENTITY_CACHE.values()) {
            closeAll(e.geometries);
        }
        ENTITY_CACHE.clear();
        for (Entry e : BLOCK_ENTITY_CACHE.values()) {
            closeAll(e.geometries);
        }
        BLOCK_ENTITY_CACHE.clear();
        totalMemoryBytes = 0L;
        lastLevel = null;
    }

    private static void enforceBudget() {
        Config cfg = Config.get();
        long budget = Math.max(4L, cfg.maxCacheMemoryMb) * BYTES_PER_MIB;
        while (totalMemoryBytes > budget && (!ENTITY_CACHE.isEmpty() || !BLOCK_ENTITY_CACHE.isEmpty())) {
            // Evict from whichever pool is larger first.
            if (ENTITY_CACHE.size() >= BLOCK_ENTITY_CACHE.size() && !ENTITY_CACHE.isEmpty()) {
                Iterator<Map.Entry<EntityCacheKey, Entry>> it = ENTITY_CACHE.entrySet().iterator();
                Entry evicted = it.next().getValue();
                it.remove();
                totalMemoryBytes -= evicted.bytes;
                closeAll(evicted.geometries);
            } else if (!BLOCK_ENTITY_CACHE.isEmpty()) {
                Iterator<Map.Entry<BlockEntityCacheKey, Entry>> it = BLOCK_ENTITY_CACHE.entrySet().iterator();
                Entry evicted = it.next().getValue();
                it.remove();
                totalMemoryBytes -= evicted.bytes;
                closeAll(evicted.geometries);
            }
            if (cfg.benchStats) {
                CullStats.cacheEvictions();
            }
        }
    }

    private static long sumBytes(List<CachedGeometry> geometries) {
        long sum = 0L;
        for (CachedGeometry g : geometries) {
            sum += g.memoryBytes();
        }
        return sum;
    }

    private static void closeAll(List<CachedGeometry> geometries) {
        for (CachedGeometry g : geometries) {
            g.close();
        }
    }

    private static final class Entry {
        final List<CachedGeometry> geometries;
        final long bytes;

        Entry(List<CachedGeometry> geometries, long bytes) {
            this.geometries = geometries;
            this.bytes = bytes;
        }
    }
}
