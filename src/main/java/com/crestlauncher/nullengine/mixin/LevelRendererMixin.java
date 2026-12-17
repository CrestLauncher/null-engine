package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.render.InstancedBatchQueue;
import com.crestlauncher.nullengine.render.ShadowDedupCache;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Flushes {@link InstancedBatchQueue} after entity and block-entity passes
 * (before translucency when ordinal 1 matches) with a safe final flush at
 * {@link LevelRenderer#renderLevel} {@code RETURN}.
 */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void nullengine$beginFrame(PoseStack poseStack, float partialTick,
                                       long finishNanoTime, boolean renderBlockOutline,
                                       Camera camera, GameRenderer gameRenderer,
                                       LightTexture lightTexture, Matrix4f projectionMatrix,
                                       CallbackInfo ci) {
        ShadowDedupCache.nextFrame();
    }

    @Inject(method = "renderLevel",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endBatch()V",
                    ordinal = 0,
                    shift = At.Shift.AFTER))
    private void nullengine$flushInstancedEntities(PoseStack poseStack, float partialTick,
                                                   long finishNanoTime, boolean renderBlockOutline,
                                                   Camera camera, GameRenderer gameRenderer,
                                                   LightTexture lightTexture, Matrix4f projectionMatrix,
                                                   CallbackInfo ci) {
        InstancedBatchQueue.flush();
    }

    @Inject(method = "renderLevel",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endBatch()V",
                    ordinal = 1,
                    shift = At.Shift.AFTER),
            require = 0)
    private void nullengine$flushInstancedBlockEntities(PoseStack poseStack, float partialTick,
                                                        long finishNanoTime, boolean renderBlockOutline,
                                                        Camera camera, GameRenderer gameRenderer,
                                                        LightTexture lightTexture, Matrix4f projectionMatrix,
                                                        CallbackInfo ci) {
        InstancedBatchQueue.flush();
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void nullengine$safetyFlush(PoseStack poseStack, float partialTick,
                                        long finishNanoTime, boolean renderBlockOutline,
                                        Camera camera, GameRenderer gameRenderer,
                                        LightTexture lightTexture, Matrix4f projectionMatrix,
                                        CallbackInfo ci) {
        InstancedBatchQueue.flush();
    }
}
