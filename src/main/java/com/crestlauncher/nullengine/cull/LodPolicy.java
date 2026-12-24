package com.crestlauncher.nullengine.cull;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

/**
 * Pure (no Minecraft types) LOD decision policy for tick/animation culling
 * and per-type distances, so the rules are unit-testable on a plain JVM.
 *
 * <p>Semantics: a type id in the whitelist is exempt from tick/animation
 * LOD and from per-type distance overrides (the global entity-distance
 * cull still applies). A per-type distance overrides the global/tick
 * distance for that type. {@code <= 0} always means "no limit" (vanilla).
 */
public final class LodPolicy {
    /** Boss type ids exempt even if the caller missed them class-wise. */
    private static final Set<String> BUILTIN_EXEMPT_TYPES = Set.of(
            "minecraft:ender_dragon", "minecraft:wither");

    private LodPolicy() {
    }

    /**
     * {@code minecraft:zombie} from {@code entity.minecraft.zombie}
     * description ids (all eras): strip the {@code entity.} prefix, then
     * turn the namespace separator dot into the canonical colon. Config
     * keys ({@code lodDistances}/{@code lodWhitelist}) use the colon form.
     */
    public static String typeId(String descriptionId) {
        if (descriptionId == null) {
            return "";
        }
        String id = descriptionId.startsWith("entity.")
                ? descriptionId.substring("entity.".length()) : descriptionId;
        int dot = id.indexOf('.');
        return dot >= 0 ? id.substring(0, dot) + ':' + id.substring(dot + 1) : id;
    }

    public static boolean isBuiltinExemptType(String typeId) {
        return BUILTIN_EXEMPT_TYPES.contains(typeId);
    }

    public static boolean isWhitelisted(String typeId, Collection<String> whitelist) {
        return whitelist != null && whitelist.contains(typeId);
    }

    /**
     * Effective LOD distance (blocks) for a type: per-type override when
     * present and positive, otherwise the global distance. Whitelisted and
     * built-in-exempt types get {@code 0} (no LOD limit) here — callers that
     * also apply the global distance cull must fall back to it for those.
     */
    public static double effectiveDistance(String typeId, double globalDistance,
                                           Map<String, Double> perType, Collection<String> whitelist) {
        if (isWhitelisted(typeId, whitelist) || isBuiltinExemptType(typeId)) {
            return 0.0;
        }
        if (perType != null) {
            Double override = perType.get(typeId);
            if (override != null && override > 0.0 && Double.isFinite(override)) {
                return override;
            }
        }
        return globalDistance > 0.0 && Double.isFinite(globalDistance) ? globalDistance : 0.0;
    }

    /** True when animation work may be reduced: not exempt, a limit is set, and the entity is beyond it. */
    public static boolean shouldReduceAnimWork(boolean exempt, double distSq, double limitDistance) {
        if (exempt || !(limitDistance > 0.0) || !(distSq > 0.0)) {
            return false;
        }
        double limitSq = limitDistance * limitDistance;
        return distSq > limitSq;
    }
}
