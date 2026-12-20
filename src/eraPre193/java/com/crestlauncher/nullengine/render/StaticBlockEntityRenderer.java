package com.crestlauncher.nullengine.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Pre-1.19.3 stub: avoids {@code HangingSignRenderer} (1.20+) and
 * {@code org.joml.Matrix4f} (1.19.3+). Block-entity distance culling remains
 * active via {@code BlockEntityRenderDispatcherMixin}.
 */
public final class StaticBlockEntityRenderer {
    private StaticBlockEntityRenderer() {
    }

    @SuppressWarnings("rawtypes")
    public static boolean tryRenderCached(BlockEntity blockEntity, float partialTick,
                                          PoseStack poseStack, MultiBufferSource bufferSource,
                                          BlockEntityRenderer renderer) {
        return false;
    }
}
