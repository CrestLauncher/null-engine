package com.crestlauncher.nullengine.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;

/**
 * Pre-1.19.3 stub: static entity GPU caching requires JOML; vanilla entity
 * rendering runs here while all culling, subpixel, occlusion, shadow, nametag,
 * particle, and Anim LOD optimizations remain active.
 */
public final class StaticEntityRenderer {
    private StaticEntityRenderer() {
    }

    public static void clearFastCache() {
    }

    @SuppressWarnings("rawtypes")
    public static boolean tryRenderCached(Entity entity, float yaw, float partialTick,
                                          PoseStack poseStack, double x, double y, double z,
                                          MultiBufferSource bufferSource, int packedLight,
                                          EntityRenderer renderer) {
        return false;
    }
}
