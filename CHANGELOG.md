# Changelog

## [Unreleased] — 1.1.0

- **Lossless defaults:** `maxEntityDistance` / `maxNametagDistance` now
  default to `0` (vanilla) instead of 96/64 — a stock install changes no
  pixels. Distance LOD is opt-in.
- **Subpixel culling (new, on by default):** entities projecting below
  0.5 px at ≥16 blocks are skipped (`subpixelCulling`,
  `subpixelThresholdPx`).
- **Occlusion correctness:** replaced the single centre `ClipContext`
  raycast (which hid things through glass/foliage and could cull
  partially-visible large entities) with an allocation-free voxel DDA
  against opaque full blocks only, sampling 3 points per entity and
  culling only when all are hidden. Entities >4 blocks skip occlusion.
- **Shadow distance gate** (`maxShadowDistance`) and **block-entity
  distance gate** (`maxBlockEntityDistance`, beacons exempt).
- **Exemptions:** players (any), named entities and glowing entities are
  never culled at any layer.
- **Allocation-free hot paths** (M3, partial): distance/subpixel/shadow/
  nametag/block-entity gates allocate nothing (component math instead of
  `Vec3` accessors); the occlusion DDA reuses one mutable block position.
- **Bench counters** (`benchStats`): per-layer cull counts logged every
  10 s; protocol in `docs/BENCHMARKS.md`. Pure cull math unit-tested.
- Config screen gains shadow/block-entity sliders and subpixel/bench
  toggles. Upgrading keeps existing distance values; new keys default off
  except subpixel culling on fresh installs.

## [1.0.0] - 2026-12-16

First release of NULL Engine — _Nothing Unnecessary Loaded, Lazily_ — for
Minecraft 1.20.1 (Fabric).

- **Distance culling (M1):** entities beyond `maxEntityDistance` (default 96
  blocks) are not rendered. The check runs at vanilla's render gate, so the
  model, nametag and shadow are all skipped together.
- **Nametag LOD (M2):** nametags beyond `maxNametagDistance` (default 64
  blocks) are skipped while the entity itself keeps rendering.
- **Occlusion culling (M4, opt-in):** when enabled, entities behind solid
  blocks are rejected using a camera-to-entity raycast. Off by default — it
  costs a raycast per entity and can hide things through glass/foliage.
- **In-game settings (M5):** ModMenu → NULL Engine → Config, with an enable
  toggle, entity-distance slider, nametag-distance slider and an occlusion
  toggle. Changes apply live; values persist to `config/nullengine.json`.
- The cull path is allocation-free in the common case (M3).
- Never culls the local player or the camera entity (third person, spectator,
  riding).