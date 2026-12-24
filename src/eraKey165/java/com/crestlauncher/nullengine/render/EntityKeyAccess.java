package com.crestlauncher.nullengine.render;

import net.minecraft.core.Rotations;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;

/**
 * Direct (non-reflective) era accessors for {@link EntityCacheKey}, 1.21.5+:
 * {@code Rotations} became a record in 1.21.5 ({@code x()/y()/z()}). Exactly
 * one copy is compiled per target (build.gradle).
 */
public final class EntityKeyAccess {
    private EntityKeyAccess() {
    }

    public static int tagHash(ItemStack stack) {
        Object components = stack.getComponents();
        return components == null ? 0 : components.hashCode();
    }

    public static boolean showArms(ArmorStand stand) {
        return stand.showArms();
    }

    public static boolean noBasePlate(ArmorStand stand) {
        return !stand.showBasePlate();
    }

    public static float rotX(Rotations r) {
        return r.x();
    }

    public static float rotY(Rotations r) {
        return r.y();
    }

    public static float rotZ(Rotations r) {
        return r.z();
    }
}
