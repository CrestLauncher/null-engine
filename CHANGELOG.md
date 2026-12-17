# Changelog

## [1.2.0]

### Performance Improvements
- Replaced boxed `Integer` and `Long` keys in `StaticEntityRenderer`, `OcclusionCache`, and `EntityRegionCache` with fastutil primitive maps (`Int2ObjectOpenHashMap` and `Long2ObjectOpenHashMap`), using `fastIterator()` to reduce allocations in hot rendering loops.
- Added a bounded `ObjectPool<T>` utility and pooled `PoseStack` instances during static entity baking.
- Added `StaticEntityRenderer` and `EntityCacheKey` to cache resting armor stands and item frames, with strict fallbacks for animations, overlays, invisibility, movement, enchantment glint, filled maps, and custom renderers.
- Added `InstancedBatchQueue` to batch identical resting entities and share VBO bindings and rendering state setup.
- Added `StaticBlockEntityRenderer` and `BlockEntityCacheKey` to cache closed chests, signs, and hanging signs, including front and back text.
- Added `CachedGeometry`, `RecordingMultiBufferSource`, and an LRU-based `RenderCacheManager` with configurable memory limits.
- Added bounded `NametagTextCache` to avoid redundant font-width calculations for unchanged nametags.

### Rendering Optimizations
- Improved occlusion culling by sampling entity AABB centers, eight inset corners, and four horizontal edge midpoints, stopping at the first visible ray.
- Added bounded per-entity occlusion caching through `OcclusionCache` and the `occlusionCacheTicks` setting.
- Connected `Anim LOD` (`entityAnimLodDistance`) to skip sub-tick interpolation for distant, non-player entities.
- Added configurable particle distance culling through `maxParticleDistance`.
- Added shadow and block-entity distance culling.
- Added subpixel culling, enabled by default, with a 0.5-pixel threshold at distances of 16 blocks or greater.
- Flushed instanced block entities before the translucency rendering pass.
- Extended nametag distance culling to living entities, including players and mobs, as well as armor stands.
- Fixed coordinate wrapping in `ShadowDedupCache` using exact two-`long` key arrays.

### Compatibility & Resource Management
- Added `RenderCompat` to detect Iris 1.6.x and 1.7.x shader packs through reflection and disable the custom rendering pipeline when shaders are active.
- Added Sodium 0.5.x detection.
- Registered world-disconnect and resource-pack reload listeners to properly release cached GPU vertex buffers.
- Added safe fallbacks for animating chests, sign-edit screens, and custom block-entity renderers.
- Fixed `OcclusionRay` to use Mojang's 1.20.1 `BlockState.isSolidRender(level, pos)` API.

### Configuration & Interface
- Added individual configuration toggles for the new rendering optimizations.
- Redesigned `NullEngineConfigScreen` with a two-column layout.
- Made the configuration screen mouse-wheel scrollable to accommodate all controls at higher GUI scales.
- Added configurable cache memory limits through `maxCacheMemoryMb` (default: 64 MiB).
- Added `fastEntityTransforms` for cached nametag measurements (disabled by default).
- Kept all new rendering optimizations disabled by default where necessary to preserve vanilla visuals.
- Preserved lossless defaults for `maxEntityDistance` and `maxNametagDistance` (both default to `0`).

### Benchmarking & Testing
- Added `scripts/gen_scene.py` to generate benchmark scenes, including armor stand stress tests, chest and sign walls, mob farms, lobby proxies, occlusion, shadows, and item-heavy scenes.
- Added `scripts/analyze_frames.py` to analyze frame-time data, including p50, average FPS, 1% and 0.1% lows, p95/p99/p99.9, mean, standard deviation, and coefficient of variation.
- Added `scripts/compare_benchmarks.py` with bootstrap confidence intervals, performance ceilings, and automated benchmark verdicts.
- Added `CullStats.maybeLog` calls to block-entity and nametag culling gates to ensure benchmark summaries are generated in block-entity-only and player-only scenes.
- Added `CullMathTest` and expanded culling-related testing.
- Added `scripts/README.md` with benchmarking instructions.
- Documented the requirement to use in-game `spark` profiling before enabling `fastEntityTransforms` by default.

### Build System
- Added Gradle 8.8 wrapper scripts and configuration.
- Updated `.github/workflows/build.yml` to run `build test` using the wrapper, with a fallback for environments where `gradle-wrapper.jar` is not yet committed.

---

## [1.0.0] - 2026-12-16

- Initial release featuring distance culling, nametag LOD, opt-in occlusion culling, and a ModMenu configuration screen.