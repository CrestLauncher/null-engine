package com.crestlauncher.nullengine.cull;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure-policy tests for tick/animation LOD (no Minecraft classes):
 * per-type overrides, whitelist and built-in boss exemptions, description-id
 * normalization, and the "0 = off" conventions.
 */
class LodPolicyTest {

    @Test
    @DisplayName("description id strips the entity. prefix")
    void typeIdNormalization() {
        String zombie = LodPolicy.typeId("entity.minecraft.zombie");
        System.out.println("TYPEID_ACTUAL=<" + zombie + ">");
        assertEquals("minecraft:zombie", zombie, () -> "typeId(zombie desc) returned <" + zombie + ">");
        assertEquals("minecraft:armor_stand", LodPolicy.typeId("entity.minecraft.armor_stand"));
        assertEquals("other_mod:custom", LodPolicy.typeId("other_mod:custom"));
        assertEquals("", LodPolicy.typeId(null));
    }

    @Test
    @DisplayName("per-type distance overrides the global; absent types use the global")
    void perTypeOverride() {
        Map<String, Double> perType = Map.of("minecraft:zombie", 32.0);
        assertEquals(32.0, LodPolicy.effectiveDistance("minecraft:zombie", 96.0, perType, null));
        assertEquals(96.0, LodPolicy.effectiveDistance("minecraft:cow", 96.0, perType, null));
        // 0/absent override and non-positive global both mean "no limit".
        assertEquals(0.0, LodPolicy.effectiveDistance("minecraft:cow", 0.0, perType, null));
        assertEquals(96.0, LodPolicy.effectiveDistance("minecraft:zombie", 96.0,
                Map.of("minecraft:zombie", 0.0), null));
    }

    @Test
    @DisplayName("whitelisted types and bosses are exempt from LOD limits")
    void exemptions() {
        Map<String, Double> perType = Map.of("minecraft:zombie", 32.0, "minecraft:wither", 8.0);
        assertEquals(0.0, LodPolicy.effectiveDistance("minecraft:zombie", 96.0, perType,
                List.of("minecraft:zombie")));
        assertEquals(0.0, LodPolicy.effectiveDistance("minecraft:wither", 96.0, perType, null));
        assertEquals(0.0, LodPolicy.effectiveDistance("minecraft:ender_dragon", 96.0, perType, null));
        assertTrue(LodPolicy.isBuiltinExemptType("minecraft:wither"));
        assertFalse(LodPolicy.isBuiltinExemptType("minecraft:zombie"));
    }

    @Test
    @DisplayName("anim work reduces only beyond the limit and never for exempt entities")
    void shouldReduceAnimWork() {
        assertTrue(LodPolicy.shouldReduceAnimWork(false, 50.0 * 50.0, 48.0));
        assertFalse(LodPolicy.shouldReduceAnimWork(false, 48.0 * 48.0, 48.0)); // at limit: untouched
        assertFalse(LodPolicy.shouldReduceAnimWork(false, 10.0, 0.0));          // feature off
        assertFalse(LodPolicy.shouldReduceAnimWork(true, 10000.0, 48.0));       // exempt
        assertFalse(LodPolicy.shouldReduceAnimWork(false, 0.0, 48.0));
    }
}
