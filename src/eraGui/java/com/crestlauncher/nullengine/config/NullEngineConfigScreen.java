package com.crestlauncher.nullengine.config;

import com.crestlauncher.nullengine.NullEngineClient;
import com.crestlauncher.nullengine.render.RenderCompat;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * In-game settings screen, opened from ModMenu's "Config" button.
 *
 * <p>Features one-click presets (Vanilla, Balanced, Max FPS), mouse-wheel
 * scrolling so all rows fit comfortably at any GUI scale (including 1080p scale 4),
 * per-feature toggles, and plain-English tooltips.
 * Strictly client-side rendering settings; never modifies or deletes world data.
 */
public class NullEngineConfigScreen extends ConfigScreenBase {
    private static final int MAX_ENTITY_DISTANCE = 256;
    private static final int MAX_NAMETAG_DISTANCE = 128;
    private static final int MAX_SHADOW_DISTANCE = 128;
    private static final int MAX_BLOCK_ENTITY_DISTANCE = 256;
    private static final int MAX_PARTICLE_DISTANCE = 128;
    private static final int MAX_CACHE_MB = 256;
    private static final int MAX_OCC_TICKS = 12;
    private static final int MAX_OCC_RAYS = 512;
    private static final int MAX_ANIM_LOD = 128;

    private static final int TOP_PADDING = 32;
    private static final int BOTTOM_RESERVED = 30;

    private final Screen parent;
    private final List<AbstractWidget> scrollableWidgets = new ArrayList<>();
    private final List<Integer> scrollableBaseY = new ArrayList<>();
    private int scrollOffset;
    private int maxScroll;

    private boolean enabled;
    private int entityDistance;
    private int nametagDistance;
    private int shadowDistance;
    private int blockEntityDistance;
    private int particleDistance;
    private int cacheMemoryMb;
    private int occlusionCacheTicks;
    private int maxOcclusionRaysPerFrame;
    private int animLodDistance;
    private boolean occlusion;
    private boolean adaptiveOcclusion;
    private boolean subpixelCulling;
    private boolean cacheStaticEntities;
    private boolean entityInstancing;
    private boolean cacheStaticBlockEntities;
    private boolean blockEntityInstancing;
    private boolean batchStaticRegions;
    private boolean dedupShadows;
    private boolean fastEntityTransforms;
    private boolean benchStats;
    private boolean tickCulling;
    private boolean frameGovernor;

    public NullEngineConfigScreen(Screen parent) {
        super(Component.literal("NULL Engine"));
        this.parent = parent;
        loadFromConfig(Config.get());
    }

    private void loadFromConfig(Config cfg) {
        this.enabled = cfg.enabled;
        this.entityDistance = clamp(cfg.maxEntityDistance, 0, MAX_ENTITY_DISTANCE);
        this.nametagDistance = clamp(cfg.maxNametagDistance, 0, MAX_NAMETAG_DISTANCE);
        this.shadowDistance = clamp(cfg.maxShadowDistance, 0, MAX_SHADOW_DISTANCE);
        this.blockEntityDistance = clamp(cfg.maxBlockEntityDistance, 0, MAX_BLOCK_ENTITY_DISTANCE);
        this.particleDistance = clamp(cfg.maxParticleDistance, 0, MAX_PARTICLE_DISTANCE);
        this.cacheMemoryMb = clamp(cfg.maxCacheMemoryMb, 4, MAX_CACHE_MB);
        this.occlusionCacheTicks = clamp(cfg.occlusionCacheTicks, 0, MAX_OCC_TICKS);
        this.maxOcclusionRaysPerFrame = clamp(cfg.maxOcclusionRaysPerFrame, 0, MAX_OCC_RAYS);
        this.animLodDistance = clamp(cfg.entityAnimLodDistance, 0, MAX_ANIM_LOD);
        this.occlusion = cfg.occlusion;
        this.adaptiveOcclusion = cfg.adaptiveOcclusion;
        this.subpixelCulling = cfg.subpixelCulling;
        this.cacheStaticEntities = cfg.cacheStaticEntities;
        this.entityInstancing = cfg.entityInstancing;
        this.cacheStaticBlockEntities = cfg.cacheStaticBlockEntities;
        this.blockEntityInstancing = cfg.blockEntityInstancing;
        this.batchStaticRegions = cfg.batchStaticRegions;
        this.dedupShadows = cfg.dedupShadows;
        this.fastEntityTransforms = cfg.fastEntityTransforms;
        this.benchStats = cfg.benchStats;
        this.tickCulling = cfg.tickCulling;
        this.frameGovernor = cfg.frameGovernor;
    }

