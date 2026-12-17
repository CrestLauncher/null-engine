# NULL Engine

**Nothing Unnecessary Loaded, Lazily.**

A clean-room, client-side **entity-rendering optimization mod for Minecraft
1.20.1 (Fabric)**. It reduces the cost of drawing entities — mobs, players,
items, armor stands, nametags and shadows — without changing how the game looks.

> Status: **1.1.0** — lossless defaults (subpixel culling on, all distances
> vanilla), opt-in distance/nametag/shadow/block-entity LOD, opaque-only
> occlusion culling, and bench counters. See [`docs/ENGINE.md`](docs/ENGINE.md)
> for the plan and [`docs/BENCHMARKS.md`](docs/BENCHMARKS.md) for how gains
> are measured (including the per-scene speedup ceiling).

## Why "NULL Engine"?

**N**othing **U**nnecessary **L**oaded, **L**azily — the design principle:
skip work for entities you cannot see, and defer what you do not need yet.

## Scope

| In scope (v1) | Out of scope (later) |
| --- | --- |
| Minecraft 1.20.1, Fabric | 26.x / newest 1.21.x (new render pipeline) |
| Entity culling + LOD | NeoForge / Forge / 1.8 |
| Config + toggle | Block/chunk rendering, shaders |

## Configuration

Open **Mods → NULL Engine → Config** in-game (via ModMenu), or edit
`config/nullengine.json` directly:

| Key | Default | Meaning |
| --- | --- | --- |
| `enabled` | `true` | Master switch for all optimizations |
| `maxEntityDistance` | `0.0` | Entities farther than this (blocks) are not rendered; `<= 0` restores vanilla |
| `maxNametagDistance` | `0.0` | Nametags farther than this are skipped; `<= 0` disables |
| `occlusion` | `false` | Opt-in occlusion culling vs opaque full blocks only (never glass/leaves); costs a voxel ray per sampled point |
| `maxShadowDistance` | `0.0` | Blob shadows beyond this are skipped; `<= 0` disables |
| `maxBlockEntityDistance` | `0.0` | Block entities (chests, signs, …) beyond this are skipped; `<= 0` disables; beacons exempt |
| `subpixelCulling` | `true` | Drop entities projecting below `subpixelThresholdPx` at ≥16 blocks |
| `subpixelThresholdPx` | `0.5` | Subpixel threshold in framebuffer pixels |
| `benchStats` | `false` | Log cull-decision counters every 10 s (see `docs/BENCHMARKS.md`) |

Defaults are lossless (distances off = vanilla). Players, the camera entity,
named entities and glowing entities are never culled; entities larger than
4 blocks skip occlusion.

Changes made in the in-game screen apply immediately; file edits need a restart.

## Building

Requires **JDK 17** and **Gradle 8.8** (no wrapper is committed yet).

```bash
gradle build          # -> build/libs/nullengine-<version>.jar
```

Generate a wrapper once locally if you want `./gradlew`:

```bash
gradle wrapper --gradle-version 8.8
```

CI builds every push via `.github/workflows/build.yml`.

## License

LGPL-3.0 — see [`LICENSE`](LICENSE).

## Clean-room

See [`CLEANROOM.md`](CLEANROOM.md). No third-party client code is copied or
decompiled; behaviour is derived from public documentation and our own
profiling.
