# NULL Engine

**Nothing Unnecessary Loaded, Lazily.**

A clean-room, client-side **entity and block-entity rendering optimization mod
for Minecraft 1.20.1 (Fabric, official Mojang mappings)**. Built for Crest
Launcher without copying or decompiling any third-party client code.

> Status: **1.2.0** — Phase 1 bug fixes (Mojang `isSolidRender`, full
> `shouldShowName` override coverage, AABB corner/edge occlusion with tick
> caching, Gradle wrapper scripts), Phase 2 opt-in GPU vertex-buffer caching &
> shared-VBO instancing (armor stands, item frames, closed chests, signs with
> text; Iris shader-pack auto-disable; memory cap & cleanup hooks), Phase 3
> opt-in nametag text-width caching, and Phase 4 benchmark scripts. Defaults
> remain lossless. See [`docs/BENCHMARKS.md`](docs/BENCHMARKS.md) and
> [`scripts/README.md`](scripts/README.md).

## Configuration

Open **Mods → NULL Engine → Config** (via ModMenu) or edit
`config/nullengine.json`:

| Key | Default | Meaning |
| --- | --- | --- |
| `enabled` | `true` | Master switch for all optimizations |
| `maxEntityDistance` | `0.0` | Entities farther than this (blocks) are culled; `<= 0` = vanilla |
| `maxNametagDistance` | `0.0` | Nametags farther than this are hidden; `<= 0` = vanilla (covers `EntityRenderer`, `LivingEntityRenderer`, `ArmorStandRenderer`) |
| `maxShadowDistance` | `0.0` | Blob shadows beyond this are skipped; `<= 0` = vanilla |
| `maxBlockEntityDistance` | `0.0` | Block entities beyond this are skipped; `<= 0` = vanilla (beacons exempt) |
| `occlusion` | `false` | Opt-in AABB corner/edge occlusion against `isSolidRender` full blocks only |
| `occlusionCacheTicks` | `4` | Game ticks to cache per-entity occlusion results (`0` disables cache) |
| `subpixelCulling` | `true` | Drop entities projecting below `subpixelThresholdPx` at ≥16 blocks (0 culls at 1080p/70° FOV) |
| `subpixelThresholdPx` | `0.5` | Subpixel threshold in framebuffer pixels |
| `cacheStaticEntities` | `false` | Opt-in GPU vertex-buffer caching for resting armor stands & item frames |
| `entityInstancing` | `false` | Opt-in shared-VBO instanced batching for identical resting entities (requires `cacheStaticEntities`) |
| `cacheStaticBlockEntities` | `false` | Opt-in GPU vertex-buffer caching for closed chests & signs (including text) |
| `maxCacheMemoryMb` | `64` | Soft cap (MiB) for cached GPU vertex buffers; LRU eviction on overflow |
| `fastEntityTransforms` | `false` | Opt-in Phase 3 CPU fast path (nametag text-width LRU cache) |
| `benchStats` | `false` | Log cull and cache counters every 10 s |

All Phase 2/3 cached pipelines automatically disable when an Iris shader pack
is active (supporting both Iris 1.6.x and 1.7.x via reflection) and free all
GPU buffers on world disconnect and resource-pack reload.

## Building

Requires **JDK 17**.

```bash
# First time only (to generate the binary wrapper jar if absent):
gradle wrapper --gradle-version 8.8

./gradlew build test   # -> build/libs/nullengine-1.2.0.jar
```

GitHub Actions (`.github/workflows/build.yml`) automatically uses `./gradlew`
when `gradle/wrapper/gradle-wrapper.jar` is present and falls back to
`gradle/actions/setup-gradle@v4` (8.8) otherwise.

## Benchmarks

See [`scripts/README.md`](scripts/README.md) and [`docs/BENCHMARKS.md`](docs/BENCHMARKS.md).
Generate the 1.20.1 datapack with:

```bash
python3 scripts/gen_scene.py --build-datapack saves/Bench/datapacks/bench
```

## License & Clean-room

LGPL-3.0 — see [`LICENSE`](LICENSE). Clean-room statement: [`CLEANROOM.md`](CLEANROOM.md).
