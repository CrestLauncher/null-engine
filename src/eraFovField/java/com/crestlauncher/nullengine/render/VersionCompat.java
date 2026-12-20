package com.crestlauncher.nullengine.render;

import net.minecraft.client.Minecraft;

/**
 * Version-specific helpers for Minecraft 1.17.x - 1.18.x, where
 * {@code Options.fov} is a raw {@code double} field (prior to 1.19's
 * {@code OptionInstance}).
 */
public final class VersionCompat {
    private VersionCompat() {
    }

    /** Returns the player's configured FOV in degrees (or 70.0 if unavailable). */
    public static double getFovDegrees(Minecraft mc) {
        if (mc == null || mc.options == null) {
            return 70.0;
        }
        return mc.options.fov;
    }
}
