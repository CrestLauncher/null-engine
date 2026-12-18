package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.cull.AdaptiveOcclusionGate;
import com.crestlauncher.nullengine.cull.CullMath;
import com.crestlauncher.nullengine.cull.OcclusionCache;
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
 * The single gate vanilla uses before an entity is rendered. Rejecting here
 * skips the model, nametag and shadow together.
 *
 * <p>Layers, cheapest first (common path allocates nothing):
 * <ol>
 *   <li>distance cull (opt-in; default off = lossless)</li>
 *   <li>subpixel cull (on by default): entities projecting below the pixel
 *       threshold at &gt;= 16 blocks are dropped</li>
 *   <li>occlusion cull (opt-in): samples AABB center, 8 inset corners, and
 *       4 edge midpoints via {@code isSolidRender}, cached via primitive map</li>
 * </ol>
 *
 * <p>Cached GPU rendering, animation LOD, and shadow gates live in their
 * own per-era mixins ({@code EntityRenderDispatcherRenderMixin} /
 * {@code EntityRenderDispatcherShadowMixin}).
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void nullengine$cull(Entity entity, Frustum frustum,
                                 double camX, double camY, double camZ,
                                 CallbackInfoReturnable<Boolean> cir) {
        Config cfg = Config.get();
        if (!cfg.enabled) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player || entity == mc.getCameraEntity()
                || entity instanceof Player
                || entity.hasCustomName() || entity.isCurrentlyGlowing()) {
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

        // 1) Distance (opt-in LOD tier).
        if (cfg.maxEntityDistance > 0.0 && CullMath.exceedsDistanceSq(dx, dy, dz, cfg.maxEntityDistance)) {
            if (cfg.benchStats) {
                CullStats.distanceCulled();
            }
            cir.setReturnValue(false);
            return;
        }

        // 2) Subpixel: nothing on screen to lose below half a pixel.
        if (cfg.subpixelCulling && distSq > 256.0) {
            double worldSize = Math.max(entity.getBbWidth(), entity.getBbHeight());
            if (isSubpixelOnScreen(mc, worldSize, Math.sqrt(distSq), cfg.subpixelThresholdPx)) {
                if (cfg.benchStats) {
                    CullStats.subpixelCulled();
                }
                cir.setReturnValue(false);
                return;
            }
        }

        // 3) Occlusion (opt-in): AABB corners/edges + primitive tick cache.
        if (cfg.occlusion && mc.level != null && distSq > 144.0
                && entity.getBbWidth() <= 4.0 && entity.getBbHeight() <= 4.0) {
            long gameTime = mc.level.getGameTime();
            if (!cfg.adaptiveOcclusion || AdaptiveOcclusionGate.shouldProbe(gameTime)) {
                Vec3 camPos = mc.gameRenderer.getMainCamera().getPosition();
                boolean allHidden = OcclusionCache.isOccludedCached(
                        mc.level, entity.getId(), entity.getBoundingBox(),
                        camPos.x, camPos.y, camPos.z,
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

    private static boolean isSubpixelOnScreen(Minecraft mc, double worldSize, double distance, double thresholdPx) {
        if (mc.getWindow() == null || mc.options == null) {
            return false;
        }
        int viewportPx = mc.getWindow().getHeight();
        if (viewportPx <= 0) {
            return false;
        }
        double fovRad = Math.toRadians(mc.options.fov().get());
        return CullMath.isSubpixel(worldSize, distance, viewportPx, fovRad, thresholdPx);
    }
}
