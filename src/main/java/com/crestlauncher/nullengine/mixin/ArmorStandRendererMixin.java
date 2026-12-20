package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.cull.NametagCullHelper;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Nametag LOD for {@link ArmorStandRenderer#shouldShowName(ArmorStand)}, which
 * overrides {@code LivingEntityRenderer#shouldShowName} in 1.20.1 Mojang
 * mappings. Named armor stands remain exempt inside {@link NametagCullHelper}.
 */
@Mixin(ArmorStandRenderer.class)
public class ArmorStandRendererMixin {

    // Dual handlers (require = 0): exactly one signature exists per era
    // (1-arg <= 1.21.1, 2-arg with distance >= 1.21.2).
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/decoration/ArmorStand;)Z",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void nullengine$armorStandNametagDistance(ArmorStand entity,
                                                      CallbackInfoReturnable<Boolean> cir) {
        if (NametagCullHelper.shouldHideNametag(entity)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/decoration/ArmorStand;D)Z",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void nullengine$armorStandNametagDistance2(ArmorStand entity, double distance,
                                                       CallbackInfoReturnable<Boolean> cir) {
        if (NametagCullHelper.shouldHideNametag(entity)) {
            cir.setReturnValue(false);
        }
    }
}
