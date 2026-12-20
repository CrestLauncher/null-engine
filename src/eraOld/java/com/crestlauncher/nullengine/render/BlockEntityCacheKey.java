package com.crestlauncher.nullengine.render;

import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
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

    // shortcut: SignText/isWaxed are 1.20+; pre-1.20 sign text is read via
    // getMessage(int,boolean) (1.18+) / getMessage(int) (1.16-1.17)
    // reflectively. Sign color/wax are not hashed on this era (cache opt-in).
    private static final java.lang.reflect.Method SIGN_GET_MESSAGE_2 = lookupSignMethod(2);
    private static final java.lang.reflect.Method SIGN_GET_MESSAGE_1 = lookupSignMethod(1);

    private static java.lang.reflect.Method lookupSignMethod(int params) {
        for (java.lang.reflect.Method m : SignBlockEntity.class.getMethods()) {
            if (m.getName().equals("getMessage") && m.getParameterCount() == params) {
                return m;
            }
        }
        return null;
    }

    public BlockEntityCacheKey setForSign(SignBlockEntity sign, int packedLight, int packedOverlay) {
        int h = 0;
        if (SIGN_GET_MESSAGE_2 != null) {
            for (int i = 0; i < 4; i++) {
                h = 31 * h + hashComponent(invokeSignMessage(sign, i, true));
                h = 31 * h + hashComponent(invokeSignMessage(sign, i, false));
            }
        } else if (SIGN_GET_MESSAGE_1 != null) {
            for (int i = 0; i < 4; i++) {
                h = 31 * h + hashComponent(invokeSignMessage(sign, i));
            }
        }
        return set(sign.getClass(), sign.getBlockState(), packedLight, packedOverlay, h);
    }

    private static int hashComponent(Component c) {
        return c == null ? 0 : c.hashCode();
    }

    private static Component invokeSignMessage(SignBlockEntity sign, Object... args) {
        java.lang.reflect.Method m = args.length == 2 ? SIGN_GET_MESSAGE_2 : SIGN_GET_MESSAGE_1;
        if (m == null) {
            return null;
        }
        try {
            return (Component) m.invoke(sign, args);
        } catch (ReflectiveOperationException e) {
            return null;
        }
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
