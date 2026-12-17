# Changelog

## 1.6.0
- Switched `StaticEntityRenderer`, `OcclusionCache`, and `EntityRegionCache` to fastutil primitive maps (`Int2ObjectOpenHashMap` / `Long2ObjectOpenHashMap`) and `fastIterator()` to eliminate boxed `Integer`/`Long` allocations in hot render loops.
- Added bounded `ObjectPool<T>` utility and pooled `PoseStack` baking in `StaticEntityRenderer`.
- Fixed coordinate wrapping in `ShadowDedupCache` (±512 Y / ±32,768 X/Z) using exact 2-`long` key arrays.
- Hooked up `Anim LOD` (`entityAnimLodDistance`) in `EntityRenderDispatcherMixin` to skip sub-tick interpolation on far non-player entities.
- Added `ParticleEngineMixin` and `maxParticleDistance` (`Particle dist` slider, default `0` = vanilla).
- Flushed instanced block entities before translucency in `LevelRendererMixin` (safe `require = 0` ordinal 1 hook).
- Made `NullEngineConfigScreen` mouse-wheel scrollable so all controls fit cleanly at 1080p GUI scale 4 (generic tooltips, no entity-specific wording).
- Added clean-room utilities: `SpatialHashGrid` (fastutil primitive spatial index) and `FastNoise` (2D simplex-style gradient noise).

## [1.2.0] — 2026-12-17

### Phase 1 — Fixes
- Fixed `OcclusionRay` to use Mojang 1.20.1 `BlockState.isSolidRender(level, pos)` instead of Yarn `isOpaqueFullCube`.
- Added `LivingEntityRendererMixin` and `ArmorStandRendererMixin` (sharing `NametagCullHelper` with `EntityRendererMixin`) so `maxNametagDistance` covers `LivingEntityRenderer` subclasses (including players and mobs) and armor stands.
- Upgraded occlusion culling to sample the AABB center, 8 inset corners, and 4 horizontal edge midpoints (short-circuiting on the first visible ray) with a bounded per-entity tick cache (`OcclusionCache`, `occlusionCacheTicks`).
- Added Gradle 8.8 wrapper scripts (`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.properties`) and updated `.github/workflows/build.yml` to run `build test` with wrapper fallback until `gradle-wrapper.jar` is committed.
- Triggered `CullStats.maybeLog` from block-entity and nametag gates so pure block-entity or player-only scenes emit `[bench]` summaries.

### Phase 2 — Cached GPU Rendering & Instancing
- Added `CachedGeometry`, `RecordingMultiBufferSource`, and LRU memory-capped `RenderCacheManager` (`maxCacheMemoryMb`, default 64 MiB).
- Added `StaticEntityRenderer` and `EntityCacheKey` for resting armor stands and item frames (with strict fallbacks for invisibility, glowing, hurt overlay, fire, wobble/movement, enchantment glint, filled maps, and custom non-vanilla renderers).
- Added `InstancedBatchQueue` and `LevelRendererMixin` to share a single VBO bind/state setup across identical resting entities (`entityInstancing`).
- Added `StaticBlockEntityRenderer` and `BlockEntityCacheKey` for closed chests and signs/hanging signs including front and back text (falling back on open/animating chests, sign edit screen, and custom renderers).
- Added `RenderCompat` detecting Iris 1.6.x and 1.7.x shader packs via reflection to disable the custom pipeline when shaders are active, plus Sodium 0.5.x detection.
- Wired world-disconnect and resource-pack reload listeners in `NullEngineClient` to close and free all GPU vertex buffers.
- Added per-feature toggles in `Config` and a two-column layout in `NullEngineConfigScreen` (all new rendering toggles default `false` for guaranteed vanilla visuals).

### Phase 3 — Moving Entities
- Added bounded LRU `NametagTextCache` (`fastEntityTransforms`, default `false`) to avoid redundant font width measurement for unchanged nametags; cleared on resource reload. Documented in-game `spark` profiling requirement before enabling by default.

### Phase 4 — Benchmarks
- Added `scripts/gen_scene.py` (with `--build-datapack` covering empty, 1k/5k/11k armor stands, chest+sign wall, mob farm, lobby proxy, occlusion, shadows, items).
- Added `scripts/analyze_frames.py` (p50, avg FPS, 1%/0.1% lows, p95/p99/p99.9, mean, stdev, CV%).
- Added `scripts/compare_benchmarks.py` (5+ run bootstrap CIs, ceiling `S_max`, `PENDING` / `PROVEN IMPOSSIBLE` / `INCONCLUSIVE` / `ACHIEVED` / `NOT ACHIEVED` verdicts).
- Added `scripts/README.md` runbook.

## [1.1.0]

- Lossless defaults (`maxEntityDistance` / `maxNametagDistance` default to `0`).
- Subpixel culling (on by default, 0.5 px at >=16 blocks).
- Shadow and block-entity distance gates, bench counters, and `CullMathTest`.

## [1.0.0] - 2026-12-16

- Initial release: distance culling, nametag LOD, opt-in occlusion, ModMenu config screen.