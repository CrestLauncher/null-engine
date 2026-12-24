package com.crestlauncher.nullengine.render;

/**
 * Pure (no Minecraft types) mixing helpers for {@link EntityCacheKey}, so the
 * key logic — posed/dyed/equipped stands must not collide — is unit-testable
 * on a plain JVM.
 */
public final class CacheKeyMath {
    private CacheKeyMath() {
    }

    /** Mixes one pose rotation (degrees, raw bits so any change changes the key). */
    public static int mixRotation(int acc, float x, float y, float z) {
        acc = 31 * acc + Float.floatToRawIntBits(x);
        acc = 31 * acc + Float.floatToRawIntBits(y);
        acc = 31 * acc + Float.floatToRawIntBits(z);
        return acc;
    }

    /**
     * Mixes one equipment stack into the equipment hash. {@code itemHash} is
     * an identity hash of the item singleton (stable within a run; the cache
     * is in-memory only); {@code tagHash} covers dye/custom data so e.g. red
     * and blue leather armour never share a key.
     */
    public static int hashItem(int itemHash, int damage, boolean foil, int tagHash) {
        int h = itemHash;
        h = 31 * h + damage;
        h = 31 * h + (foil ? 1 : 0);
        h = 31 * h + tagHash;
        return h;
    }

    /** Yaw quantized to 1.5-degree steps, matching the cached-geometry rotation granularity. */
    public static int yawQuantized(float yaw) {
        return Math.round(yaw * 4.0f);
    }

    /** Full key hash from its parts (same order as {@link EntityCacheKey}'s equals fields). */
    public static int combine(int classHash, int flags, int packedLight, int yawQ, int poseHash, int equipmentHash) {
        int h = classHash;
        h = 31 * h + flags;
        h = 31 * h + packedLight;
        h = 31 * h + yawQ;
        h = 31 * h + poseHash;
        h = 31 * h + equipmentHash;
        return h;
    }
}
