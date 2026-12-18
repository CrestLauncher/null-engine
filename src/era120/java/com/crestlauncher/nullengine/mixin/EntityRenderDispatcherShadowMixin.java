package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.cull.CullMath;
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
        if (cfg.dedupShadows && ShadowDedupCache.isDuplicate(entity.getX(), entity.getY(), entity.getZ(), radius)) {
            if (cfg.benchStats) {
                CullStats.shadowCulled();
            }
            ci.cancel();
            return;
        }
        if (cfg.maxShadowDistance <= 0.0) {
            return;
        }
        Vec3 camPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double dx = entity.getX() - camPos.x;
        double dy = entity.getY() + entity.getBbHeight() * 0.5 - camPos.y;
        double dz = entity.getZ() - camPos.z;
        if (CullMath.exceedsDistanceSq(dx, dy, dz, cfg.maxShadowDistance)) {
            if (cfg.benchStats) {
                CullStats.shadowCulled();
            }
            ci.cancel();
        }
    }
}
