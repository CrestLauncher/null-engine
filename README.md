# NULL Engine

**Nothing Unnecessary Loaded, Lazily.**

A clean-room, client-side **entity and block-entity rendering optimization mod for Minecraft Fabric (1.17.x – 26.x)**, built for **Crest Launcher**. Defaults are **lossless**—your game looks identical to vanilla out of the box—while opt-in presets let you push serious extra FPS in entity-heavy bases, farms, hubs, and crowded worlds.

> **100% client-side.** Never modifies chunks, saves, physics, mob AI, or server logic. Safe for singleplayer and multiplayer.

---

## What It Does

Minecraft spends a lot of frame time rendering entities, block entities, shadows, nametags, and particles that are tiny, redundant, hidden behind walls, or identical to hundreds of neighbors. NULL Engine cuts that wasted work in layers—cheapest checks first:

- **Per-frame snapshot (`FrameState`):** Captures camera position, `gameTime`, squared distance limits, Iris shader status, and projection math once per frame instead of recomputing `sqrt`, `tan`, and reflection checks on every entity.
- **Post-frustum entity culling:** Hooks after vanilla's frustum check so off-screen entities never waste extra work. Supports distance culling (players, named mobs, and glowing entities stay visible), sqrt-free subpixel culling, and opt-in voxel occlusion with a per-frame ray budget (`maxOcclusionRaysPerFrame`) so fast camera turns never hitch.
- **GPU vertex-buffer caching & hardware instancing (opt-in):** Caches resting armor stands, item frames, closed chests, and signs (including text) in GPU memory and draws identical copies in a single `glDrawArraysInstanced` call. Automatically disables itself when an Iris/Oculus shader pack is active and frees VRAM on disconnect or resource reload.
- **Shadow, nametag, particle & animation LOD:** Skip far blob shadows, deduplicate stacked shadows on the exact same spot, hide distant nametags (covering `EntityRenderer`, `LivingEntityRenderer`, and `ArmorStandRenderer`), cap particle spawn distance, cache nametag text widths, and snap sub-tick interpolation on far moving entities.

---

## Who It's For

- **Players in dense worlds & SMP hubs:** Armor-stand museums, giant storage rooms, trading halls, mob farms, and busy spawn areas where FPS tanks from entity draw calls.
- **Modpack & laptop users:** Anyone running integrated graphics or older CPUs who wants predictable frame times alongside **Sodium** (or Embeddium/Rubidium) and **Lithium**.
- **Creators & benchmarkers:** Built-in `benchStats` logging and reproducible scene scripts (`scripts/`) make it easy to measure exactly what was culled or cached without guessing.
- **Not a replacement for:** Chunk/terrain meshing mods like Sodium or shader loaders like Iris—NULL Engine complements them instead of fighting them.

---

## Quick Start & Presets

Install the JAR matching your Minecraft version from the release zip (`1.17.x.zip` – `26.x.zip`). On **1.20+**, open **Mods → NULL Engine → Config** (via ModMenu) and pick a preset—or edit `config/nullengine.json` directly:

| Preset | Best For | What It Turns On |
| --- | --- | --- |
| **Vanilla** | Zero visual change (default) | Lossless defaults; all distance limits off, caching off, subpixel culling on |
| **Balanced** | Everyday play, no pop-in | Entity/block caching, instancing, shadow dedup, region batching, fast text caching |
| **Turbo** | Maximum FPS in heavy areas | Everything in **Balanced** plus distance gates, animation LOD (`48m`), adaptive occlusion with a `96/f` ray cap (skipped if EntityCulling is installed) |

---

## Configuration (`config/nullengine.json`)

