package com.crestlauncher.nullengine.render;

import net.minecraft.core.Rotations;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;

/**
 * Direct (non-reflective) era accessors for {@link EntityCacheKey}, legacy era
 * (<= 1.20.4): {@code ItemStack.getTag()}, {@code ArmorStand.isShowArms()} /
 * {@code isNoBasePlate()}, {@code Rotations.getX/Y/Z()}.
 *
 * <p>Direct calls are remapped by Loom into production jars; the previous
 * reflection-by-name lookups ({@code getMethod("getTag")} etc.) are NOT
 * remapped and silently returned null on pre-26.x release jars, collapsing
 * differently dyed/posed/equipped stands onto one cache key. Newer eras
 * provide their own copy of this class (see {@code src/eraKey*}); exactly one
 * copy is compiled per target (see build.gradle).
 */
public final class EntityKeyAccess {
    private EntityKeyAccess() {
    }

    /** Hash of the custom data that changes how an item renders (dyed colour, stored enchantments, ...). */
    public static int tagHash(ItemStack stack) {
        Object tag = stack.getTag();
        return tag == null ? 0 : tag.hashCode();
    }

    public static boolean showArms(ArmorStand stand) {
        return stand.isShowArms();
    }

    public static boolean noBasePlate(ArmorStand stand) {
        return stand.isNoBasePlate();
    }

    public static float rotX(Rotations r) {
        return r.getX();
    }

    public static float rotY(Rotations r) {
        return r.getY();
    }

    public static float rotZ(Rotations r) {
        return r.getZ();
    }
}
