package com.crestlauncher.nullengine.render;

import net.minecraft.core.Rotations;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;

/**
 * Direct (non-reflective) era accessors for {@link EntityCacheKey}, 1.21.2 –
 * 1.21.4: armor-stand flags were renamed/inverted in 1.21.2
 * ({@code showArms()} / {@code showBasePlate()}); {@code Rotations} still uses
 * {@code getX/Y/Z()}. Exactly one copy is compiled per target (build.gradle).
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
        return r.getX();
    }

    public static float rotY(Rotations r) {
        return r.getY();
    }

    public static float rotZ(Rotations r) {
        return r.getZ();
    }
}
