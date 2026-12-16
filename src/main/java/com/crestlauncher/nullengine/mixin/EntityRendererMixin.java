package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * M2 (LOD): drop nametags beyond a configurable distance. The entity itself
 * keeps rendering; only the label is skipped, which removes text layout and
 * draw work for distant mobs/players/items.
 */
@Mixin(EntityRenderer.class)
public class EntityRendererMixin {

    @Inject(method = "shouldShowName", at = @At("HEAD"), cancellable = true)
    private void nullengine$nametagDistance(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        Config cfg = Config.get();
        if (!cfg.enabled || cfg.maxNametagDistance <= 0.0D) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player || entity == mc.getCameraEntity()) {
            return;
        }

        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        double max = cfg.maxNametagDistance;
        if (entity.position().distanceToSqr(camera) > max * max) {
            cir.setReturnValue(false);
        }
    }
}