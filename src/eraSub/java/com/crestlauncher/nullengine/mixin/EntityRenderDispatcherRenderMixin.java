package com.crestlauncher.nullengine.mixin;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Submit-era stub: the cached-entity hook lands with the GpuBuffer port;
 * vanilla {@code dispatcher.submit} always runs on 1.21.9+/26.x.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherRenderMixin {
}
