package com.crestlauncher.nullengine.cull;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure governor tests: slow frames shrink LOD distances, fast frames grow
 * them back, the deadband prevents oscillation, bounds always hold, and
 * garbage input is ignored.
 */
class FrameTimeGovernorTest {

    private static void feed(FrameTimeGovernor g, double frameMs, double targetMs, int frames) {
        for (int i = 0; i < frames; i++) {
            g.update(frameMs, targetMs);
        }
    }

    @Test
    @DisplayName("sustained slow frames shrink the multiplier, bounded below")
    void slowFramesShrink() {
        FrameTimeGovernor g = new FrameTimeGovernor();
        feed(g, 50.0, 16.7, 30); // one adjustment window, ema = 50
        assertTrue(g.multiplier() < 1.0, "expected shrink, got " + g.multiplier());
        feed(g, 50.0, 16.7, 30 * 40);
        assertTrue(g.multiplier() >= FrameTimeGovernor.MIN_MULTIPLIER);
        assertEquals(FrameTimeGovernor.MIN_MULTIPLIER, g.multiplier(), 1.0e-9);
    }

    @Test
    @DisplayName("sustained fast frames grow the multiplier back, bounded above")
    void fastFramesGrow() {
        FrameTimeGovernor g = new FrameTimeGovernor();
        feed(g, 4.0, 16.7, 30 * 40);
        assertEquals(FrameTimeGovernor.MAX_MULTIPLIER, g.multiplier(), 1.0e-9);
    }

    @Test
    @DisplayName("frames inside the hysteresis deadband leave the multiplier alone")
    void deadbandHolds() {
        FrameTimeGovernor g = new FrameTimeGovernor();
        feed(g, 16.7, 16.7, 300);
        assertEquals(1.0, g.multiplier(), 1.0e-9);
        feed(g, 18.0, 16.7, 300); // +7.8% — inside the 12% band
        assertEquals(1.0, g.multiplier(), 1.0e-9);
    }

    @Test
    @DisplayName("invalid frame times are ignored and reset restores vanilla scaling")
    void invalidAndReset() {
        FrameTimeGovernor g = new FrameTimeGovernor();
        feed(g, 50.0, 16.7, 60);
        double before = g.multiplier();
        assertEquals(before, g.update(Double.NaN, 16.7));
        assertEquals(before, g.update(0.0, 16.7));
        assertEquals(before, g.update(-5.0, 16.7));
        assertEquals(before, g.update(16.7, Double.NaN));
        g.reset();
        assertEquals(1.0, g.multiplier(), 1.0e-9);
        // After reset the EMA restarts, so on-target frames keep 1.0.
        feed(g, 16.7, 16.7, 60);
        assertEquals(1.0, g.multiplier(), 1.0e-9);
    }
}