    private static int clamp(double value, int min, int max) {
        return Math.max(min, Math.min(max, (int) Math.round(value)));
    }

    @Override
    protected void init() {
        scrollableWidgets.clear();
        scrollableBaseY.clear();

        int cx = this.width / 2;
        int leftX = cx - 160;
        int midX = cx - 52;
        int rightX = cx + 56;
        int w3 = 104;
        int colW = 156;
        int c1 = cx - 160;
        int c2 = cx + 4;
        int y = TOP_PADDING;

        // Preset row
        addScrollable(Button.builder(Component.literal("Vanilla"), b -> applyPreset(0))
                .bounds(leftX, y, w3, 18)
                .tooltip(tip("Lossless preset: resets all distances to off (vanilla) and disables experimental caching."))
                .build(), y);
        addScrollable(Button.builder(Component.literal("Balanced"), b -> applyPreset(1))
                .bounds(midX, y, w3, 18)
                .tooltip(tip("Enables entity/block caching, instancing, shadow deduplication, and adaptive occlusion."))
                .build(), y);
        addScrollable(Button.builder(Component.literal("Turbo"), b -> applyPreset(2))
                .bounds(rightX, y, w3, 18)
                .tooltip(tip("Turns on caching, instancing, deduplication, and distance limits (trade-off: distant objects pop in)."))
                .build(), y);
        y += 22;

        // Master switch
        addScrollable(Button.builder(enabledLabel(), b -> {
            this.enabled = !this.enabled;
            b.setMessage(enabledLabel());
        }).bounds(c1, y, 320, 18)
                .tooltip(tip("Master switch for all NULL Engine optimizations. Does not modify or delete any world data."))
                .build(), y);
        y += 22;

        // Row 1: Entity dist | Cache entities
        addSlider(c1, y, colW, entityDistance, 0, MAX_ENTITY_DISTANCE, "Entity dist", "m",
                "Hides entities farther than this distance. 0 = off (vanilla). Players & named mobs stay visible.",
                v -> entityDistance = v);
        addToggle(c2, y, colW, "Cache entities", cacheStaticEntities,
                "Caches resting entities on the GPU. Auto-disables when Iris shaders are active.",
                () -> cacheStaticEntities = !cacheStaticEntities, () -> cacheStaticEntities);
        y += 21;

        // Row 2: Nametag dist | Instancing
        addSlider(c1, y, colW, nametagDistance, 0, MAX_NAMETAG_DISTANCE, "Nametag dist", "m",
                "Hides distant nametags while keeping entities visible. 0 = off (vanilla).",
                v -> nametagDistance = v);
        addToggle(c2, y, colW, "Instancing", entityInstancing,
                "Draws identical cached entities in 1 GPU draw call. Requires 'Cache entities' ON.",
                () -> entityInstancing = !entityInstancing, () -> entityInstancing);
        y += 21;

        // Row 3: Shadow dist | Cache blocks
        addSlider(c1, y, colW, shadowDistance, 0, MAX_SHADOW_DISTANCE, "Shadow dist", "m",
                "Skips round entity shadows beyond this distance for extra CPU FPS. 0 = off (vanilla).",
                v -> shadowDistance = v);
        addToggle(c2, y, colW, "Cache blocks", cacheStaticBlockEntities,
                "Caches closed chests and signs (including text) on the GPU. Falls back when opened or edited.",
                () -> cacheStaticBlockEntities = !cacheStaticBlockEntities, () -> cacheStaticBlockEntities);
        y += 21;

        // Row 4: Block-ent dist | Instanced blocks
        addSlider(c1, y, colW, blockEntityDistance, 0, MAX_BLOCK_ENTITY_DISTANCE, "Block-ent dist", "m",
                "Skips distant block entities (beacons exempt). 0 = off (vanilla).",
                v -> blockEntityDistance = v);
        addToggle(c2, y, colW, "Instanced blocks", blockEntityInstancing,
                "Groups identical cached block entities into single GPU draw calls. Requires 'Cache blocks' ON.",
                () -> blockEntityInstancing = !blockEntityInstancing, () -> blockEntityInstancing);
        y += 21;

        // Row 5: Particle dist | Dedup shadows
        addSlider(c1, y, colW, particleDistance, 0, MAX_PARTICLE_DISTANCE, "Particle dist", "m",
                "Skips spawning particles beyond this distance from the camera. 0 = off (vanilla).",
                v -> particleDistance = v);
        addToggle(c2, y, colW, "Dedup shadows", dedupShadows,
                "Draws only 1 shadow when many entities occupy the exact same spot. Big CPU win for stacked entities.",
                () -> dedupShadows = !dedupShadows, () -> dedupShadows);
        y += 21;

        // Row 6: Cache MB | Occlusion (+ EntityCulling warning)
        String occTip = "Skips entities fully hidden behind solid blocks. Keep OFF in open scenes.";
        String occLabel = "Occlusion";
        if (RenderCompat.isEntityCullingLoaded()) {
            occTip = "DISABLED at runtime: EntityCulling is installed, so NULL occlusion/tick culling stay "
                    + "off whatever this toggle says (your saved setting is kept).";
            occLabel = "Occlusion (EntityCulling)";
        }
        addSlider(c1, y, colW, cacheMemoryMb, 4, MAX_CACHE_MB, "Cache MB", "MB",
                "Soft GPU memory limit for cached meshes. Oldest unused meshes are freed automatically.",
                v -> cacheMemoryMb = v);
        addToggle(c2, y, colW, occLabel, occlusion, occTip,
                () -> occlusion = !occlusion, () -> occlusion);
        y += 21;

        // Row 7: Occ ticks | Adaptive occ
        addSlider(c1, y, colW, occlusionCacheTicks, 0, MAX_OCC_TICKS, "Occ ticks", "t",
                "How many game ticks to reuse each entity's occlusion check. 0 = check every frame.",
                v -> occlusionCacheTicks = v);
        addToggle(c2, y, colW, "Adaptive occ", adaptiveOcclusion,
                "Auto-pauses CPU occlusion in open areas when fewer than 5% of rays hit anything.",
                () -> adaptiveOcclusion = !adaptiveOcclusion, () -> adaptiveOcclusion);
        y += 21;

        // Row 8: Anim LOD | Subpixel
        addSlider(c1, y, colW, animLodDistance, 0, MAX_ANIM_LOD, "Anim LOD", "m",
                "Skips sub-tick interpolation on far moving entities to save CPU. 0 = off (vanilla).",
                v -> animLodDistance = v);
        addToggle(c2, y, colW, "Subpixel", subpixelCulling,
                "Skips tiny distant entities smaller than half a pixel on screen. Lossless default at 1080p.",
                () -> subpixelCulling = !subpixelCulling, () -> subpixelCulling);
        y += 21;

        // Row 9: Region batch | Fast text/math
        addToggle(c1, y, colW, "Region batch", batchStaticRegions,
                "Groups resting entities into spatial chunk regions for tracking and batching.",
                () -> batchStaticRegions = !batchStaticRegions, () -> batchStaticRegions);
        addToggle(c2, y, colW, "Fast text/math", fastEntityTransforms,
                "Caches nametag text widths so unchanged labels are not re-measured every frame.",
                () -> fastEntityTransforms = !fastEntityTransforms, () -> fastEntityTransforms);
        y += 21;

        // Row 10: Occ rays budget | Bench stats
        addSlider(c1, y, colW, maxOcclusionRaysPerFrame, 0, MAX_OCC_RAYS, "Occ rays", "/f",
                "Max uncached occlusion raycast tests per frame to stop camera-turn lag spikes. 0 = unlimited.",
                v -> maxOcclusionRaysPerFrame = v);
        addToggle(c2, y, colW, "Bench stats", benchStats,
                "Logs [bench] cull & cache hit/miss counters to latest.log every 10s. Leave OFF for FPS tests.",
                () -> benchStats = !benchStats, () -> benchStats);
        y += 22;

        // Row 11: Tick culling | Frame governor
        addToggle(c1, y, colW, "Tick culling", tickCulling,
                "Opt-in: far entities freeze animation sampling past the Anim LOD distance (positions still move smoothly). Players/bosses/named/glowing exempt. Disabled if EntityCulling is installed.",
                () -> tickCulling = !tickCulling, () -> tickCulling);
        addToggle(c2, y, colW, "Frame governor", frameGovernor,
                "Opt-in: auto-scales LOD distances toward the target frame time (16.7ms). Runtime only; never overwrites saved settings.",
                () -> frameGovernor = !frameGovernor, () -> frameGovernor);
        y += 21;

        int viewHeight = Math.max(40, this.height - TOP_PADDING - BOTTOM_RESERVED);
        int contentHeight = y - TOP_PADDING;
        maxScroll = Math.max(0, contentHeight - viewHeight);
        scrollOffset = clamp(scrollOffset, 0, maxScroll);
        applyScrollPositions();

        // Pinned footer Done button
        this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> saveAndClose())
                .bounds(cx - 100, this.height - 25, 200, 20)
                .tooltip(tip("Saves settings to config/nullengine.json and applies them immediately."))
                .build());
    }

    private void addScrollable(AbstractWidget widget, int baseY) {
        scrollableWidgets.add(widget);
        scrollableBaseY.add(baseY);
        this.addRenderableWidget(widget);
    }

    private void applyScrollPositions() {
        int maxVisibleBottom = this.height - BOTTOM_RESERVED;
        for (int i = 0; i < scrollableWidgets.size(); i++) {
            AbstractWidget w = scrollableWidgets.get(i);
            int targetY = scrollableBaseY.get(i) - scrollOffset;
            w.setY(targetY);
            setWidgetVisible(w, targetY >= TOP_PADDING - 2 && (targetY + w.getHeight()) <= maxVisibleBottom + 2);
        }
    }

    // shortcut: both signatures kept so this one source compiles against
    // 1.20.1 (3-arg) and 1.20.2+ (4-arg); super forwarding goes through a
    // cached MethodHandle (findSpecial) for the era's arity, upgrade to
    // per-era sources (direct super call) if invoking handles ever shows cost.
    private static final java.lang.invoke.MethodHandle SUPER_SCROLL_3 = lookupSuperScroll(3);
    private static final java.lang.invoke.MethodHandle SUPER_SCROLL_4 = lookupSuperScroll(4);

    private static java.lang.invoke.MethodHandle lookupSuperScroll(int params) {
        try {
            java.lang.invoke.MethodType type = params == 3
                    ? java.lang.invoke.MethodType.methodType(boolean.class, double.class, double.class, double.class)
                    : java.lang.invoke.MethodType.methodType(boolean.class, double.class, double.class, double.class, double.class);
            for (java.lang.reflect.Method m : Screen.class.getMethods()) {
                if (m.getName().equals("mouseScrolled") && m.getParameterCount() == params) {
                    return java.lang.invoke.MethodHandles.privateLookupIn(Screen.class, java.lang.invoke.MethodHandles.lookup())
                            .findSpecial(Screen.class, "mouseScrolled", type, Screen.class);
                }
            }
        } catch (Throwable ignored) {
            // no super forwarding on this era
        }
        return null;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return handleScroll(mouseX, mouseY, delta);
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return handleScroll(mouseX, mouseY, scrollY);
    }

    private boolean handleScroll(double mouseX, double mouseY, double delta) {
        if (maxScroll > 0) {
            int next = clamp(scrollOffset - delta * 18.0, 0, maxScroll);
            if (next != scrollOffset) {
                scrollOffset = next;
                applyScrollPositions();
                return true;
            }
        }
        return superMouseScrolled(mouseX, mouseY, delta);
    }

    private boolean superMouseScrolled(double mouseX, double mouseY, double delta) {
        try {
            if (SUPER_SCROLL_3 != null) {
                boolean result = (boolean) SUPER_SCROLL_3.bindTo(this).invokeExact(mouseX, mouseY, delta);
                return result;
            }
            if (SUPER_SCROLL_4 != null) {
                boolean result = (boolean) SUPER_SCROLL_4.bindTo(this).invokeExact(mouseX, mouseY, 0.0, delta);
                return result;
            }
        } catch (Throwable ignored) {
            // fall through: no forwarding
        }
        return false;
    }

    private void applyPreset(int mode) {
        if (mode == 0) {
            // Vanilla / Lossless
            enabled = true;
            entityDistance = 0;
            nametagDistance = 0;
            shadowDistance = 0;
            blockEntityDistance = 0;
            particleDistance = 0;
            occlusion = false;
            adaptiveOcclusion = true;
            subpixelCulling = true;
            cacheStaticEntities = false;
            entityInstancing = false;
            cacheStaticBlockEntities = false;
            blockEntityInstancing = false;
            batchStaticRegions = false;
            dedupShadows = false;
            fastEntityTransforms = false;
            animLodDistance = 0;
            tickCulling = false;
            frameGovernor = false;
            maxOcclusionRaysPerFrame = 128;
        } else if (mode == 1) {
            // Balanced (no distance pop-in)
            enabled = true;
            entityDistance = 0;
            nametagDistance = 0;
            shadowDistance = 0;
            blockEntityDistance = 0;
            particleDistance = 0;
            occlusion = false;
            adaptiveOcclusion = true;
            subpixelCulling = true;
            cacheStaticEntities = true;
            entityInstancing = true;
            cacheStaticBlockEntities = true;
            blockEntityInstancing = true;
            batchStaticRegions = true;
            dedupShadows = true;
            fastEntityTransforms = true;
            animLodDistance = 0;
            tickCulling = false;
            frameGovernor = false;
            maxOcclusionRaysPerFrame = 128;
        } else {
            // Max FPS (distance gates on)
            enabled = true;
            entityDistance = 96;
            nametagDistance = 32;
            shadowDistance = 24;
            blockEntityDistance = 64;
            particleDistance = 48;
            occlusion = !RenderCompat.isEntityCullingLoaded();
            adaptiveOcclusion = true;
            subpixelCulling = true;
            cacheStaticEntities = true;
            entityInstancing = true;
            cacheStaticBlockEntities = true;
            blockEntityInstancing = true;
            batchStaticRegions = true;
            dedupShadows = true;
            fastEntityTransforms = true;
            animLodDistance = 48;
            tickCulling = true;
            frameGovernor = false;
            maxOcclusionRaysPerFrame = 96;
        }
        this.clearWidgets();
        this.init();
    }

    private void saveAndClose() {
        Config cfg = Config.get();
        boolean clearNeeded = cfg.enabled != enabled
                || cfg.occlusion != occlusion
                || cfg.cacheStaticEntities != cacheStaticEntities
                || cfg.cacheStaticBlockEntities != cacheStaticBlockEntities
                || cfg.entityInstancing != entityInstancing
                || cfg.blockEntityInstancing != blockEntityInstancing;
        cfg.enabled = enabled;
        cfg.maxEntityDistance = entityDistance;
        cfg.maxNametagDistance = nametagDistance;
        cfg.maxShadowDistance = shadowDistance;
        cfg.maxBlockEntityDistance = blockEntityDistance;
        cfg.maxParticleDistance = particleDistance;
        cfg.maxCacheMemoryMb = cacheMemoryMb;
        cfg.occlusionCacheTicks = occlusionCacheTicks;
        cfg.maxOcclusionRaysPerFrame = maxOcclusionRaysPerFrame;
        cfg.entityAnimLodDistance = animLodDistance;
        cfg.occlusion = occlusion;
        cfg.adaptiveOcclusion = adaptiveOcclusion;
        cfg.subpixelCulling = subpixelCulling;
        cfg.cacheStaticEntities = cacheStaticEntities;
        cfg.entityInstancing = entityInstancing;
        cfg.cacheStaticBlockEntities = cacheStaticBlockEntities;
        cfg.blockEntityInstancing = blockEntityInstancing;
        cfg.batchStaticRegions = batchStaticRegions;
        cfg.dedupShadows = dedupShadows;
        cfg.fastEntityTransforms = fastEntityTransforms;
        cfg.benchStats = benchStats;
        cfg.tickCulling = tickCulling;
        cfg.frameGovernor = frameGovernor;
        cfg.save();
        if (clearNeeded) {
            NullEngineClient.clearAllCaches();
        }
        if (this.minecraft != null) {
            showScreen(parent);
        }
    }

    private void addToggle(int x, int y, int w, String label, boolean initial, String tipText,
                           Runnable toggle, java.util.function.BooleanSupplier getter) {
        addScrollable(Button.builder(toggleLabel(label, initial), b -> {
            toggle.run();
            b.setMessage(toggleLabel(label, getter.getAsBoolean()));
        }).bounds(x, y, w, 18).tooltip(tip(tipText)).build(), y);
    }

    private void addSlider(int x, int y, int w, int value, int min, int max, String label, String unit,
                           String tipText, java.util.function.IntConsumer setter) {
        RangeSlider slider = new RangeSlider(x, y, w, 18, value, min, max, label, unit) {
            @Override
            void set(int newValue) {
                setter.accept(newValue);
            }
        };
        slider.setTooltip(tip(tipText));
        addScrollable(slider, y);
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
    protected String subtitle() {
        return maxScroll > 0
                ? "Nothing Unnecessary Loaded, Lazily (scroll for more)"
                : "Nothing Unnecessary Loaded, Lazily";
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            showScreen(parent);
        }
    }

    /** Shared min..max slider; 0 means "off" when min is 0. */
    private abstract static class RangeSlider extends AbstractSliderButton {
        private final int min;
        private final int max;
        private final String label;
        private final String unit;

        RangeSlider(int x, int y, int width, int height, int value, int min, int max, String label, String unit) {
            super(x, y, width, height, Component.empty(),
                    max <= min ? 0.0D : (value - min) / (double) (max - min));
            this.min = min;
            this.max = max;
            this.label = label;
            this.unit = unit;
            updateMessage();
        }

        abstract void set(int value);

        private int current() {
            return (int) Math.round(min + this.value * (max - min));
        }

        @Override
        protected void updateMessage() {
            int val = current();
            setMessage(Component.literal((min == 0 && val == 0)
                    ? this.label + ": off"
                    : this.label + ": " + val + this.unit));
        }

        @Override
        protected void applyValue() {
            set(current());
        }
    }
}
