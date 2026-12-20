package com.crestlauncher.nullengine.render;

/**
 * Submit-era stub: avoids {@code SignText}/{@code ChestBlockEntity} APIs; the
 * block-entity cache is never populated on this era.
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
