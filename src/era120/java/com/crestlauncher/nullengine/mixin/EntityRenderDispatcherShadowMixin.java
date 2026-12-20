package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.render.FrameState;
import com.crestlauncher.nullengine.render.ShadowDedupCache;
import com.crestlauncher.nullengine.stats.CullStats;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shadow distance/dedup gate for the pre-render-state eras (<= 1.21.1):
 * {@code renderShadow} still takes the entity directly. The 1.21.2+
 * variant lives in {@code src/era162/java}.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherShadowMixin {

    @Inject(method = "renderShadow", at = @At("HEAD"), cancellable = true)
    private static void nullengine$shadow(PoseStack poseStack, MultiBufferSource bufferSource,
                                          Entity entity, float opacity, float tickDelta,
                                          LevelReader level, float radius, CallbackInfo ci) {
        Config cfg = Config.get();
        if (!cfg.enabled) {
            return;
        }
        // Check cheaper distance gate FIRST so culled shadows never pollute ShadowDedupCache.
        if (cfg.maxShadowDistance > 0.0) {
            double camX;
            double camY;
            double camZ;
            double limitSq;
            if (FrameState.isValid()) {
                camX = FrameState.camX();
                camY = FrameState.camY();
                camZ = FrameState.camZ();
                limitSq = FrameState.maxShadowDistSq();
            } else {
                Vec3 camPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
                camX = camPos.x;
                camY = camPos.y;
                camZ = camPos.z;
                limitSq = cfg.maxShadowDistance * cfg.maxShadowDistance;
            }
            double dx = entity.getX() - camX;
            double dy = entity.getY() + entity.getBbHeight() * 0.5 - camY;
            double dz = entity.getZ() - camZ;
            if (limitSq > 0.0 && dx * dx + dy * dy + dz * dz > limitSq) {
                if (cfg.benchStats) {
                    CullStats.shadowCulled();
                }
                ci.cancel();
                return;
            }
        }
        if (cfg.dedupShadows && ShadowDedupCache.isDuplicate(entity.getX(), entity.getY(), entity.getZ(), radius)) {
            if (cfg.benchStats) {
                CullStats.shadowCulled();
            }
            ci.cancel();
        }
    }
}
