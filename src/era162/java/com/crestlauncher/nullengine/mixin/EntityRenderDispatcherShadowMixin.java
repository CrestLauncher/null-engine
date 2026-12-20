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
 * Shadow distance/dedup gate for the render-state eras (1.21.2-1.21.8):
 * {@code renderShadow} takes the extracted {@link EntityRenderState}
 * (whose {@code distanceToCameraSq} replaces manual camera math) and
 * dropped its {@code tickDelta} parameter in 1.21.5 — dual handlers,
 * exactly one applies per version. The pre-render-state variant lives
 * in {@code src/era120/java}.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherShadowMixin {

    @Inject(method = "renderShadow(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FFLnet/minecraft/world/level/LevelReader;F)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void nullengine$shadow7(PoseStack poseStack, MultiBufferSource bufferSource,
                                           EntityRenderState state, float opacity, float tickDelta,
                                           LevelReader level, float radius, CallbackInfo ci) {
        if (nullengine$shouldCancel(state, radius)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderShadow(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FLnet/minecraft/world/level/LevelReader;F)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void nullengine$shadow6(PoseStack poseStack, MultiBufferSource bufferSource,
                                           EntityRenderState state, float opacity,
                                           LevelReader level, float radius, CallbackInfo ci) {
        if (nullengine$shouldCancel(state, radius)) {
            ci.cancel();
        }
    }

    private static boolean nullengine$shouldCancel(EntityRenderState state, float radius) {
        Config cfg = Config.get();
        if (!cfg.enabled) {
            return false;
        }
        // Check cheaper distance gate FIRST so culled shadows never pollute ShadowDedupCache.
        if (cfg.maxShadowDistance > 0.0
                && state.distanceToCameraSq > cfg.maxShadowDistance * cfg.maxShadowDistance) {
            if (cfg.benchStats) {
                CullStats.shadowCulled();
            }
            return true;
        }
        if (cfg.dedupShadows && ShadowDedupCache.isDuplicate(state.x, state.y, state.z, radius)) {
            if (cfg.benchStats) {
                CullStats.shadowCulled();
            }
            return true;
        }
        return false;
    }
}
