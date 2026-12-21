package com.crestlauncher.nullengine.render;

import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;

/** Camera accessors for Minecraft 1.21.11+, where {@code getPosition()} became {@code position()}. */
public final class CameraCompat {
    private CameraCompat() {
    }

    public static Vec3 position(Camera camera) {
        return camera.position();
    }
}
