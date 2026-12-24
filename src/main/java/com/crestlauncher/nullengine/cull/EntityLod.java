package com.crestlauncher.nullengine.cull;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.render.FrameState;
import com.crestlauncher.nullengine.render.RenderCompat;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.Wither;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

import java.util.IdentityHashMap;

/**
 * Minecraft-side LOD exemptions/limits for tick/animation culling (Task 4).
 *
 * <p>Client-side only and render-side only: {@code Entity.tick()} is never
 * skipped (that would desync client movement/animation state), instead far
 * eligible entities are rendered with {@code partialTick = 0} animation
 * sampling by the dispatcher mixins. The caller still passes the normally
 * interpolated xyz offset, so positions keep moving smoothly frame to
 * frame; only rotation/limb sampling lags by at most one tick, and nothing
 * snaps back when the entity re-enters the near range.
 *
 * <p>Exempt, always: players, vehicles, passengers, projectiles, bosses
 * (ender dragon/wither), named and glowing entities, the camera entity,
 * and types in {@code lodWhitelist}. When EntityCulling is loaded the
 * whole tick-culling path is suppressed at runtime (Task 2 policy).
 */
public final class EntityLod {
    // Render-thread-confined cache: one stripped type id per EntityType
    // singleton, so the per-entity hot path allocates no strings.
    private static final IdentityHashMap<net.minecraft.world.entity.EntityType<?>, String> TYPE_IDS =
            new IdentityHashMap<>();

    private EntityLod() {
    }

    public static String typeId(Entity entity) {
        net.minecraft.world.entity.EntityType<?> type = entity.getType();
        String cached = TYPE_IDS.get(type);
        if (cached == null) {
            cached = LodPolicy.typeId(type.getDescriptionId());
            TYPE_IDS.put(type, cached);
        }
        return cached;
    }

    public static boolean isExempt(Entity entity, Config cfg) {
        if (entity instanceof Player || entity.isVehicle() || entity.isPassenger()
                || entity instanceof Projectile
                || entity instanceof EnderDragon || entity instanceof Wither
                || entity.hasCustomName() || entity.isCurrentlyGlowing()) {
            return true;
        }
        String typeId = typeId(entity);
        return LodPolicy.isWhitelisted(typeId, cfg.lodWhitelist)
                || LodPolicy.isBuiltinExemptType(typeId);
    }

    /**
     * Animation-LOD limit (blocks) for this entity, or {@code 0} when the
     * feature is off for it. Per-type distance wins, then tick-culling
     * distance, then the legacy anim-LOD distance; the frame-time governor
     * multiplier (1.0 when off) scales the result.
     */
    public static double animLimitDistance(Entity entity, Config cfg) {
        if (!cfg.enabled || RenderCompat.suppressedByEntityCulling() || isExempt(entity, cfg)) {
            return 0.0;
        }
        double base = cfg.tickCulling && cfg.tickCullingDistance > 0.0
                ? cfg.tickCullingDistance : cfg.entityAnimLodDistance;
        double perType = LodPolicy.effectiveDistance(typeId(entity), base,
                cfg.lodDistances, cfg.lodWhitelist);
        return perType * FrameState.governorMultiplier();
    }

    public static boolean shouldSnapAnim(Entity entity, Config cfg, double distSq) {
        double limit = animLimitDistance(entity, cfg);
        return limit > 0.0 && LodPolicy.shouldReduceAnimWork(false, distSq, limit);
    }

    /**
     * Per-type render-distance override (blocks) for the dispatcher cull, or
     * {@code -1} when the global limit applies (no override, whitelisted, or
     * exempt type). Governor-scaled like the other LOD distances.
     */
    public static double perTypeRenderDistance(Entity entity, Config cfg) {
        if (cfg.lodDistances == null || cfg.lodDistances.isEmpty()) {
            return -1.0;
        }
        String typeId = typeId(entity);
        if (LodPolicy.isWhitelisted(typeId, cfg.lodWhitelist)
                || LodPolicy.isBuiltinExemptType(typeId)) {
            return -1.0;
        }
        double d = LodPolicy.effectiveDistance(typeId, -1.0, cfg.lodDistances, null);
        return d > 0.0 ? d * FrameState.governorMultiplier() : -1.0;
    }
}
