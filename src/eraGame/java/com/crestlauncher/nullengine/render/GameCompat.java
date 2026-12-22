package com.crestlauncher.nullengine.render;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Client accessors for Minecraft before 26.2. */
public final class GameCompat {
    private GameCompat() {
    }

    public static Camera mainCamera(Minecraft mc) {
        return mc.gameRenderer.getMainCamera();
    }

    public static void setScreen(Minecraft mc, Screen screen) {
        mc.setScreen(screen);
    }
}
