#!/usr/bin/env python3
"""Analyze a PresentMon, RTSS, or MangoHud frame-time CSV.

Computes p50 (median), average FPS, 1% and 0.1% lows (mean of worst 1% / 0.1%
frame times converted to FPS), tail percentiles, mean, stdev, and CV%.
"""
import argparse
import csv
import json
import math
import statistics
import sys


def load_frame_times(path):
    with open(path, newline="", encoding="utf-8-sig") as f:
        rows = list(csv.DictReader(f))
    if not rows:
        raise SystemExit(f"empty CSV: {path}")
    keys = list(rows[0].keys())
    col = next((k for k in keys if "betweenpresents" in k.lower()), None)
    if col is None:
        col = next((k for k in keys if "frametime" in k.lower()), None)
    if col is None:
        raise SystemExit(f"no frame-time column in {keys}")

    values = []
    for r in rows:
        raw = r.get(col)
        if raw in ("", None):
            continue
        v = float(raw)
        if math.isfinite(v) and v > 0.0:
            values.append(v)
    if len(values) < 100:
        raise SystemExit(f"too few frames ({len(values)}) in {path}; need >= 100")
    return values


def analyze(values):
    s = sorted(values)
    n = len(s)
    mean_ms = statistics.mean(s)
    stdev_ms = statistics.stdev(s) if n > 1 else 0.0

    def low(p):
        k = max(1, math.ceil(n * p))
        return 1000.0 / statistics.mean(s[-k:])

    def pct(p):
        return s[min(n - 1, max(0, int(round(p * (n - 1)))))]

    return {
        "frames": n,
        "p50_ms": round(statistics.median(s), 4),
        "mean_ms": round(mean_ms, 4),
        "stdev_ms": round(stdev_ms, 4),
        "cv_pct": round(100.0 * stdev_ms / mean_ms, 3) if mean_ms > 0 else 0.0,
        "avg_fps": round(1000.0 / mean_ms, 3),
        "p95_ms": round(pct(0.95), 4),
        "p99_ms": round(pct(0.99), 4),
        "p99_9_ms": round(pct(0.999), 4),
        "low_1pct_fps": round(low(0.01), 3),
        "low_0_1pct_fps": round(low(0.001), 3),
    }


def main():
    ap = argparse.ArgumentParser(description="Analyze frame-time CSV.")
    ap.add_argument("csv_path", help="Path to PresentMon/RTSS/MangoHud CSV")
    ap.add_argument("--json", action="store_true", help="Output JSON instead of key=value")
    args = ap.parse_args()

    res = analyze(load_frame_times(args.csv_path))
    if args.json:
        print(json.dumps(res, indent=2))
    else:
        for k, v in res.items():
            print(f"{k}={v}")


if __name__ == "__main__":
    main()
