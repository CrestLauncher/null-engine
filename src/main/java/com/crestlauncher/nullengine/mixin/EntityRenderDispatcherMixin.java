package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.cull.AdaptiveOcclusionGate;
import com.crestlauncher.nullengine.cull.CullMath;
import com.crestlauncher.nullengine.cull.OcclusionCache;
import com.crestlauncher.nullengine.render.ShadowDedupCache;
import com.crestlauncher.nullengine.render.StaticEntityRenderer;
import com.crestlauncher.nullengine.stats.CullStats;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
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
 * <p>Also hosts cached GPU rendering and animation-rate LOD (snapping sub-tick
 * {@code partialTick} to {@code 0.0f} beyond {@code entityAnimLodDistance}).
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {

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
        if (cfg.cacheStaticEntities) {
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
            Minecraft mc = Minecraft.getInstance();
            if (mc.gameRenderer != null && mc.gameRenderer.getMainCamera() != null) {
                Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
                if (CullMath.exceedsDistanceSq(
                        entity.getX() - cam.x, entity.getY() - cam.y, entity.getZ() - cam.z,
                        cfg.entityAnimLodDistance)) {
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

    @Inject(method = "renderShadow", at = @At("HEAD"), cancellable = true)
    private static void nullengine$shadow(PoseStack poseStack, MultiBufferSource bufferSource,
                                          Entity entity, float opacity, float tickDelta,
                                          LevelReader level, float radius, CallbackInfo ci) {
        Config cfg = Config.get();
        if (!cfg.enabled) {
            return;
        }
        if (cfg.dedupShadows && ShadowDedupCache.isDuplicate(entity.getX(), entity.getY(), entity.getZ(), radius)) {
            if (cfg.benchStats) {
                CullStats.shadowCulled();
            }
            ci.cancel();
            return;
        }
        if (cfg.maxShadowDistance <= 0.0) {
            return;
        }
        Vec3 camPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double dx = entity.getX() - camPos.x;
        double dy = entity.getY() + entity.getBbHeight() * 0.5 - camPos.y;
        double dz = entity.getZ() - camPos.z;
        if (CullMath.exceedsDistanceSq(dx, dy, dz, cfg.maxShadowDistance)) {
            if (cfg.benchStats) {
                CullStats.shadowCulled();
            }
            ci.cancel();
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
