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

    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/decoration/ArmorStand;)Z",
            at = @At("HEAD"), cancellable = true)
    private void nullengine$armorStandNametagDistance(ArmorStand entity,
                                                      CallbackInfoReturnable<Boolean> cir) {
        if (NametagCullHelper.shouldHideNametag(entity)) {
            cir.setReturnValue(false);
        }
    }
}
