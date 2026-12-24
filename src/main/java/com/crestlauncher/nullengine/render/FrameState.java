package com.crestlauncher.nullengine.render;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.cull.FrameTimeGovernor;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * Per-frame cached snapshot of camera, FOV projection factor, Iris shader
 * status, and squared distance thresholds (render-thread only).
 *
 * <p>Updated once at the start of {@code LevelRenderer#renderLevel} via
 * {@link #beginFrame()}. Eliminates repeated {@code Math.tan},
 * {@code Math.toRadians}, {@code Math.sqrt}, {@code mc.options.fov().get()},
 * and reflective Iris API calls on the per-entity / per-particle hot paths.
 */
public final class FrameState {
    private static boolean valid;
    private static double camX;
    private static double camY;
    private static double camZ;
    private static long gameTime;
    private static boolean irisShaderActive;

    // Precomputed subpixel cull constant:
    //   worldSize * viewportPx / (2 * dist * tan(fov/2)) < thresholdPx
    //   <=> (worldSize * k)^2 < (thresholdPx * dist)^2
    //   <=> worldSize * worldSize * subpixelScaleSq < distSq
    // where k = viewportPx / (2 * tan(fov/2)) and subpixelScaleSq = (k / thresholdPx)^2.
    private static boolean subpixelActive;
    private static double subpixelScaleSq;

    private static double maxEntityDistSq;
    private static double maxNametagDistSq;
    private static double maxShadowDistSq;
    private static double maxBlockEntityDistSq;
    private static double maxParticleDistSq;
    private static double animLodDistSq;

    private static int occlusionRaysRemaining = Integer.MAX_VALUE;

    /** Runtime LOD-distance multiplier from the frame-time governor (1.0 = off); never persisted. */
    private static double governorMultiplier = 1.0;
    private static final FrameTimeGovernor GOVERNOR = new FrameTimeGovernor();
    private static long lastFrameNanos;

    private FrameState() {
    }

    /** Refreshes the per-frame snapshot at the start of world rendering. */
    public static void beginFrame() {
        Minecraft mc = Minecraft.getInstance();
        Config cfg = Config.get();

        if (mc.gameRenderer != null) {
            Camera cam = GameCompat.mainCamera(mc);
            if (cam != null) {
                Vec3 pos = CameraCompat.position(cam);
                camX = pos.x;
                camY = pos.y;
                camZ = pos.z;
            }
        }
        gameTime = (mc.level != null) ? mc.level.getGameTime() : 0L;
        irisShaderActive = RenderCompat.isIrisShaderPackActive();

        // Frame-time governor (opt-in, runtime-only): measure the interval
        // since the previous world frame and scale LOD distances toward the
        // target. Saved config values are never modified.
        long nowNanos = System.nanoTime();
        if (cfg.frameGovernor && mc.level != null) {
            if (lastFrameNanos != 0L) {
                governorMultiplier = GOVERNOR.update(
                        (nowNanos - lastFrameNanos) / 1_000_000.0, cfg.governorTargetMs);
            }
        } else {
            GOVERNOR.reset();
            governorMultiplier = 1.0;
        }
        lastFrameNanos = nowNanos;

        // Precompute squared distance limits once per frame.
        maxEntityDistSq = sq(cfg.maxEntityDistance * governorMultiplier);
        maxNametagDistSq = sq(cfg.maxNametagDistance);
        maxShadowDistSq = sq(cfg.maxShadowDistance);
        maxBlockEntityDistSq = sq(cfg.maxBlockEntityDistance);
        maxParticleDistSq = sq(cfg.maxParticleDistance);
        animLodDistSq = sq(cfg.entityAnimLodDistance * governorMultiplier);

        // Precompute branch-free, sqrt-free subpixel projection constant.
        subpixelActive = false;
        subpixelScaleSq = 0.0;
        if (cfg.subpixelCulling && cfg.subpixelThresholdPx > 0.0
                && mc.getWindow() != null && mc.options != null) {
            int viewportPx = mc.getWindow().getHeight();
            double fovDeg = VersionCompat.getFovDegrees(mc);
            if (viewportPx > 0 && fovDeg > 0.0 && fovDeg < 180.0) {
                double halfTan = Math.tan(Math.toRadians(fovDeg) * 0.5);
                if (halfTan > 0.0) {
                    double k = viewportPx / (2.0 * halfTan);
                    double ratio = k / cfg.subpixelThresholdPx;
                    if (Double.isFinite(ratio) && ratio > 0.0) {
                        subpixelScaleSq = ratio * ratio;
                        subpixelActive = true;
                    }
                }
            }
        }

        occlusionRaysRemaining = cfg.maxOcclusionRaysPerFrame > 0
                ? cfg.maxOcclusionRaysPerFrame
                : Integer.MAX_VALUE;
        valid = true;
    }

    public static void reset() {
        valid = false;
        irisShaderActive = false;
        subpixelActive = false;
        subpixelScaleSq = 0.0;
        occlusionRaysRemaining = Integer.MAX_VALUE;
        GOVERNOR.reset();
        governorMultiplier = 1.0;
        lastFrameNanos = 0L;
    }

    public static boolean isValid() {
        return valid;
    }

    public static double camX() { return camX; }
    public static double camY() { return camY; }
    public static double camZ() { return camZ; }
    public static long gameTime() { return gameTime; }

    public static boolean isIrisShaderActive() {
        return valid ? irisShaderActive : RenderCompat.isIrisShaderPackActive();
    }

    public static boolean canUseCustomPipeline() {
        return !isIrisShaderActive();
    }

    public static boolean isSubpixelActive() { return subpixelActive; }
    public static double subpixelScaleSq() { return subpixelScaleSq; }

    public static double maxEntityDistSq() { return maxEntityDistSq; }
    public static double maxNametagDistSq() { return maxNametagDistSq; }
    public static double maxShadowDistSq() { return maxShadowDistSq; }
    public static double maxBlockEntityDistSq() { return maxBlockEntityDistSq; }
    public static double maxParticleDistSq() { return maxParticleDistSq; }
    public static double animLodDistSq() { return animLodDistSq; }

    /** Current governor multiplier applied to LOD distances (1.0 when the governor is off). */
    public static double governorMultiplier() { return governorMultiplier; }

    /** Consumes one occlusion ray slot from this frame's budget; returns false if exhausted. */
    public static boolean tryConsumeOcclusionRay() {
        if (occlusionRaysRemaining <= 0) {
            return false;
        }
        if (occlusionRaysRemaining != Integer.MAX_VALUE) {
            occlusionRaysRemaining--;
        }
        return true;
    }

    private static double sq(double v) {
        return (v > 0.0 && Double.isFinite(v)) ? v * v : 0.0;
    }
}
