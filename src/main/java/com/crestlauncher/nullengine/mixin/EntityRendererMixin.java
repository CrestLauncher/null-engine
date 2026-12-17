package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.cull.CullMath;
import com.crestlauncher.nullengine.stats.CullStats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Nametag LOD: drop labels beyond a configurable distance. The entity itself
 * keeps rendering; only the label is skipped. Allocation-free: components
 * are read directly instead of via {@code Vec3}-allocating accessors.
 * Named entities are exempt — their tag is the point of the name.
 */
@Mixin(EntityRenderer.class)
public class EntityRendererMixin {

    @Inject(method = "shouldShowName", at = @At("HEAD"), cancellable = true)
    private void nullengine$nametagDistance(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        Config cfg = Config.get();
        if (!cfg.enabled || cfg.maxNametagDistance <= 0.0) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player || entity == mc.getCameraEntity() || entity.hasCustomName()) {
            return;
        }
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        double dx = entity.getX() - camera.x;
        double dy = entity.getY() + entity.getBbHeight() * 0.5 - camera.y;
        double dz = entity.getZ() - camera.z;
        if (CullMath.exceedsDistanceSq(dx, dy, dz, cfg.maxNametagDistance)) {
            if (cfg.benchStats) {
                CullStats.nametagCulled();
            }
            cir.setReturnValue(false);
        }
    }
}
