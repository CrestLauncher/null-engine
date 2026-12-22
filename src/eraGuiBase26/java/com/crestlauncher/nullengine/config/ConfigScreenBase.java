package com.crestlauncher.nullengine.config;

import com.crestlauncher.nullengine.render.GameCompat;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Version-specific screen plumbing for Minecraft 26.1+: {@code GuiGraphics} became
 * {@code GuiGraphicsExtractor} and {@code Screen.render} became {@code extractRenderState}.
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
            GameCompat.setScreen(this.minecraft, next);
        }
    }

    /** {@code AbstractWidget.visible} is a public field before 26.4 and protected from 26.4. */
    protected final void setWidgetVisible(AbstractWidget widget, boolean visible) {
        widget.visible = visible;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, this.title, this.width / 2, 10, 0xFFFFFFFF);
        graphics.centeredText(this.font, Component.literal(subtitle()), this.width / 2, 20, 0xFF808080);
    }
}
