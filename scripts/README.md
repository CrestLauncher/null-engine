# Benchmark Scripts (Phase 4)

Follows [`../docs/BENCHMARKS.md`](../docs/BENCHMARKS.md). No numbers are
fabricated; run these locally on real hardware to replace `PENDING` verdicts.

## 1. Build the datapack

```bash
python3 scripts/gen_scene.py --build-datapack saves/Bench/datapacks/bench
```

In-game (Minecraft 1.20.1, superflat seed `12345`, spectator, `/tp @s 0 -60 0 0 0`):

```mcfunction
/reload
/function bench:clear
/function bench:reset_blocks
/function bench:stands_11k
```

Available scene functions:
- `empty` (`bench:clear` + `bench:reset_blocks`)
- `bench:stands_1k`, `bench:stands_5k`, `bench:stands_11k`, `bench:stands_11k_far`
- `bench:chests`, `bench:chests_far`, `bench:chests_signs_wall`
- `bench:mob_farm` (static `NoAI`), `bench:mob_farm_ai`
- `bench:cows_1k`, `bench:occlusion_2k`, `bench:shadows_2k`, `bench:items_5k`
- `bench:lobby_villagers`, `bench:lobby_stands`, `bench:lobby_items` (real player lobby requires extra clients/bots)

## 2. Collect raw frame times (5 interleaved runs per config)

Warm up 60 s (120 s for 11k / chest-sign wall), close F3, hide HUD (F1), VSync off, fullscreen 1080p:

```bat
PresentMon.exe --process_name javaw.exe --timed 60 --terminate_after_timed --output_file runs/stands_11k_lunar_r1.csv
```

Repeat for:
- **Vanilla** (`V`)
- **Sodium** (`V+S`)
- **Sodium + null-engine** (`S+NEdefault`, `S+NEcache`, `S+NEperf`)
- **Floor** (`maxEntityDistance: 0.01`, `maxBlockEntityDistance: 0.01`, `subpixelCulling: false`)
- **Lunar Client** (Turbo Entities ON)

## 3. Analyze and evaluate 2x / 3x ceiling proofs

```bash
python3 scripts/analyze_frames.py runs/stands_11k_lunar_r1.csv --json
python3 scripts/compare_benchmarks.py runs/summary.json
```

## 4. Phase 3 profiling (run separately from headline FPS)

```mcfunction
/spark profiler start --timeout 60 --thread "Render thread"
```
