package com.crestlauncher.nullengine.render;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Armor-stand key regression tests on a plain JVM (no Minecraft bootstrap):
 * differently posed, dyed (different custom-data hash) or equipped stands
 * must never share a cache key, while identical stands must share one.
 * The pre-fix reflective lookups returned null on remapped release jars,
 * so every stand collapsed onto the same pose/equipment hash.
 */
class EntityCacheKeyTest {

    private static int poseOf(float headX, float headY, float headZ) {
        int pose = CacheKeyMath.mixRotation(17, headX, headY, headZ);
        // Remaining five limbs keep the default pose in these tests.
        for (int i = 0; i < 5; i++) {
            pose = CacheKeyMath.mixRotation(pose, 0.0f, 0.0f, 0.0f);
        }
        return pose;
    }

    private static EntityCacheKey key(int flags, int poseHash, int equipmentHash) {
        int hash = CacheKeyMath.combine(String.class.hashCode(), flags, 0, 0, poseHash, equipmentHash);
        return new EntityCacheKey(String.class, flags, 0, 0, poseHash, equipmentHash, hash);
    }

    @Test
    @DisplayName("differently posed stands get different keys")
    void posedStandsDiffer() {
        int armRaised = poseOf(0.0f, 0.0f, -125.0f);
        int armDown = poseOf(0.0f, 0.0f, 0.0f);
        assertNotEquals(armDown, armRaised);
        assertNotEquals(key(0, armDown, 0), key(0, armRaised, 0));
    }

    @Test
    @DisplayName("differently dyed equipment (different tag/component hash) gets different keys")
    void dyedStandsDiffer() {
        int undyed = CacheKeyMath.hashItem(42, 0, false, 0);
        int redDye = CacheKeyMath.hashItem(42, 0, false, 123456);
        int blueDye = CacheKeyMath.hashItem(42, 0, false, 654321);
        assertNotEquals(redDye, blueDye);
        assertNotEquals(key(0, 0, undyed), key(0, 0, redDye));
        assertNotEquals(key(0, 0, redDye), key(0, 0, blueDye));
    }

    @Test
    @DisplayName("differently equipped stands get different keys")
    void equippedStandsDiffer() {
        int empty = CacheKeyMath.hashItem(0, 0, false, 0);
        int sword = CacheKeyMath.hashItem(7, 0, false, 0);
        int damagedSword = CacheKeyMath.hashItem(7, 13, false, 0);
        int foilSword = CacheKeyMath.hashItem(7, 0, true, 0);
        assertNotEquals(empty, sword);
        assertNotEquals(sword, damagedSword);
        assertNotEquals(sword, foilSword);
        assertNotEquals(key(0, 0, empty), key(0, 0, sword));
    }

    @Test
    @DisplayName("identical stands share a key; copy() preserves equality")
    void identicalStandsShare() {
        EntityCacheKey a = key(2, poseOf(10.0f, 20.0f, 30.0f), CacheKeyMath.hashItem(9, 0, false, 5));
        EntityCacheKey b = key(2, poseOf(10.0f, 20.0f, 30.0f), CacheKeyMath.hashItem(9, 0, false, 5));
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertEquals(a, a.copy());
        // Small/baseplate/marker flags are part of the key too.
        assertNotEquals(a, key(3, poseOf(10.0f, 20.0f, 30.0f), CacheKeyMath.hashItem(9, 0, false, 5)));
    }

    @Test
    @DisplayName("yaw quantizes to 1.5-degree steps")
    void yawQuantized() {
        assertEquals(0, CacheKeyMath.yawQuantized(0.0f));
        assertEquals(4, CacheKeyMath.yawQuantized(1.0f));
        assertEquals(CacheKeyMath.yawQuantized(1.1f), CacheKeyMath.yawQuantized(1.12f));
        assertNotEquals(CacheKeyMath.yawQuantized(1.1f), CacheKeyMath.yawQuantized(1.24f));
        assertNotEquals(CacheKeyMath.yawQuantized(1.0f), CacheKeyMath.yawQuantized(2.0f));
    }
}
