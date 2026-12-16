package com.crestlauncher.nullengine.config;

import com.crestlauncher.nullengine.NullEngineClient;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * JSON config at {@code config/nullengine.json}. Loaded once on client init;
 * edit the file and restart to change it. An in-game UI lands in M5.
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
    public double maxEntityDistance = 96.0;

    /** Nametags farther than this from the camera are hidden. {@code <= 0} disables. */
    public double maxNametagDistance = 64.0;

    /**
     * Opt-in raycast occlusion culling. Off by default: it costs a world
     * raycast per entity and can hide things through glass/foliage.
     */
    public boolean occlusion = false;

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