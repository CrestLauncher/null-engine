package com.crestlauncher.nullengine.cull;

/**
 * Adaptive throttle for CPU occlusion raycasting.
 *
 * <p>Tracks how often occlusion rays actually hide an entity over a rolling
 * sample window. In wide-open scenes where fewer than 5% of rays hit anything,
 * pauses CPU occlusion checks for {@link #COOLDOWN_TICKS} ticks before
 * re-probing, avoiding wasted raycast overhead when nothing is behind walls.
 */
public final class AdaptiveOcclusionGate {
    private static final int SAMPLE_WINDOW = 256;
    private static final int MIN_HITS_TO_STAY_ON = 13; // ~5% of 256
    private static final long COOLDOWN_TICKS = 40L;

    private static int checks;
    private static int hits;
    private static long pausedUntilTick = Long.MIN_VALUE;

    private AdaptiveOcclusionGate() {
    }

    public static void reset() {
        checks = 0;
        hits = 0;
        pausedUntilTick = Long.MIN_VALUE;
    }

    public static boolean shouldProbe(long gameTime) {
        return gameTime >= pausedUntilTick;
    }

    public static void record(long gameTime, boolean occluded) {
        checks++;
        if (occluded) {
            hits++;
        }
        if (checks >= SAMPLE_WINDOW) {
            if (hits < MIN_HITS_TO_STAY_ON) {
                pausedUntilTick = gameTime + COOLDOWN_TICKS;
            }
            checks = 0;
            hits = 0;
        }
    }
}
