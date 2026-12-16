package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * M1: distance culling.
 *
 * <p>Vanilla only rejects entities outside the view frustum. This gate also
 * rejects entities farther than a configurable distance, before the renderer
 * does any work for them — skipping the entity model, its nametag and its
 * shadow in one place.
 *
 * <p>Behind-camera rejection is intentionally not duplicated here: the frustum
 * already excludes anything behind the near plane.
 */
@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void nullengine$distanceCull(Entity entity, Frustum frustum,
                                         double camX, double camY, double camZ,
                                         CallbackInfoReturnable<Boolean> cir) {
        Config cfg = Config.get();
        if (!cfg.enabled || cfg.maxEntityDistance <= 0.0D) {
            return;
        }

        // Never hide the player or whatever the camera is attached to
        // (third person, spectator, riding a mob, …).
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player || entity == mc.getCameraEntity()) {
            return;
        }

        double max = cfg.maxEntityDistance;
        if (entity.distanceToSqr(camX, camY, camZ) > max * max) {
            cir.setReturnValue(false);
        }
    }
}