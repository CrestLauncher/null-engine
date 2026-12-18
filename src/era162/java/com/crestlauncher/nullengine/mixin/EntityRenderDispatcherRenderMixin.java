package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.render.StaticEntityRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cached-entity render hook for the render-state eras (1.21.2-1.21.8):
 * dispatcher {@code render} takes no partialTick (yaw only). The
 * pre-render-state variant lives in {@code src/era120/java}.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherRenderMixin {

    // Raw return type: EntityRenderer gained a second type parameter in
    // 1.21.2; the erased descriptor is identical on every era.
    @Shadow
    public abstract EntityRenderer getRenderer(Entity entity);

    // shortcut: AnimLOD dropped in this era (no partialTick on this path;
    // it is baked into state extraction), upgrade: hook extractRenderState
    // to snap partialTick for distant entities.
    @Inject(method = "render(Lnet/minecraft/world/entity/Entity;DDDFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void nullengine$renderCachedEntity(E entity, double x, double y, double z,
                                                                  float yaw,
                                                                  PoseStack poseStack,
                                                                  MultiBufferSource bufferSource,
                                                                  int packedLight, CallbackInfo ci) {
        Config cfg = Config.get();
        if (!cfg.enabled || !cfg.cacheStaticEntities) {
            return;
        }
        boolean rendered = StaticEntityRenderer.tryRenderCached(
                entity, yaw, 0.0f, poseStack, x, y, z, bufferSource, packedLight, getRenderer(entity));
        if (rendered) {
            ci.cancel();
        }
    }
}
