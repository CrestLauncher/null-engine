package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The single gate vanilla uses before an entity is rendered.
 *
 * <p>M1: distance culling — reject entities farther than a configurable
 * distance before any renderer work happens (skips model, nametag and shadow).
 *
 * <p>M4: optional occlusion culling — raycast from the camera to the entity
 * and reject it when a solid block is in the way. Off by default.
 *
 * <p>The whole path is allocation-free in the common case (no new objects
 * unless occlusion is enabled); that is M3's goal.
 */
@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void nullengine$cull(Entity entity, Frustum frustum,
                                 double camX, double camY, double camZ,
                                 CallbackInfoReturnable<Boolean> cir) {
        Config cfg = Config.get();
        if (!cfg.enabled) {
            return;
        }

        // Never hide the player or whatever the camera is attached to
        // (third person, spectator, riding a mob, …).
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player || entity == mc.getCameraEntity()) {
            return;
        }

        if (cfg.maxEntityDistance > 0.0D) {
            double max = cfg.maxEntityDistance;
            if (entity.distanceToSqr(camX, camY, camZ) > max * max) {
                cir.setReturnValue(false);
                return;
            }
        }

        if (cfg.occlusion && mc.level != null) {
            Vec3 from = mc.gameRenderer.getMainCamera().getPosition();
            Vec3 to = entity.getBoundingBox().getCenter();
            // Cheap close-range skip: don't raycast what is basically in front.
            if (from.distanceToSqr(to) > 144.0D) {
                HitResult hit = mc.level.clip(new ClipContext(
                        from, to,
                        ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,
                        entity));
                if (hit.getType() == HitResult.Type.BLOCK) {
                    cir.setReturnValue(false);
                }
            }
        }
    }
}