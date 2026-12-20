package com.crestlauncher.nullengine.render;

import net.minecraft.client.Minecraft;

/**
 * Version-specific helpers for Minecraft 1.19.x - 26.x, where
 * {@code Options.fov()} returns an {@code OptionInstance<Integer>}.
 */
public final class VersionCompat {
    private VersionCompat() {
    }

    /** Returns the player's configured FOV in degrees (or 70.0 if unavailable). */
    public static double getFovDegrees(Minecraft mc) {
        if (mc == null || mc.options == null) {
            return 70.0;
        }
        return mc.options.fov().get();
    }
}
