package com.crestlauncher.nullengine;

import com.crestlauncher.nullengine.config.Config;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * NULL Engine bootstrap.
 *
 * <p>M0 scaffold: proves the mod loads and the CI build works. The actual
 * entity-rendering optimizations (culling, LOD, allocation, batching) land in
 * later milestones; see {@code docs/ENGINE.md}.
 */
public final class NullEngineClient implements ClientModInitializer {
    public static final String MOD_ID = "nullengine";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        Config.load();
        LOGGER.info("NULL Engine initialised — Nothing Unnecessary Loaded, Lazily.");
    }
}
