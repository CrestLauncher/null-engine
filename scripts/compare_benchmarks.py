#!/usr/bin/env python3
"""Evaluate per-scene 2x/3x FPS claims against Lunar Client and the render floor.

Input JSON format (per scene):
{
  "scene": "stands_11k",
  "lunar_p50_ms": [run1, run2, run3, run4, run5],
  "floor_p50_ms": [run1, run2, run3, run4, run5],
  "null_p50_ms":  [run1, run2, run3, run4, run5],  # optional
  "target_k": [2.0, 3.0],
  "floor_lowered_checked": false,
  "limiter": "unknown"  # "cpu", "gpu", or "unknown"
}

No numbers are fabricated. If lunar_p50_ms or floor_p50_ms are empty, the
verdict is strictly PENDING.
"""
import argparse
import json
import random
import statistics
import sys


def median_ci(samples, n_boot=2000, seed=42):
    """Returns (median, ci_low, ci_high) via percentile bootstrap."""
    if not samples:
        return None
    med = statistics.median(samples)
    if len(samples) == 1:
        return (med, med, med)
    rng = random.Random(seed)
    boots = sorted(
        statistics.median(rng.choices(samples, k=len(samples)))
        for _ in range(n_boot)
    )
    lo = boots[int(0.025 * (n_boot - 1))]
    hi = boots[int(0.975 * (n_boot - 1))]
    return (med, lo, hi)


def ratio_ci(num_samples, den_samples, n_boot=2000, seed=42):
    """Bootstrap 95% CI for median(num) / median(den)."""
    point = statistics.median(num_samples) / statistics.median(den_samples)
    rng = random.Random(seed)
    boots = []
    for _ in range(n_boot):
        n_b = statistics.median(rng.choices(num_samples, k=len(num_samples)))
        d_b = statistics.median(rng.choices(den_samples, k=len(den_samples)))
        if d_b > 0:
            boots.append(n_b / d_b)
    boots.sort()
    return (point, boots[int(0.025 * (len(boots) - 1))], boots[int(0.975 * (len(boots) - 1))])


def evaluate_scene(entry):
    scene = entry.get("scene", "unknown")
    lunar = entry.get("lunar_p50_ms", [])
    floor = entry.get("floor_p50_ms", [])
    null = entry.get("null_p50_ms", [])
    targets = entry.get("target_k", [2.0, 3.0])

    print(f"=== Scene: {scene} ===")
    if len(lunar) == 0 or len(floor) == 0:
        print("  Verdict: PENDING (missing Lunar or floor measurements; no numbers invented)")
        return

    if len(lunar) < 5 or len(floor) < 5:
        print(f"  WARNING: fewer than 5 runs (lunar={len(lunar)}, floor={len(floor)}); not publishable.")

    ceil_pt, ceil_lo, ceil_hi = ratio_ci(lunar, floor)
    l_med, l_lo, l_hi = median_ci(lunar)
    f_med, f_lo, f_hi = median_ci(floor)
    print(f"  Lunar p50 ms:  {l_med:.3f} (95% CI [{l_lo:.3f}, {l_hi:.3f}]) -> {1000/l_med:.2f} FPS")
    print(f"  Floor p50 ms:  {f_med:.3f} (95% CI [{f_lo:.3f}, {f_hi:.3f}]) -> {1000/f_med:.2f} FPS")
    print(f"  Ceiling S_max: {ceil_pt:.3f}x (95% CI [{ceil_lo:.3f}x, {ceil_hi:.3f}x])")
    print(f"  Limiter:       {entry.get('limiter', 'unknown')}")

    meas = None
    if null:
        meas = ratio_ci(lunar, null)
        n_med, n_lo, n_hi = median_ci(null)
        print(f"  NULL p50 ms:   {n_med:.3f} (95% CI [{n_lo:.3f}, {n_hi:.3f}]) -> {1000/n_med:.2f} FPS")
        print(f"  Speedup vs L:  {meas[0]:.3f}x (95% CI [{meas[1]:.3f}x, {meas[2]:.3f}x])")

    for k in targets:
        if ceil_hi < k:
            scope = "entity-only mod" if not entry.get("floor_lowered_checked") else "full stack"
            verdict = f"PROVEN IMPOSSIBLE ({scope}; ceiling upper CI {ceil_hi:.3f}x < {k:.1f}x)"
        elif ceil_lo <= k <= ceil_hi:
            verdict = f"INCONCLUSIVE (ceiling CI [{ceil_lo:.3f}x, {ceil_hi:.3f}x] crosses {k:.1f}x)"
        elif meas is not None and meas[1] >= k:
            verdict = f"ACHIEVED (speedup lower CI {meas[1]:.3f}x >= {k:.1f}x)"
        elif meas is not None and meas[0] >= k:
            verdict = f"INCONCLUSIVE (point {meas[0]:.3f}x >= {k:.1f}x, lower CI {meas[1]:.3f}x < {k:.1f}x)"
        else:
            verdict = f"NOT ACHIEVED (ceiling {ceil_pt:.3f}x >= {k:.1f}x; optimization headroom remains)"
        print(f"  Target {k:.1f}x:   {verdict}")


def main():
    ap = argparse.ArgumentParser(description="Evaluate 2x/3x ceiling proofs from benchmark JSON.")
    ap.add_argument("input_json", help="JSON file containing scene run arrays")
    args = ap.parse_args()

    with open(args.input_json, encoding="utf-8") as f:
        data = json.load(f)
    if isinstance(data, dict):
        data = [data]
    for entry in data:
        evaluate_scene(entry)


if __name__ == "__main__":
    main()
