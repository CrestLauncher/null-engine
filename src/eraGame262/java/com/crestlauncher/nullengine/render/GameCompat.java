package com.crestlauncher.nullengine.render;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Client accessors for Minecraft 26.2+: camera getter renamed, screens moved to Gui. */
public final class GameCompat {
    private GameCompat() {
    }

    public static Camera mainCamera(Minecraft mc) {
        return mc.gameRenderer.mainCamera();
    }

    public static void setScreen(Minecraft mc, Screen screen) {
        mc.gui.setScreen(screen);
    }
}
