package com.crestlauncher.nullengine;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.cull.AdaptiveOcclusionGate;
import com.crestlauncher.nullengine.cull.AsyncOcclusion;
import com.crestlauncher.nullengine.cull.OcclusionCache;
import com.crestlauncher.nullengine.render.EntityRegionCache;
import com.crestlauncher.nullengine.render.FrameState;
import com.crestlauncher.nullengine.render.InstancedBatchQueue;
import com.crestlauncher.nullengine.render.NametagTextCache;
import com.crestlauncher.nullengine.render.RenderCacheManager;
import com.crestlauncher.nullengine.render.RenderCompat;
import com.crestlauncher.nullengine.render.ShadowDedupCache;
import com.crestlauncher.nullengine.render.StaticEntityRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.server.packs.PackType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * NULL Engine bootstrap.
 *
 * <p>Client-side entity and block-entity rendering optimizations for 1.20.1
 * (Fabric, official Mojang mappings): culling/LOD, AABB occlusion with tick
 * cache, opt-in GPU vertex-buffer caching and instanced batching for static
 * entities/block entities, and automatic cleanup on disconnect/reload.
 */
public final class NullEngineClient implements ClientModInitializer {
    public static final String MOD_ID = "nullengine";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        Config.load();

        // Free all GPU vertex buffers and caches on world leave.
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                client.execute(NullEngineClient::clearAllCaches));

        // Free all GPU vertex buffers and caches on resource-pack reload.
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new CacheCleanupListener());

        if (RenderCompat.isEntityCullingLoaded()) {
            LOGGER.info("EntityCulling detected: NULL occlusion and tick culling are disabled at runtime "
                    + "(config values ignored, saved settings untouched).");
        }
        LOGGER.info("NULL Engine initialised (sodium={}, iris={}, entityculling={}) — Nothing Unnecessary Loaded, Lazily.",
                RenderCompat.isSodiumLoaded(), RenderCompat.isIrisLoaded(), RenderCompat.isEntityCullingLoaded());
    }

    /** Clears all cached GPU buffers, occlusion entries, and text width caches. */
    public static void clearAllCaches() {
        FrameState.reset();
        ShadowDedupCache.clear();
        InstancedBatchQueue.releaseGl();
        StaticEntityRenderer.clearFastCache();
        RenderCacheManager.clearAll();
        EntityRegionCache.clear();
        AdaptiveOcclusionGate.reset();
        AsyncOcclusion.shutdown();
        OcclusionCache.clear();
        NametagTextCache.clear();
    }
}
