package com.crestlauncher.nullengine.config;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * In-game settings screen, opened from ModMenu's "Config" button.
 *
 * <p>Changes apply immediately (the culling mixins read {@link Config#get()}
 * every frame) and are written to {@code config/nullengine.json} on Done.
 * Distances of 0 mean "off (vanilla)" — the lossless default profile.
 */
public class NullEngineConfigScreen extends Screen {
    private static final int MAX_ENTITY_DISTANCE = 256;
    private static final int MAX_NAMETAG_DISTANCE = 128;
    private static final int MAX_SHADOW_DISTANCE = 128;
    private static final int MAX_BLOCK_ENTITY_DISTANCE = 256;

    private final Screen parent;
    private boolean enabled;
    private int entityDistance;
    private int nametagDistance;
    private int shadowDistance;
    private int blockEntityDistance;
    private boolean occlusion;
    private boolean subpixelCulling;
    private boolean benchStats;

    public NullEngineConfigScreen(Screen parent) {
        super(Component.literal("NULL Engine"));
        this.parent = parent;
        Config cfg = Config.get();
        this.enabled = cfg.enabled;
        this.entityDistance = clamp(cfg.maxEntityDistance, MAX_ENTITY_DISTANCE);
        this.nametagDistance = clamp(cfg.maxNametagDistance, MAX_NAMETAG_DISTANCE);
        this.shadowDistance = clamp(cfg.maxShadowDistance, MAX_SHADOW_DISTANCE);
        this.blockEntityDistance = clamp(cfg.maxBlockEntityDistance, MAX_BLOCK_ENTITY_DISTANCE);
        this.occlusion = cfg.occlusion;
        this.subpixelCulling = cfg.subpixelCulling;
        this.benchStats = cfg.benchStats;
    }

    private static int clamp(double value, int max) {
        return Math.max(0, Math.min(max, (int) Math.round(value)));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int y = this.height / 4;

        this.addRenderableWidget(Button.builder(enabledLabel(), button -> {
            this.enabled = !this.enabled;
            button.setMessage(enabledLabel());
        }).bounds(cx - 100, y, 200, 20).build());

        addDistanceSlider(cx, y + 24, entityDistance, MAX_ENTITY_DISTANCE, "Entity distance",
                value -> entityDistance = value);
        addDistanceSlider(cx, y + 48, nametagDistance, MAX_NAMETAG_DISTANCE, "Nametag distance",
                value -> nametagDistance = value);
        addDistanceSlider(cx, y + 72, shadowDistance, MAX_SHADOW_DISTANCE, "Shadow distance",
                value -> shadowDistance = value);
        addDistanceSlider(cx, y + 96, blockEntityDistance, MAX_BLOCK_ENTITY_DISTANCE, "Block-entity distance",
                value -> blockEntityDistance = value);

        this.addRenderableWidget(Button.builder(occlusionLabel(), button -> {
            this.occlusion = !this.occlusion;
            button.setMessage(occlusionLabel());
        }).bounds(cx - 100, y + 120, 200, 20).build());

        this.addRenderableWidget(Button.builder(subpixelLabel(), button -> {
            this.subpixelCulling = !this.subpixelCulling;
            button.setMessage(subpixelLabel());
        }).bounds(cx - 100, y + 144, 200, 20).build());

        this.addRenderableWidget(Button.builder(benchLabel(), button -> {
            this.benchStats = !this.benchStats;
            button.setMessage(benchLabel());
        }).bounds(cx - 100, y + 168, 200, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Done"), button -> {
            Config cfg = Config.get();
            cfg.enabled = enabled;
            cfg.maxEntityDistance = entityDistance;
            cfg.maxNametagDistance = nametagDistance;
            cfg.maxShadowDistance = shadowDistance;
            cfg.maxBlockEntityDistance = blockEntityDistance;
            cfg.occlusion = occlusion;
            cfg.subpixelCulling = subpixelCulling;
            cfg.benchStats = benchStats;
            cfg.save();
            if (this.minecraft != null) {
                this.minecraft.setScreen(parent);
            }
        }).bounds(cx - 100, y + 200, 200, 20).build());
    }

    private void addDistanceSlider(int cx, int y, int value, int max, String label,
                                   java.util.function.IntConsumer setter) {
        this.addRenderableWidget(new DistanceSlider(cx - 100, y, 200, 20, value, max, label) {
            @Override
            void set(int newValue) {
                setter.accept(newValue);
            }
        });
    }

    private Component enabledLabel() {
        return Component.literal("Culling: " + (enabled ? "ON" : "OFF"));
    }

    private Component occlusionLabel() {
        return Component.literal("Occlusion culling: " + (occlusion ? "ON (expensive)" : "OFF"));
    }

    private Component subpixelLabel() {
        return Component.literal("Subpixel culling: " + (subpixelCulling ? "ON" : "OFF"));
    }

    private Component benchLabel() {
        return Component.literal("Bench stats (log): " + (benchStats ? "ON" : "OFF"));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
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

    /** Shared 0..max slider; a value of 0 means "off / vanilla". */
    private abstract static class DistanceSlider extends AbstractSliderButton {
        private final int max;
        private final String label;

        DistanceSlider(int x, int y, int width, int height, int value, int max, String label) {
            super(x, y, width, height,
                    Component.empty(), max <= 0 ? 0.0D : value / (double) max);
            this.max = max;
            this.label = label;
            updateMessage();
        }

        abstract void set(int value);

        private int current() {
            return (int) Math.round(this.value * this.max);
        }

        @Override
        protected void updateMessage() {
            int value = current();
            setMessage(Component.literal(value == 0
                    ? this.label + ": off (vanilla)"
                    : this.label + ": " + value + " blocks"));
        }

        @Override
        protected void applyValue() {
            set(current());
        }
    }
}