| Key | Default | Description |
| --- | --- | --- |
| `enabled` | `true` | Master switch for all optimizations |
| `maxEntityDistance` | `0.0` | Hide entities beyond this distance (blocks); `0` = vanilla |
| `maxNametagDistance` | `0.0` | Hide distant nametags; `0` = vanilla (named mobs & players exempt) |
| `maxShadowDistance` | `0.0` | Skip blob shadows beyond this distance; `0` = vanilla |
| `dedupShadows` | `false` | Draw only 1 shadow when entities overlap at the same spot |
| `maxBlockEntityDistance` | `0.0` | Skip distant block entities (beacons exempt); `0` = vanilla |
| `maxParticleDistance` | `0.0` | Skip spawning particles beyond this distance; `0` = vanilla |
| `subpixelCulling` | `true` | Drop distant entities smaller than `subpixelThresholdPx` on screen |
| `subpixelThresholdPx` | `0.5` | Subpixel threshold in framebuffer pixels |
| `occlusion` | `false` | Opt-in AABB occlusion against opaque full blocks only |
| `occlusionCacheTicks` | `4` | Ticks to cache per-entity occlusion results (`0` disables cache) |
| `maxOcclusionRaysPerFrame` | `128` | Max uncached occlusion checks per frame (`0` = unlimited) |
| `adaptiveOcclusion` | `true` | Auto-pause occlusion raycasts in open areas (< 5% hit rate) |
| `cacheStaticEntities` | `false` | Opt-in GPU buffer caching for resting armor stands & item frames |
| `entityInstancing` | `false` | Single-draw-call instancing for identical cached entities |
| `cacheStaticBlockEntities` | `false` | Opt-in GPU buffer caching for closed chests & signs |
| `blockEntityInstancing` | `false` | Instanced batching for identical cached block entities |
| `batchStaticRegions` | `false` | Track resting entities in spatial chunk regions |
| `maxCacheMemoryMb` | `64` | Soft VRAM cap (MiB) for cached GPU buffers with LRU eviction |
| `fastEntityTransforms` | `false` | LRU cache for nametag text widths |
| `entityAnimLodDistance` | `0.0` | Distance beyond which far moving entities snap sub-tick interpolation (`0` = off) |
| `asyncOcclusion` | `true` | Snapshot-on-main-thread / raycast-on-worker occlusion (EntityCulling absent only) |
| `tickCulling` | `false` | Opt-in: freeze animation sampling for far eligible entities (never skips entity ticks; players/vehicles/passengers/projectiles/bosses/named/glowing exempt) |
| `tickCullingDistance` | `0.0` | Tick-culling distance; `0` falls back to `entityAnimLodDistance` |
| `lodDistances` | `{}` | Per-type LOD distances by type id, e.g. `{"minecraft:zombie": 32.0}` |
| `lodWhitelist` | `[]` | Type ids exempt from tick/animation LOD and per-type overrides |
| `frameGovernor` | `false` | Opt-in: auto-scale LOD distances toward `governorTargetMs` (runtime-only, never overwrites saved settings) |
| `governorTargetMs` | `16.7` | Governor target frame time in ms |
| `benchStats` | `false` | Log `[bench]` cull and cache counters every 10 seconds |

> **Using EntityCulling or Iris?** If **EntityCulling** is installed, NULL Engine's occlusion and tick culling are **disabled at runtime automatically** (whatever the config says; saved settings are kept, and the config screen labels the toggle). If an **Iris/Oculus** shader pack is active, custom GPU caching automatically pauses to keep shaders rendering properly.

---

## Supported Versions & Release Pipeline

GitHub Actions (`.github/workflows/build.yml` + `build-series.yml`) builds **ascendingly** one series at a time. Each series starts only after the previous one passes and zips all its JARs into a single bundle:

`1.17.x.zip` → `1.18.x.zip` → `1.19.x.zip` → `1.20.x.zip` → `1.21.x.zip` → `26.x.zip`

| Series | Versions | Java | ModMenu UI |
| --- | --- | --- | --- |
| `1.17.x` | `1.17`, `1.17.1` | 16 | JSON config |
| `1.18.x` | `1.18` – `1.18.2` | 17 | JSON config |
| `1.19.x` | `1.19` – `1.19.4` | 17 | JSON config |
| `1.20.x` | `1.20` – `1.20.6` | 17 / 21 | Yes |
| `1.21.x` | `1.21` – `1.21.11` | 21 | Yes |
| `26.x` | `26.1` – `26.4.1` | 25 | Yes |

*(On `1.21.5+`, custom GPU geometry caching falls back to vanilla rendering (the GpuBuffer/RenderPass and submit-node APIs differ per version and have no stable caching hook yet); distance, subpixel, occlusion, nametag, particle, and shadow gates remain active where supported by the renderer. See `docs/BUNDLE.md` and `docs/TESTING.md`.)*

---

## Building From Source

Requires **JDK 17** (default target in `gradle.properties` is MC `1.20.1`).

```bash
# First time only (if gradle-wrapper.jar is absent):
gradle wrapper --gradle-version 8.8

./gradlew build test   # -> build/libs/nullengine-1.2.0.jar
```

To target another Minecraft version:

```bash
./gradlew build test -Pminecraft_version=1.21.1 -Pjava_version=21 -Pfabric_version=0.116.19+1.21.1 -Pmodmenu_version=11.0.5
```

---

## Benchmarks & Docs

- [`docs/ENGINE.md`](docs/ENGINE.md) — Engine architecture and pipeline design
- [`docs/BENCHMARKS.md`](docs/BENCHMARKS.md) — Methodology and expected savings
- [`scripts/README.md`](scripts/README.md) — Generate reproducible test scenes:

```bash
python3 scripts/gen_scene.py --build-datapack saves/Bench/datapacks/bench
```

---

## License & Clean-Room Statement

Licensed under **LGPL-3.0** — see [`LICENSE`](LICENSE). Written from scratch without copying or decompiling third-party client code — see [`CLEANROOM.md`](CLEANROOM.md).
