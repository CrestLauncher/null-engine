package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.render.GameCompat;
import com.crestlauncher.nullengine.render.CameraCompat;
import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.cull.AdaptiveOcclusionGate;
import com.crestlauncher.nullengine.cull.CullMath;
import com.crestlauncher.nullengine.cull.EntityLod;
import com.crestlauncher.nullengine.cull.OcclusionCache;
import com.crestlauncher.nullengine.render.FrameState;
import com.crestlauncher.nullengine.render.RenderCompat;
import com.crestlauncher.nullengine.render.VersionCompat;
import com.crestlauncher.nullengine.stats.CullStats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Post-frustum culling gate on {@link EntityRenderDispatcher#shouldRender}.
 *
 * <p>Injects at {@code RETURN} so entities already rejected by vanilla's
 * frustum/distance check incur zero NULL Engine work (preventing wasted
 * occlusion raycasts and keeping {@code AdaptiveOcclusionGate} accurate).
 *
 * <p>Layers, cheapest first (common path allocates nothing):
 * <ol>
 *   <li>distance cull (opt-in; default off = lossless)</li>
 *   <li>subpixel cull (on by default): sqrt-free, tan-free test using
 *       precomputed {@link FrameState#subpixelScaleSq()}</li>
 *   <li>occlusion cull (opt-in): direct zero-reflection AABB occlusion with
 *       per-frame ray budget and primitive tick cache</li>
 * </ol>
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {

    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true)
    private void nullengine$cull(Entity entity, Frustum frustum,
                                 double camX, double camY, double camZ,
                                 CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) {
            return;
        }
        Config cfg = Config.get();
        if (!cfg.enabled) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player || entity == mc.getCameraEntity()
                || entity instanceof Player
                || entity.hasCustomName() || entity.isCurrentlyGlowing()
                || entity.isRemoved()) {
            return;
        }
        if (cfg.benchStats) {
            CullStats.considered();
            CullStats.maybeLog(System.currentTimeMillis());
        }

        double cx = entity.getX();
        double cy = entity.getY() + entity.getBbHeight() * 0.5;
        double cz = entity.getZ();
        double dx = cx - camX;
        double dy = cy - camY;
        double dz = cz - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;

        // 1) Distance (opt-in LOD tier); per-type override replaces the global limit when set.
        double maxDistSq = FrameState.isValid()
                ? FrameState.maxEntityDistSq()
                : (cfg.maxEntityDistance > 0.0 ? cfg.maxEntityDistance * cfg.maxEntityDistance : 0.0);
        double perTypeDistance = EntityLod.perTypeRenderDistance(entity, cfg);
        if (perTypeDistance > 0.0) {
            maxDistSq = perTypeDistance * perTypeDistance;
        }
        if (maxDistSq > 0.0 && distSq > maxDistSq) {
            if (cfg.benchStats) {
                CullStats.distanceCulled();
            }
            cir.setReturnValue(false);
            return;
        }

        // 2) Subpixel: sqrt-free, tan-free compare against precomputed FrameState constant.
        if (cfg.subpixelCulling && distSq > 256.0) {
            double worldSize = Math.max(entity.getBbWidth(), entity.getBbHeight());
            boolean subpixel;
            if (FrameState.isValid()) {
                subpixel = FrameState.isSubpixelActive()
                        && CullMath.isSubpixelSq(worldSize, distSq, FrameState.subpixelScaleSq());
            } else {
                subpixel = isSubpixelOnScreenFallback(mc, worldSize, Math.sqrt(distSq), cfg.subpixelThresholdPx);
            }
            if (subpixel) {
                if (cfg.benchStats) {
                    CullStats.subpixelCulled();
                }
                cir.setReturnValue(false);
                return;
            }
        }

        // 3) Occlusion (opt-in): AABB corners/edges + primitive tick cache + per-frame ray budget.
        // EntityCulling loaded => NULL occlusion stays off at runtime, whatever the config says.
        if (cfg.occlusion && !RenderCompat.suppressedByEntityCulling() && mc.level != null && distSq > 144.0
                && entity.getBbWidth() <= 4.0 && entity.getBbHeight() <= 4.0) {
            long gameTime = FrameState.isValid() ? FrameState.gameTime() : mc.level.getGameTime();
            if (!cfg.adaptiveOcclusion || AdaptiveOcclusionGate.shouldProbe(gameTime)) {
                double ocCamX;
                double ocCamY;
                double ocCamZ;
                if (FrameState.isValid()) {
                    ocCamX = FrameState.camX();
                    ocCamY = FrameState.camY();
                    ocCamZ = FrameState.camZ();
                } else {
                    Vec3 camPos = CameraCompat.position(GameCompat.mainCamera(mc));
                    ocCamX = camPos.x;
                    ocCamY = camPos.y;
                    ocCamZ = camPos.z;
                }
                boolean allHidden = OcclusionCache.isOccludedCached(
                        mc.level, entity.getId(), entity.getBoundingBox(),
                        ocCamX, ocCamY, ocCamZ,
                        cx, entity.getY(), cz,
                        cfg.occlusionCacheTicks);
                if (cfg.adaptiveOcclusion) {
                    AdaptiveOcclusionGate.record(gameTime, allHidden);
                }
                if (allHidden) {
                    if (cfg.benchStats) {
                        CullStats.occlusionCulled();
                    }
                    cir.setReturnValue(false);
                }
            }
        }
    }

    private static boolean isSubpixelOnScreenFallback(Minecraft mc, double worldSize, double distance, double thresholdPx) {
        if (mc.getWindow() == null || mc.options == null) {
            return false;
        }
        int viewportPx = mc.getWindow().getHeight();
        if (viewportPx <= 0) {
            return false;
        }
        double fovRad = Math.toRadians(VersionCompat.getFovDegrees(mc));
        return CullMath.isSubpixel(worldSize, distance, viewportPx, fovRad, thresholdPx);
    }
}
