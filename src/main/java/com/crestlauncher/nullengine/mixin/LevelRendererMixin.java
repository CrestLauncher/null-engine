package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.render.FrameState;
import com.crestlauncher.nullengine.render.InstancedBatchQueue;
import com.crestlauncher.nullengine.render.ShadowDedupCache;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Refreshes {@link FrameState} and {@link ShadowDedupCache} at frame start,
 * then flushes {@link InstancedBatchQueue} after entity and block-entity passes
 * with a safe final flush at {@link LevelRenderer#renderLevel} {@code RETURN}.
 *
 * <p>Handlers capture no target args so this compiles across
 * {@code renderLevel} signature changes (1.21.2+); the {@code endBatch}
 * flush points are best-effort ({@code require = 0}) with the RETURN flush
 * as the guarantee.
 */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void nullengine$beginFrame(CallbackInfo ci) {
        FrameState.beginFrame();
        ShadowDedupCache.nextFrame();
    }

    @Inject(method = "renderLevel",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endBatch()V",
                    ordinal = 0,
                    shift = At.Shift.AFTER),
            require = 0)
    private void nullengine$flushInstancedEntities(CallbackInfo ci) {
        InstancedBatchQueue.flush();
    }

    @Inject(method = "renderLevel",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endBatch()V",
                    ordinal = 1,
                    shift = At.Shift.AFTER),
            require = 0)
    private void nullengine$flushInstancedBlockEntities(CallbackInfo ci) {
        InstancedBatchQueue.flush();
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void nullengine$safetyFlush(CallbackInfo ci) {
        InstancedBatchQueue.flush();
    }
}
