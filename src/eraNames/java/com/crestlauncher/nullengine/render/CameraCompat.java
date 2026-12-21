package com.crestlauncher.nullengine.render;

import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;

/** Camera accessors for Minecraft before 1.21.11, where the method is {@code getPosition()}. */
public final class CameraCompat {
    private CameraCompat() {
    }

    public static Vec3 position(Camera camera) {
        return camera.getPosition();
    }
}
