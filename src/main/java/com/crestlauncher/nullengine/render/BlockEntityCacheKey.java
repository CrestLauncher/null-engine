package com.crestlauncher.nullengine.render;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;

/**
 * Immutable state key for cached static block entities (closed chests and
 * signs including their front and back text).
 *
 * <p>Any change to block state (facing, chest type, rotation, attachment),
 * packed light, sign text, color, glowing text, or waxed flag produces a
 * different key and invalidates the cached GPU buffer immediately.
 */
public final class BlockEntityCacheKey {
    private final Class<?> beClass;
    private final BlockState blockState;
    private final int packedLight;
    private final int packedOverlay;
    private final int contentHash;
    private final int hash;

    private BlockEntityCacheKey(Class<?> beClass, BlockState blockState,
                                int packedLight, int packedOverlay, int contentHash) {
        this.beClass = beClass;
        this.blockState = blockState;
        this.packedLight = packedLight;
        this.packedOverlay = packedOverlay;
        this.contentHash = contentHash;
        this.hash = Objects.hash(beClass, blockState, packedLight, packedOverlay, contentHash);
    }

    public static BlockEntityCacheKey forChest(ChestBlockEntity chest, int packedLight, int packedOverlay) {
        return new BlockEntityCacheKey(ChestBlockEntity.class, chest.getBlockState(),
                packedLight, packedOverlay, 0);
    }

    public static BlockEntityCacheKey forSign(SignBlockEntity sign, int packedLight, int packedOverlay) {
        int h = sign.isWaxed() ? 1 : 0;
        h = 31 * h + hashSignText(sign.getFrontText());
        h = 31 * h + hashSignText(sign.getBackText());
        return new BlockEntityCacheKey(sign.getClass(), sign.getBlockState(),
                packedLight, packedOverlay, h);
    }

    private static int hashSignText(SignText text) {
        if (text == null) {
            return 0;
        }
        int h = text.getColor().getId();
        h = 31 * h + (text.hasGlowingText() ? 1 : 0);
        Component[] messages = text.getMessages(false);
        for (Component c : messages) {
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
