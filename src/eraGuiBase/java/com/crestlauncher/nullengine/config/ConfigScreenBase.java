package com.crestlauncher.nullengine.config;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Version-specific screen plumbing for Minecraft 1.20 - 1.21.x:
 * {@code Screen.render(GuiGraphics, ...)}. The 26.1+ copy lives in {@code src/eraGuiBase26}.
 */
public abstract class ConfigScreenBase extends Screen {
    protected ConfigScreenBase(Component title) {
        super(title);
    }

    /** Second header line drawn under the title. */
    protected abstract String subtitle();

    /** Switches to another screen (single place to adapt if Mojang renames setScreen). */
    protected final void showScreen(Screen next) {
        if (this.minecraft != null) {
            this.minecraft.setScreen(next);
        }
    }

    /** {@code AbstractWidget.visible} is a public field before 26.4 and protected from 26.4. */
    protected final void setWidgetVisible(AbstractWidget widget, boolean visible) {
        widget.visible = visible;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 10, 0xFFFFFF);
        graphics.drawCenteredString(this.font, Component.literal(subtitle()), this.width / 2, 20, 0x808080);
    }
}
