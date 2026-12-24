package com.crestlauncher.nullengine.cull;

/**
 * Pure frame-time governor for LOD distances (render-thread only).
 *
 * <p>Smooths measured frame times with an EMA, then — outside a ±12%
 * hysteresis deadband around the target — nudges a distance multiplier
 * toward the target, clamped per adjustment and overall to
 * [{@value #MIN_MULTIPLIER}, {@value #MAX_MULTIPLIER}]. Too-slow frames
 * shrink LOD distances (less work), fast frames grow them back toward
 * vanilla. Runtime-only: nothing here touches saved config.
 */
public final class FrameTimeGovernor {
    public static final double MIN_MULTIPLIER = 0.4;
    public static final double MAX_MULTIPLIER = 1.6;
    private static final double EMA_ALPHA = 0.05;
    private static final double DEADBAND = 0.12;
    private static final int SAMPLES_PER_ADJUST = 30;

    private double multiplier = 1.0;
    private double emaMs = Double.NaN;
    private int samples;

    /** Feeds one measured frame interval; returns the current multiplier. */
    public double update(double frameMs, double targetMs) {
        if (!(frameMs > 0.0) || !Double.isFinite(frameMs)
                || !(targetMs > 0.0) || !Double.isFinite(targetMs)) {
            return multiplier;
        }
        emaMs = Double.isNaN(emaMs) ? frameMs : emaMs + (frameMs - emaMs) * EMA_ALPHA;
        if (++samples < SAMPLES_PER_ADJUST) {
            return multiplier;
        }
        samples = 0;
        if (emaMs > targetMs * (1.0 + DEADBAND)) {
            multiplier *= Math.max(0.85, Math.min(1.0, targetMs / emaMs));
        } else if (emaMs < targetMs * (1.0 - DEADBAND)) {
            multiplier *= Math.max(1.0, Math.min(1.15, targetMs / emaMs));
        }
        if (multiplier < MIN_MULTIPLIER) {
            multiplier = MIN_MULTIPLIER;
        } else if (multiplier > MAX_MULTIPLIER) {
            multiplier = MAX_MULTIPLIER;
        }
        return multiplier;
    }

    public double multiplier() {
        return multiplier;
    }

    public void reset() {
        multiplier = 1.0;
        emaMs = Double.NaN;
        samples = 0;
    }
}
