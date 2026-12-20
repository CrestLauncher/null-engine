package com.crestlauncher.nullengine.mixin;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Submit-era stub: shadows are submitted inside the entity submit path
 * (no dispatcher {@code renderShadow} hook exists on 1.21.9+/26.x), so
 * the shadow distance/dedup gates (both opt-in, default off) are
 * unavailable on this era. Upgrade: hook the submit-era shadow path.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherShadowMixin {
}
