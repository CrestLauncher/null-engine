package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.render.ShadowDedupCache;
import com.crestlauncher.nullengine.stats.CullStats;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.level.LevelReader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shadow distance/dedup gate for the render-state era (1.21.2-1.21.4):
 * {@code renderShadow} takes the extracted {@link EntityRenderState}
 * (whose {@code distanceToCameraSq} replaces manual camera math). The
 * pre-render-state variant lives in {@code src/era120/java}.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherShadowMixin {

    @Inject(method = "renderShadow", at = @At("HEAD"), cancellable = true)
    private static void nullengine$shadow(PoseStack poseStack, MultiBufferSource bufferSource,
                                          EntityRenderState state, float opacity, float tickDelta,
                                          LevelReader level, float radius, CallbackInfo ci) {
        Config cfg = Config.get();
        if (!cfg.enabled) {
            return;
        }
        if (cfg.dedupShadows && ShadowDedupCache.isDuplicate(state.x, state.y, state.z, radius)) {
            if (cfg.benchStats) {
                CullStats.shadowCulled();
            }
            ci.cancel();
            return;
        }
        if (cfg.maxShadowDistance <= 0.0) {
            return;
        }
        if (state.distanceToCameraSq > cfg.maxShadowDistance * cfg.maxShadowDistance) {
            if (cfg.benchStats) {
                CullStats.shadowCulled();
            }
            ci.cancel();
        }
    }
}
