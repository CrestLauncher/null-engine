package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.cull.NametagCullHelper;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Nametag LOD for {@link LivingEntityRenderer#shouldShowName(LivingEntity)}.
 *
 * <p>{@code LivingEntityRenderer} overrides {@code shouldShowName} directly
 * without calling {@code super.shouldShowName}, so covering only
 * {@code EntityRenderer} missed players and mobs. {@code PlayerRenderer}
 * inherits this method in 1.20.1 Mojang mappings.
 */
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {

    // Dual handlers (require = 0): exactly one signature exists per era
    // (1-arg <= 1.21.1, 2-arg with distance >= 1.21.2).
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void nullengine$livingNametagDistance(LivingEntity entity,
                                                  CallbackInfoReturnable<Boolean> cir) {
        if (NametagCullHelper.shouldHideNametag(entity)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void nullengine$livingNametagDistance2(LivingEntity entity, double distance,
                                                   CallbackInfoReturnable<Boolean> cir) {
        if (NametagCullHelper.shouldHideNametag(entity)) {
            cir.setReturnValue(false);
        }
    }
}
