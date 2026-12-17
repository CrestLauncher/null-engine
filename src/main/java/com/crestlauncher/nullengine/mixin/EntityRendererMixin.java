package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.cull.NametagCullHelper;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Nametag LOD for base {@link EntityRenderer#shouldShowName(Entity)}
 * (non-living entities such as item frames). Subclasses that override
 * {@code shouldShowName} are covered by {@link LivingEntityRendererMixin}
 * and {@link ArmorStandRendererMixin}.
 */
@Mixin(EntityRenderer.class)
public class EntityRendererMixin {

    @Inject(method = "shouldShowName", at = @At("HEAD"), cancellable = true)
    private void nullengine$nametagDistance(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (NametagCullHelper.shouldHideNametag(entity)) {
            cir.setReturnValue(false);
        }
    }
}
