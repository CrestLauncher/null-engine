package com.crestlauncher.nullengine.config;

import com.crestlauncher.nullengine.NullEngineClient;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * In-game settings screen, opened from ModMenu's "Config" button.
 *
 * <p>Uses a compact two-column layout with hover tooltips explaining every
 * button and slider. Changes persist to {@code config/nullengine.json} on Done.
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
    private boolean cacheStaticEntities;
    private boolean entityInstancing;
    private boolean cacheStaticBlockEntities;
    private boolean fastEntityTransforms;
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
        this.cacheStaticEntities = cfg.cacheStaticEntities;
        this.entityInstancing = cfg.entityInstancing;
        this.cacheStaticBlockEntities = cfg.cacheStaticBlockEntities;
        this.fastEntityTransforms = cfg.fastEntityTransforms;
        this.benchStats = cfg.benchStats;
    }

    private static int clamp(double value, int max) {
        return Math.max(0, Math.min(max, (int) Math.round(value)));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int leftX = cx - 155;
        int rightX = cx + 5;
        int colW = 150;
        int y = Math.max(40, this.height / 6);

        // Master switch (full width).
        this.addRenderableWidget(Button.builder(enabledLabel(), button -> {
            this.enabled = !this.enabled;
            button.setMessage(enabledLabel());
        }).bounds(leftX, y, 310, 20)
                .tooltip(tip("Master switch for all NULL Engine optimizations. Turn OFF to compare against vanilla."))
                .build());

        // Left column: distance sliders (Phase 1).
        addDistanceSlider(leftX, y + 24, colW, entityDistance, MAX_ENTITY_DISTANCE, "Entity dist",
                "Hides entities farther than this distance (in blocks). 0 = off (vanilla). Players & named mobs are exempt.",
                value -> entityDistance = value);
        addDistanceSlider(leftX, y + 48, colW, nametagDistance, MAX_NAMETAG_DISTANCE, "Nametag dist",
                "Hides player/entity nametags beyond this distance while keeping the entity visible. 0 = off (vanilla).",
                value -> nametagDistance = value);
        addDistanceSlider(leftX, y + 72, colW, shadowDistance, MAX_SHADOW_DISTANCE, "Shadow dist",
                "Skips round entity shadows beyond this distance for extra CPU FPS. 0 = off (vanilla).",
                value -> shadowDistance = value);
        addDistanceSlider(leftX, y + 96, colW, blockEntityDistance, MAX_BLOCK_ENTITY_DISTANCE, "Block-ent dist",
                "Skips chests, signs, and other block entities beyond this distance (beacons exempt). 0 = off (vanilla).",
                value -> blockEntityDistance = value);

        // Right column: feature toggles (Phase 1–3).
        this.addRenderableWidget(Button.builder(toggleLabel("Occlusion", occlusion), button -> {
            this.occlusion = !this.occlusion;
            button.setMessage(toggleLabel("Occlusion", occlusion));
        }).bounds(rightX, y + 24, colW, 20)
                .tooltip(tip("Skips entities completely hidden behind solid blocks. Costs CPU rays—keep OFF in wide open scenes or if using EntityCulling."))
                .build());

        this.addRenderableWidget(Button.builder(toggleLabel("Subpixel", subpixelCulling), button -> {
            this.subpixelCulling = !this.subpixelCulling;
            button.setMessage(toggleLabel("Subpixel", subpixelCulling));
        }).bounds(rightX, y + 48, colW, 20)
                .tooltip(tip("Skips tiny far-away entities smaller than half a pixel on screen. Safe default at 1080p."))
                .build());

        this.addRenderableWidget(Button.builder(toggleLabel("Cache entities", cacheStaticEntities), button -> {
            this.cacheStaticEntities = !this.cacheStaticEntities;
            button.setMessage(toggleLabel("Cache entities", cacheStaticEntities));
        }).bounds(rightX, y + 72, colW, 20)
                .tooltip(tip("Caches resting armor stands and item frames on the GPU. Auto-disables when Iris shaders are active."))
                .build());

        this.addRenderableWidget(Button.builder(toggleLabel("Instancing", entityInstancing), button -> {
            this.entityInstancing = !this.entityInstancing;
            button.setMessage(toggleLabel("Instancing", entityInstancing));
        }).bounds(rightX, y + 96, colW, 20)
                .tooltip(tip("Draws identical cached armor stands & item frames in 1 GPU draw call. Requires 'Cache entities' ON."))
                .build());

        this.addRenderableWidget(Button.builder(toggleLabel("Cache blocks", cacheStaticBlockEntities), button -> {
            this.cacheStaticBlockEntities = !this.cacheStaticBlockEntities;
            button.setMessage(toggleLabel("Cache blocks", cacheStaticBlockEntities));
        }).bounds(leftX, y + 120, colW, 20)
                .tooltip(tip("Caches closed chests and signs (including text) on the GPU. Falls back to vanilla when a chest opens or sign is edited."))
                .build());

        this.addRenderableWidget(Button.builder(toggleLabel("Fast text/math", fastEntityTransforms), button -> {
            this.fastEntityTransforms = !this.fastEntityTransforms;
            button.setMessage(toggleLabel("Fast text/math", fastEntityTransforms));
        }).bounds(rightX, y + 120, colW, 20)
                .tooltip(tip("Caches nametag text widths so unchanged labels aren't re-measured every frame. Best in crowded lobbies."))
                .build());

        this.addRenderableWidget(Button.builder(toggleLabel("Bench stats", benchStats), button -> {
            this.benchStats = !this.benchStats;
            button.setMessage(toggleLabel("Bench stats", benchStats));
        }).bounds(leftX, y + 144, 310, 20)
                .tooltip(tip("Logs [bench] cull & cache hit/miss counters to latest.log every 10s. Leave OFF during FPS tests."))
                .build());

        this.addRenderableWidget(Button.builder(Component.literal("Done"), button -> {
            Config cfg = Config.get();
            boolean clearNeeded = cfg.cacheStaticEntities != cacheStaticEntities
                    || cfg.cacheStaticBlockEntities != cacheStaticBlockEntities
                    || cfg.entityInstancing != entityInstancing;
            cfg.enabled = enabled;
            cfg.maxEntityDistance = entityDistance;
            cfg.maxNametagDistance = nametagDistance;
            cfg.maxShadowDistance = shadowDistance;
            cfg.maxBlockEntityDistance = blockEntityDistance;
            cfg.occlusion = occlusion;
            cfg.subpixelCulling = subpixelCulling;
            cfg.cacheStaticEntities = cacheStaticEntities;
            cfg.entityInstancing = entityInstancing;
            cfg.cacheStaticBlockEntities = cacheStaticBlockEntities;
            cfg.fastEntityTransforms = fastEntityTransforms;
            cfg.benchStats = benchStats;
            cfg.save();
            if (clearNeeded) {
                NullEngineClient.clearAllCaches();
            }
            if (this.minecraft != null) {
                this.minecraft.setScreen(parent);
            }
        }).bounds(cx - 100, y + 176, 200, 20)
                .tooltip(tip("Saves settings to config/nullengine.json and applies them immediately."))
                .build());
    }

    private void addDistanceSlider(int x, int y, int width, int value, int max, String label,
                                   String tooltipText, java.util.function.IntConsumer setter) {
        DistanceSlider slider = new DistanceSlider(x, y, width, 20, value, max, label) {
            @Override
            void set(int newValue) {
                setter.accept(newValue);
            }
        };
        slider.setTooltip(tip(tooltipText));
        this.addRenderableWidget(slider);
    }

    private static Tooltip tip(String text) {
        return Tooltip.create(Component.literal(text));
    }

    private Component enabledLabel() {
        return Component.literal("NULL Engine: " + (enabled ? "ON" : "OFF"));
    }

    private static Component toggleLabel(String name, boolean value) {
        return Component.literal(name + ": " + (value ? "ON" : "OFF"));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int headerY = Math.max(12, this.height / 6 - 28);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, headerY, 0xFFFFFF);
        graphics.drawCenteredString(this.font,
                Component.literal("Nothing Unnecessary Loaded, Lazily"),
                this.width / 2, headerY + 12, 0x808080);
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
                    ? this.label + ": off"
                    : this.label + ": " + value + "m"));
        }

        @Override
        protected void applyValue() {
            set(current());
        }
    }
}
