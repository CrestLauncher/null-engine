package com.crestlauncher.nullengine;

import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

/** Clears all caches on resource reload. Minecraft 1.21.11+ (ResourceLocation became Identifier). */
public final class CacheCleanupListener implements SimpleSynchronousResourceReloadListener {
    private final Identifier id = Identifier.tryParse(NullEngineClient.MOD_ID + ":cache_cleanup");

    @Override
    public Identifier getFabricId() {
        return id;
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        NullEngineClient.clearAllCaches();
    }
}
