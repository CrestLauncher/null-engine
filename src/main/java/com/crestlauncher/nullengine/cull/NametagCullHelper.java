package com.crestlauncher.nullengine.cull;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.stats.CullStats;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Shared nametag distance gate called by {@code EntityRendererMixin},
 * {@code LivingEntityRendererMixin}, and {@code ArmorStandRendererMixin} so
 * subclasses that override {@code shouldShowName} without calling
 * {@code super.shouldShowName} are still covered.
 *
 * <p>Allocation-free: components are read directly. Named entities, the local
 * player, and the camera entity are always exempt.
 */
public final class NametagCullHelper {

    private NametagCullHelper() {
    }

    public static boolean shouldHideNametag(Entity entity) {
        Config cfg = Config.get();
        if (!cfg.enabled || cfg.maxNametagDistance <= 0.0) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player || entity == mc.getCameraEntity() || entity.hasCustomName()) {
            return false;
        }
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        double dx = entity.getX() - camera.x;
        double dy = entity.getY() + entity.getBbHeight() * 0.5 - camera.y;
        double dz = entity.getZ() - camera.z;
        if (CullMath.exceedsDistanceSq(dx, dy, dz, cfg.maxNametagDistance)) {
            if (cfg.benchStats) {
                CullStats.nametagCulled();
                CullStats.maybeLog(System.currentTimeMillis());
            }
            return true;
        }
        return false;
    }
}
