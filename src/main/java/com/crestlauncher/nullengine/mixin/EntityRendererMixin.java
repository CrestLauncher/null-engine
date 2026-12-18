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

    // Dual handlers (require = 0): exactly one signature exists per era
    // (1-arg <= 1.21.1, 2-arg with distance >= 1.21.2).
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void nullengine$nametagDistance(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (NametagCullHelper.shouldHideNametag(entity)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/Entity;D)Z",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void nullengine$nametagDistance2(Entity entity, double distance,
                                             CallbackInfoReturnable<Boolean> cir) {
        if (NametagCullHelper.shouldHideNametag(entity)) {
            cir.setReturnValue(false);
        }
    }
}
