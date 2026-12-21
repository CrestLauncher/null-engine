package com.crestlauncher.nullengine;

import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** Clears all caches on resource reload. Minecraft before 1.21.11 (ResourceLocation). */
public final class CacheCleanupListener implements SimpleSynchronousResourceReloadListener {
    private final ResourceLocation id = ResourceLocation.tryParse(NullEngineClient.MOD_ID + ":cache_cleanup");

    @Override
    public ResourceLocation getFabricId() {
        return id;
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        NullEngineClient.clearAllCaches();
    }
}
