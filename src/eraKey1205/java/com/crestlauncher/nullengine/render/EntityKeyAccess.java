package com.crestlauncher.nullengine.render;

import net.minecraft.core.Rotations;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;

/**
 * Direct (non-reflective) era accessors for {@link EntityCacheKey}, 1.20.5 –
 * 1.21.1: data components replace item tags in 1.20.5, while the armor-stand
 * and {@code Rotations} accessors keep their pre-1.21.2/1.21.5 names.
 * Exactly one {@code EntityKeyAccess} copy is compiled per target (build.gradle).
 */
public final class EntityKeyAccess {
    private EntityKeyAccess() {
    }

    public static int tagHash(ItemStack stack) {
        Object components = stack.getComponents();
        return components == null ? 0 : components.hashCode();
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
