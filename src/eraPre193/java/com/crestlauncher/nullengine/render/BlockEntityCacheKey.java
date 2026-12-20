package com.crestlauncher.nullengine.render;

/**
 * Pre-1.19.3 stub: avoids {@code SignText} (added in 1.20).
 */
public final class BlockEntityCacheKey {
    private BlockEntityCacheKey() {
    }

    public static BlockEntityCacheKey createScratch() {
        return new BlockEntityCacheKey();
    }

    public BlockEntityCacheKey copy() {
        return this;
    }
}
