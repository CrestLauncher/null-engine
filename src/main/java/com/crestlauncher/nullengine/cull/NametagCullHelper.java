package com.crestlauncher.nullengine.cull;

import com.crestlauncher.nullengine.render.GameCompat;
import com.crestlauncher.nullengine.render.CameraCompat;
import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.render.FrameState;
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
 * <p>Allocation-free: reads cached camera position and squared distance limit
 * from {@link FrameState}. Named entities, the local player, and the camera
 * entity are always exempt.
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
        double camX;
        double camY;
        double camZ;
        double limitSq;
        if (FrameState.isValid()) {
            camX = FrameState.camX();
            camY = FrameState.camY();
            camZ = FrameState.camZ();
            limitSq = FrameState.maxNametagDistSq();
        } else {
            Vec3 camera = CameraCompat.position(GameCompat.mainCamera(mc));
            camX = camera.x;
            camY = camera.y;
            camZ = camera.z;
            limitSq = cfg.maxNametagDistance * cfg.maxNametagDistance;
        }
        if (limitSq <= 0.0) {
            return false;
        }
        double dx = entity.getX() - camX;
        double dy = entity.getY() + entity.getBbHeight() * 0.5 - camY;
        double dz = entity.getZ() - camZ;
        if (dx * dx + dy * dy + dz * dz > limitSq) {
            if (cfg.benchStats) {
                CullStats.nametagCulled();
                CullStats.maybeLog(System.currentTimeMillis());
            }
            return true;
        }
        return false;
    }
}
