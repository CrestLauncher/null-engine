package com.crestlauncher.nullengine;

import com.crestlauncher.nullengine.config.Config;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * NULL Engine bootstrap.
 *
 * <p>Entity-rendering culling for 1.20.1: distance/subpixel/occlusion gates
 * at vanilla's render choke points, with lossless defaults. See
 * {@code docs/ENGINE.md} for the roadmap and {@code docs/BENCHMARKS.md} for
 * how gains are measured.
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
