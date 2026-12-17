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
 * <p>Defaults are <b>lossless</b>: every distance is {@code 0} (vanilla) and
 * occlusion is off, so a stock install changes no pixels — it only adds the
 * always-on subpixel cull, which drops entities projecting below
 * {@link #subpixelThresholdPx} pixels. Set a distance above zero to opt into
 * that (lossy) LOD tier.
 */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Config instance = new Config();

    /** Master switch for every NULL Engine optimization. */
    public boolean enabled = true;

    /**
     * Entities farther than this from the camera (in blocks) are not rendered.
     * {@code <= 0} disables distance culling and restores vanilla behaviour.
     */
    public double maxEntityDistance = 0.0;

    /** Nametags farther than this from the camera are hidden. {@code <= 0} disables. */
    public double maxNametagDistance = 0.0;

    /**
     * Opt-in occlusion culling against opaque full blocks only (glass and
     * fancy-mode leaves never occlude). Off by default: it runs a voxel ray
     * per sampled entity point on the render thread.
     */
    public boolean occlusion = false;

    /** Entity blob shadows beyond this distance are skipped. {@code <= 0} disables. */
    public double maxShadowDistance = 0.0;

    /** Block entities farther than this are not rendered. {@code <= 0} disables. */
    public double maxBlockEntityDistance = 0.0;

    /**
     * Drop entities whose projected height is below
     * {@link #subpixelThresholdPx} screen pixels (and at least 16 blocks away,
     * so near-field entities are never touched). On by default.
     */
    public boolean subpixelCulling = true;

    /** Projected-height threshold, in framebuffer pixels, for subpixel culling. */
    public double subpixelThresholdPx = 0.5;

    /**
     * Count cull decisions and log a summary every 10 seconds while rendering.
     * For benchmarking (see docs/BENCHMARKS.md); off by default.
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
                    instance = parsed;
                }
            }
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(instance));
            NullEngineClient.LOGGER.info(
                    "Config loaded (enabled={}, maxEntityDistance={})",
                    instance.enabled, instance.maxEntityDistance);
        } catch (IOException | RuntimeException e) {
            NullEngineClient.LOGGER.warn("Could not read/write config; using defaults", e);
        }
    }

    /** Persist the current values to {@code config/nullengine.json}. */
    public void save() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("nullengine.json");
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(this));
            NullEngineClient.LOGGER.info(
                    "Config saved (enabled={}, maxEntityDistance={})",
                    enabled, maxEntityDistance);
        } catch (IOException e) {
            NullEngineClient.LOGGER.warn("Could not save config", e);
        }
    }
}
