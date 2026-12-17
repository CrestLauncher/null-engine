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
 * Flushes {@link InstancedBatchQueue} at the end of
 * {@link LevelRenderer#renderLevel} so queued shared-VBO resting entities draw
 * before post-world passes.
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

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void nullengine$safetyFlush(PoseStack poseStack, float partialTick,
                                        long finishNanoTime, boolean renderBlockOutline,
                                        Camera camera, GameRenderer gameRenderer,
                                        LightTexture lightTexture, Matrix4f projectionMatrix,
                                        CallbackInfo ci) {
        InstancedBatchQueue.flush();
    }
}
