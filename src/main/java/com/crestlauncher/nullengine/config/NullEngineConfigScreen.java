package com.crestlauncher.nullengine.config;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * In-game settings screen, opened from ModMenu's "Config" button.
 *
 * <p>Changes apply immediately (the culling mixin reads {@link Config#get()}
 * every frame) and are written to {@code config/nullengine.json} on Done.
 */
public class NullEngineConfigScreen extends Screen {
    private static final int MAX_DISTANCE = 256;

    private final Screen parent;
    private boolean enabled;
    private int distance;

    public NullEngineConfigScreen(Screen parent) {
        super(Component.literal("NULL Engine"));
        this.parent = parent;
        Config cfg = Config.get();
        this.enabled = cfg.enabled;
        this.distance = Math.max(0, Math.min(MAX_DISTANCE, (int) Math.round(cfg.maxEntityDistance)));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int y = this.height / 4;

        this.addRenderableWidget(Button.builder(toggleLabel(), button -> {
            this.enabled = !this.enabled;
            button.setMessage(toggleLabel());
        }).bounds(cx - 100, y, 200, 20).build());

        this.addRenderableWidget(new AbstractSliderButton(cx - 100, y + 28, 200, 20,
                distanceLabel(), distance / (double) MAX_DISTANCE) {
            @Override
            protected void updateMessage() {
                setMessage(distanceLabel());
            }

            @Override
            protected void applyValue() {
                distance = (int) Math.round(this.value * MAX_DISTANCE);
            }
        });

        this.addRenderableWidget(Button.builder(Component.literal("Done"), button -> {
            Config cfg = Config.get();
            cfg.enabled = enabled;
            cfg.maxEntityDistance = distance;
            cfg.save();
            if (this.minecraft != null) {
                this.minecraft.setScreen(parent);
            }
        }).bounds(cx - 100, y + 64, 200, 20).build());
    }

    private Component toggleLabel() {
        return Component.literal("Culling: " + (enabled ? "ON" : "OFF"));
    }

    private Component distanceLabel() {
        return Component.literal(distance == 0
                ? "Entity distance: off (vanilla)"
                : "Entity distance: " + distance + " blocks");
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // super.render draws the dim background and the widgets.
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, this.height / 4 - 30, 0xFFFFFF);
        graphics.drawCenteredString(this.font,
                Component.literal("Nothing Unnecessary Loaded, Lazily"),
                this.width / 2, this.height / 4 - 16, 0x808080);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(parent);
        }
    }
}