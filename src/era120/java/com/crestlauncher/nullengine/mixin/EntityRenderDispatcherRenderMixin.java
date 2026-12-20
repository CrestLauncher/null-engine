package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.render.FrameState;
import com.crestlauncher.nullengine.render.StaticEntityRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cached-entity render hook for the pre-render-state eras (&lt;= 1.21.1):
 * dispatcher {@code render} still takes the entity + partialTick. The
 * 1.21.2+ variant lives in {@code src/era162/java}.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherRenderMixin {

    @Shadow
    public abstract <T extends Entity> EntityRenderer<? super T> getRenderer(T entity);

    @Shadow
    public abstract <E extends Entity> void render(E entity, double x, double y, double z,
                                                   float yaw, float partialTick,
                                                   PoseStack poseStack,
                                                   MultiBufferSource bufferSource,
                                                   int packedLight);

    @Unique
    private boolean nullengine$inAnimLod;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void nullengine$renderCachedEntity(E entity, double x, double y, double z,
                                                                  float yaw, float partialTick,
                                                                  PoseStack poseStack,
                                                                  MultiBufferSource bufferSource,
                                                                  int packedLight, CallbackInfo ci) {
        Config cfg = Config.get();
        if (!cfg.enabled) {
            return;
        }
        if (!nullengine$inAnimLod && cfg.cacheStaticEntities) {
            boolean rendered = StaticEntityRenderer.tryRenderCached(
                    entity, yaw, partialTick, poseStack, x, y, z, bufferSource, packedLight, getRenderer(entity));
            if (rendered) {
                ci.cancel();
                return;
            }
        }
        // Hooked Anim LOD: skip sub-tick interpolation math for far non-player entities.
        if (cfg.entityAnimLodDistance > 0.0 && !nullengine$inAnimLod && partialTick != 0.0f
                && !(entity instanceof Player) && !entity.hasCustomName()) {
            double camX;
            double camY;
            double camZ;
            double limitSq;
            if (FrameState.isValid()) {
                camX = FrameState.camX();
                camY = FrameState.camY();
                camZ = FrameState.camZ();
                limitSq = FrameState.animLodDistSq();
            } else {
                Minecraft mc = Minecraft.getInstance();
                if (mc.gameRenderer == null || mc.gameRenderer.getMainCamera() == null) {
                    return;
                }
                Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
                camX = cam.x;
                camY = cam.y;
                camZ = cam.z;
                limitSq = cfg.entityAnimLodDistance * cfg.entityAnimLodDistance;
            }
            if (limitSq > 0.0) {
                double dx = entity.getX() - camX;
                double dy = entity.getY() - camY;
                double dz = entity.getZ() - camZ;
                if (dx * dx + dy * dy + dz * dz > limitSq) {
                    nullengine$inAnimLod = true;
                    try {
                        render(entity, x, y, z, yaw, 0.0f, poseStack, bufferSource, packedLight);
                    } finally {
                        nullengine$inAnimLod = false;
                    }
                    ci.cancel();
                }
            }
        }
    }
}
