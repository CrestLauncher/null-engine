package com.crestlauncher.nullengine.config;

import com.crestlauncher.nullengine.NullEngineClient;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * JSON config at {@code config/nullengine.json}. Loaded once on client init.
 * The in-game ModMenu screen writes through here and applies live.
 *
 * <p>Defaults are <b>lossless</b>: every distance is {@code 0} (vanilla),
 * occlusion is off, and experimental cached/fast-path renderers default to
 * {@code false} until verified in-game, so a stock install matches vanilla
 * pixel-for-pixel at 1080p/70&deg; FOV (subpixel culling predicts 0 culls at
 * 1080p/70&deg; — see {@code docs/BENCHMARKS.md} &sect;2.5).
 */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile Config instance = new Config();

    /** Master switch for every NULL Engine optimization. */
    public boolean enabled = true;

    // --- Phase 1: Culling & LOD ---

    /**
     * Entities farther than this from the camera (in blocks) are not rendered.
     * {@code <= 0} disables distance culling and restores vanilla behaviour.
     */
    public double maxEntityDistance = 0.0;

    /** Nametags farther than this from the camera are hidden. {@code <= 0} disables. */
    public double maxNametagDistance = 0.0;

    /**
     * Opt-in occlusion culling against opaque full blocks only ({@code canOcclude}
     * plus {@code isCollisionShapeFullBlock}; glass and fancy-mode leaves never
     * occlude). Samples AABB center, corners, and horizontal edge midpoints,
     * short-circuiting on first visible sample.
     */
    public boolean occlusion = false;

    /** Number of game ticks to cache per-entity occlusion results (0 disables cache). */
    public int occlusionCacheTicks = 4;

    /**
     * Maximum uncached occlusion raycast tests performed per rendered frame.
     * Prevents CPU frame spikes when turning rapidly in dense scenes.
     * {@code <= 0} disables the per-frame cap.
     */
    public int maxOcclusionRaysPerFrame = 128;

    /** Automatically pause CPU occlusion raycasts when hit rate drops below 5% in open scenes. */
    public boolean adaptiveOcclusion = true;

    /**
     * Async occlusion (used only while {@link #occlusion} is on and
     * EntityCulling is absent): the render thread snapshots block data along
     * each candidate ray, a worker thread raycasts the snapshot, and the
     * entity stays visible until a result lands. Off uses the synchronous
     * main-thread raycast.
     */
    public boolean asyncOcclusion = true;

    /** Entity blob shadows beyond this distance are skipped. {@code <= 0} disables. */
    public double maxShadowDistance = 0.0;

    /** Skip duplicate blob shadows stacked at the exact same quantized XYZ & radius. */
    public boolean dedupShadows = false;

    /** Block entities farther than this are not rendered. {@code <= 0} disables. */
    public double maxBlockEntityDistance = 0.0;

    /** Particles farther than this from the camera are not spawned. {@code <= 0} disables. */
    public double maxParticleDistance = 0.0;

    /**
     * Drop entities whose projected height is below
     * {@link #subpixelThresholdPx} screen pixels (and at least 16 blocks away,
     * so near-field entities are never touched). On by default.
     */
    public boolean subpixelCulling = true;

    /** Projected-height threshold, in framebuffer pixels, for subpixel culling. */
    public double subpixelThresholdPx = 0.5;

    // --- Phase 2: Cached GPU Rendering & Instancing ---

    /**
     * Cache geometry of resting entities (armor stands, item frames) in GPU
     * vertex buffers. Invalidates on any change to pose, equipment, texture,
     * light, or visibility. Automatically disabled while an Iris shader pack
     * is active. Off by default until in-game visual parity is confirmed.
     */
    public boolean cacheStaticEntities = false;

    /**
     * Reuse a single shared GPU vertex buffer across identical resting entities
     * (mesh instancing/batching). Requires {@link #cacheStaticEntities}.
     */
    public boolean entityInstancing = false;

    /**
     * Cache geometry of static block entities (chests when closed, signs
     * including their text) in GPU vertex buffers. Automatically disabled
     * while an Iris shader pack is active. Off by default until verified.
     */
    public boolean cacheStaticBlockEntities = false;

    /** Route identical cached block entities through the single-draw-call instanced queue. */
    public boolean blockEntityInstancing = false;

    /** Group resting entities into spatial chunk regions for tracking/batching. */
    public boolean batchStaticRegions = false;

    /**
     * Soft cap (in MiB) for all cached GPU vertex buffers combined. When
     * exceeded, least-recently-used buffers are closed and freed.
     */
    public int maxCacheMemoryMb = 64;

    // --- Phase 3: Moving Entity CPU Fast Path ---

    /**
     * Opt-in CPU-side fast paths for moving entities (nametag text width and
     * formatted sequence caching; avoids redundant per-frame measurement).
     * Keep off unless profiling shows a win on the target hardware/modpack.
     */
    public boolean fastEntityTransforms = false;

    /** Distance (blocks) beyond which moving entities snap sub-tick interpolation (0 = off / vanilla). */
    public double entityAnimLodDistance = 0.0;

    /**
     * Opt-in tick/animation culling: beyond {@link #tickCullingDistance}
     * (or {@link #entityAnimLodDistance} when that is 0) eligible far
     * entities render with frozen sub-tick animation sampling. Entity
     * ticks themselves are never skipped, so positions cannot desync.
     * Players, vehicles, passengers, projectiles, bosses, named and
     * glowing entities are always exempt, as are {@link #lodWhitelist}
     * types. Suppressed at runtime while EntityCulling is loaded.
     */
    public boolean tickCulling = false;

    /** Distance (blocks) for tick/animation culling; 0 falls back to {@link #entityAnimLodDistance}. */
    public double tickCullingDistance = 0.0;

    /**
     * Per-type LOD distances in blocks, keyed by type id
     * ({@code "minecraft:zombie"}): overrides the global entity distance
     * and the anim/tick LOD distance for that type. Example:
     * {@code {"minecraft:zombie": 32.0, "minecraft:armor_stand": 16.0}}.
     */
    public java.util.Map<String, Double> lodDistances = new java.util.HashMap<>();

    /** Type ids exempt from tick/animation LOD and per-type overrides (global distance cull still applies). */
    public java.util.List<String> lodWhitelist = new java.util.ArrayList<>();

    /**
     * Opt-in frame-time governor: scales LOD distances at runtime toward
     * {@link #governorTargetMs} (smoothed, hysteresis-banded, clamped).
     * Runtime-only — it never writes these saved values back to disk.
     */
    public boolean frameGovernor = false;

    /** Target frame time (ms) for the governor; clamped to a sane range on load. */
    public double governorTargetMs = 16.7;

    // --- Diagnostics ---

    /**
     * Count cull and cache decisions and log a summary every 10 seconds while
     * rendering. For benchmarking (see docs/BENCHMARKS.md); off by default.
     */
    public boolean benchStats = false;

    private Config() {
    }

    public static Config get() {
        return instance;
    }

    public static void load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("nullengine.json");
        try {
            if (Files.exists(path)) {
                Config parsed = GSON.fromJson(Files.readString(path), Config.class);
                if (parsed != null) {
                    parsed.sanitize();
                    instance = parsed;
                }
            }
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(instance));
            NullEngineClient.LOGGER.info(
                    "Config loaded (enabled={}, maxEntityDistance={}, maxParticleDistance={}, cacheStaticEntities={}, cacheStaticBlockEntities={})",
                    instance.enabled, instance.maxEntityDistance, instance.maxParticleDistance,
                    instance.cacheStaticEntities, instance.cacheStaticBlockEntities);
        } catch (IOException | RuntimeException e) {
            NullEngineClient.LOGGER.warn("Could not read/write config; using defaults", e);
        }
    }

    private void sanitize() {
        if (occlusionCacheTicks < 0) {
            occlusionCacheTicks = 0;
        }
        if (maxOcclusionRaysPerFrame < 0) {
            maxOcclusionRaysPerFrame = 0;
        }
        if (maxCacheMemoryMb < 4) {
            maxCacheMemoryMb = 4;
        }
        maxEntityDistance = cleanNonNegative(maxEntityDistance);
        maxNametagDistance = cleanNonNegative(maxNametagDistance);
        maxShadowDistance = cleanNonNegative(maxShadowDistance);
        maxBlockEntityDistance = cleanNonNegative(maxBlockEntityDistance);
        maxParticleDistance = cleanNonNegative(maxParticleDistance);
        entityAnimLodDistance = cleanNonNegative(entityAnimLodDistance);
        tickCullingDistance = cleanNonNegative(tickCullingDistance);
        subpixelThresholdPx = cleanNonNegative(subpixelThresholdPx);
        if (lodDistances == null) {
            lodDistances = new java.util.HashMap<>();
        } else {
            lodDistances.entrySet().removeIf(e -> e.getKey() == null
                    || e.getValue() == null || !Double.isFinite(e.getValue()) || e.getValue() < 0.0);
        }
        if (lodWhitelist == null) {
            lodWhitelist = new java.util.ArrayList<>();
        } else {
            lodWhitelist.removeIf(s -> s == null || s.isBlank());
        }
        if (!Double.isFinite(governorTargetMs) || governorTargetMs <= 0.0) {
            governorTargetMs = 16.7;
        } else {
            governorTargetMs = Math.max(4.0, Math.min(100.0, governorTargetMs));
        }
    }

    private static double cleanNonNegative(double value) {
        return (!Double.isFinite(value) || value < 0.0) ? 0.0 : value;
    }

    /** Persist the current values to {@code config/nullengine.json}. */
    public void save() {
        sanitize();
        Path path = FabricLoader.getInstance().getConfigDir().resolve("nullengine.json");
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(this));
            NullEngineClient.LOGGER.info(
                    "Config saved (enabled={}, maxEntityDistance={}, maxParticleDistance={}, cacheStaticEntities={}, cacheStaticBlockEntities={})",
                    enabled, maxEntityDistance, maxParticleDistance,
                    cacheStaticEntities, cacheStaticBlockEntities);
        } catch (IOException e) {
            NullEngineClient.LOGGER.warn("Could not save config", e);
        }
    }
}
