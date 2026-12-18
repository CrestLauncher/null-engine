package com.crestlauncher.nullengine.render;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;

/**
 * State key for cached static block entities (closed chests and signs
 * including their front and back text).
 *
 * <p><b>Zero-allocation lookup path:</b> reuse a thread-confined scratch key
 * via {@link #createScratch()} and {@link #setForChest} / {@link #setForSign}.
 * Only cache misses call {@link #copy()}.
 */
public final class BlockEntityCacheKey {
    private Class<?> beClass;
    private BlockState blockState;
    private int packedLight;
    private int packedOverlay;
    private int contentHash;
    private int hash;

    private BlockEntityCacheKey() {
    }

    private BlockEntityCacheKey(Class<?> beClass, BlockState blockState,
                                int packedLight, int packedOverlay,
                                int contentHash, int hash) {
        this.beClass = beClass;
        this.blockState = blockState;
        this.packedLight = packedLight;
        this.packedOverlay = packedOverlay;
        this.contentHash = contentHash;
        this.hash = hash;
    }

    public static BlockEntityCacheKey createScratch() {
        return new BlockEntityCacheKey();
    }

    public BlockEntityCacheKey copy() {
        return new BlockEntityCacheKey(beClass, blockState, packedLight, packedOverlay, contentHash, hash);
    }

    public BlockEntityCacheKey setForChest(ChestBlockEntity chest, int packedLight, int packedOverlay) {
        return set(ChestBlockEntity.class, chest.getBlockState(), packedLight, packedOverlay, 0);
    }

    public BlockEntityCacheKey setForSign(SignBlockEntity sign, int packedLight, int packedOverlay) {
        int h = sign.isWaxed() ? 1 : 0;
        h = 31 * h + hashSignText(sign.getFrontText());
        h = 31 * h + hashSignText(sign.getBackText());
        return set(sign.getClass(), sign.getBlockState(), packedLight, packedOverlay, h);
    }

    private BlockEntityCacheKey set(Class<?> cls, BlockState state,
                                    int light, int overlay, int content) {
        this.beClass = cls;
        this.blockState = state;
        this.packedLight = light;
        this.packedOverlay = overlay;
        this.contentHash = content;
        int h = cls.hashCode();
        h = 31 * h + (state == null ? 0 : state.hashCode());
        h = 31 * h + light;
        h = 31 * h + overlay;
        h = 31 * h + content;
        this.hash = h;
        return this;
    }

    private static int hashSignText(SignText text) {
        if (text == null) {
            return 0;
        }
        int h = text.getColor().getId();
        h = 31 * h + (text.hasGlowingText() ? 1 : 0);
        Component[] messages = text.getMessages(false);
        for (int i = 0; i < messages.length; i++) {
            Component c = messages[i];
            h = 31 * h + (c == null ? 0 : c.hashCode());
        }
        return h;
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BlockEntityCacheKey other)) return false;
        return this.hash == other.hash
                && this.packedLight == other.packedLight
                && this.packedOverlay == other.packedOverlay
                && this.contentHash == other.contentHash
                && this.beClass == other.beClass
                && Objects.equals(this.blockState, other.blockState);
    }
}
