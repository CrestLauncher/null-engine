# NULL Engine — progress

Updated after each task. Commit after each task when git is available.

## Done
- (start) Read README.md, CLEANROOM.md, docs/ENGINE.md, build.gradle, src/main + src/era* layout. No prior PROGRESS.md.

## In progress
- Task 1: Cache keys — remove reflection from EntityCacheKey, per-era direct calls, tests.

## Remaining
- Task 2: EntityCulling loaded => runtime-disable NULL occlusion + tick culling; show in config screen.
- Task 3: Async occlusion (snapshot main thread, raycast worker), no unsafe world access/shared scratch, brief reuse, fail-open, clean shutdown.
- Task 4: Tick culling + per-type LOD (opt-in), exemptions (players/vehicles/passengers/projectiles/bosses/named/glowing), per-type distances + whitelist, no position snap/desync.
- Task 5: Frame-time governor (opt-in), target frame time, limits/smoothing/hysteresis, never overwrites saved settings.
- Task 6: Cached rendering 1.21.5+ incl. 26.x using current rendering API; keep shader fallback.
- Task 7: docs/BUNDLE.md compatible pinned bundle per MC version (official sources, licenses, gaps marked).
- Task 8: Testing guide (armor-stand release-jar check; vanilla vs bundle vs bundle+NULL identical scenes, avg FPS / 1% lows / frame times).

## Unverified / blocked
- Local JDK is 25 only; oldest series (1.17–1.19, Java 16/17 + old Loom/Gradle) may not build locally — CI is source of truth there.
- No in-game testing done in this run; anything needing a running client is listed as unverified.
