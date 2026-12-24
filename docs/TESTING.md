# NULL Engine — in-game testing guide

Exact steps for the two checks that cannot be automated in CI:

- **A.** Armor-stand cache-key fix, in a **release (remapped) jar**
- **B.** Vanilla vs bundle vs bundle + NULL, identical scenes

Full measurement protocol (scenes, floor/ceiling, gates):
[`BENCHMARKS.md`](BENCHMARKS.md). Scene generation:
[`../scripts/README.md`](../scripts/README.md). Bundle pins:
[`BUNDLE.md`](BUNDLE.md). Do not substitute dev `runClient` for A:
the bug being tested only exists in remapped production jars
(reflection-by-name is not remapped by Loom), so a dev run cannot
reproduce it.

---

## A. Armor-stand fix in a release jar

### A.1 Install

1. Take the CI/release jar for your Minecraft version
   (e.g. `nullengine-1.20.1.jar` from the `1.20.x` build artifact).
   Record its SHA-256.
2. Clean Fabric profile: Fabric Loader (version from the build log of
   that CI run) + Fabric API for that Minecraft version + the NULL jar.
   No other render mods.
3. Launch once, quit. Edit `config/nullengine.json`:
   `cacheStaticEntities: true`, `benchStats: true`
   (or open ModMenu → NULL Engine → **Balanced**, which enables the
   cache, then set `benchStats: true`).
4. Relaunch, create/load a flat world, cheats on.

### A.2 Build the test row (Minecraft 1.20.1 commands)

Summon six separate armor stands, 3 blocks apart in a line, all facing
you (`Rotation:[180f,0f]` faces south/+Z toward a player looking north;
adjust to your viewpoint — what matters is identical yaw within pairs):

```mcfunction
/kill @e[type=armor_stand]
/ summon armor_stand 0 -60 0 {Rotation:[180f,0f],NoGravity:1b,Invulnerable:1b}
/ summon armor_stand 3 -60 0 {Rotation:[180f,0f],NoGravity:1b,Invulnerable:1b,ArmorItems:[{},{},{id:"minecraft:leather_chestplate",Count:1b,tag:{display:{color:11546150}}},{}]}
/ summon armor_stand 6 -60 0 {Rotation:[180f,0f],NoGravity:1b,Invulnerable:1b,ArmorItems:[{},{},{id:"minecraft:leather_chestplate",Count:1b,tag:{display:{color:3887385}}},{}]}
/ summon armor_stand 9 -60 0 {Rotation:[180f,0f],NoGravity:1b,Invulnerable:1b,Pose:{RightArm:[0f,0f,-125f]}}
/ summon armor_stand 12 -60 0 {Rotation:[180f,0f],NoGravity:1b,Invulnerable:1b,ArmorItems:[{},{id:"minecraft:diamond_chestplate",Count:1b},{},{}]}
/ summon armor_stand 15 -60 0 {Rotation:[180f,0f],NoGravity:1b,Invulnerable:1b,ArmorItems:[{},{},{id:"minecraft:leather_chestplate",Count:1b,tag:{display:{color:11546150}}},{}],Pose:{RightArm:[0f,0f,-125f]}}
```

From west to east: plain, **red** leather, **blue** leather, plain but
right arm raised, diamond chestplate, red leather + arm raised.
On 1.20.5+ the `tag:{display:{color:...}}` form is replaced by data
components — place the dyed pieces by hand instead (creative
inventory: leather chestplate dyed red/blue), poses still via the
`Pose` NBT above.

### A.3 Check

1. `/tp @s 7 -58 6 180 0`, `F1` (hide HUD), screenshot. Stand 15 blocks
   back, then 40 blocks back (`/tp @s 7 -58 40 180 0`), screenshot again.
2. **Pass:** every screenshot shows six visibly distinct stands — red
   ≠ blue, raised arm raised, diamond ≠ leather. (Pre-fix behaviour on
   a remapped jar: stands render with whichever appearance was cached
   first.)
3. Live-change test: stand next to the red stand and run
   `/data modify entity @e[type=armor_stand,distance=..5,sort=nearest,limit=1] ArmorItems[2].tag.display.color set value 3887385`
   (1.20.1). Within a second the nearest red stand must turn blue —
   no stale cached appearance.
4. Pose-change test:
   `/data modify entity @e[type=armor_stand,distance=..5,sort=nearest,limit=1] Pose.RightArm set value [0f,0f,0f]`
   The raised arm must drop immediately.
5. Walk 100+ blocks away and back; teleport to the row again and
   repeat step 2's screenshot comparison.
6. Check `logs/latest.log` for `[bench]` lines: `eCacheHit` may grow
   (identical plain stands share), misses are expected on first sight
   of each distinct appearance. No exceptions mentioning
   `EntityCacheKey`/`EntityKeyAccess`.
7. Repeat step 2 with `cacheStaticEntities: false`: output must be
   identical (vanilla fallback sanity).

Record: jar SHA-256, Minecraft/Fabric versions, screenshots, and the
pass/fail of steps 2–5.

---

## B. Vanilla vs bundle vs bundle + NULL (identical scenes)

Measure **average FPS, 1% lows, and frame-time percentiles** for three
configs in the *same* scene. Follow `BENCHMARKS.md` §1 (fixed rig,
settings, world, camera) — the short version:

### B.1 Freeze everything except the mod list

- Same machine, power plugged in, same Java, fullscreen 1920×1080
  (one fixed resolution), VSync off, framerate unlimited,
  render/simulation distance 12, FOV 70, clouds off, particles
  minimal, entity shadows **on**, no resource pack, no shaders.
- Same world copy: superflat seed `12345` (1.20.1) with the bench
  datapack from `scripts/gen_scene.py`
  (`python3 scripts/gen_scene.py --build-datapack saves/Bench/datapacks/bench`),
  imported fresh for every config.
- Camera fixed per scene, e.g. spectator `/tp @s 0 -60 0 0 0`, HUD
  hidden (F1), F3 closed during capture.

### B.2 The three configs (edit only `mods/` between runs)

1. **Vanilla** — Fabric Loader + Fabric API only.
2. **Bundle** — plus the pinned Sodium, Lithium, FerriteCore,
   ImmediatelyFast, ModernFix from `docs/BUNDLE.md` for your
   Minecraft version. (Run EntityCulling as a separate 2b row if you
   want it: bundle + EntityCulling. NULL auto-disables its occlusion
   and tick culling then — that is expected, note it in the report.)
3. **Bundle + NULL** — bundle plus the NULL jar for your version,
   with an explicitly recorded profile: either the **Balanced**
   preset (lossless: caching/instancing only) or **Turbo**
   (additionally distance gates at 96 m / anim LOD 48 m / async
   occlusion). Never compare "bundle" against an unnamed NULL config.

Re-copy the world and `options.txt` before each config; restart the
game between configs (never swap mods in a running client).

### B.3 Scenes and capture, per config

For each scene function below: reload the datapack, build the scene,
teleport to the fixed camera, warm up 60 s (120 s for the 11k scene),
then capture 60 s of frame times (PresentMon on Windows, MangoHud /
`--timed` capture on Linux — same tool for every config):

```mcfunction
/reload
/function bench:clear
/function bench:reset_blocks
/function bench:stands_11k
/tp @s 0 -60 0 0 0
```

Scenes (from `scripts/README.md`): `bench:stands_11k`,
`bench:mob_farm`, `bench:chests_signs_wall` (or a smaller stand-in you
actually have hardware for — state which). Repeat each capture 3×
(screening) or 5× (publishable), interleaving configs
(V, bundle, bundle+NULL, bundle, V, …) so thermal drift doesn't
masquerade as a mod effect.

Analyze with the repo scripts and record per config × scene:
**average FPS, 1% low FPS, 0.1% low, median/p95/p99 frame time**
(e.g. `python3 scripts/analyze_frames.py <capture>.csv --json`,
then `python3 scripts/compare_benchmarks.py runs/summary.json`).

### B.4 Report format

One table per scene: rows = the three configs (exact jar versions +
SHA-256, NULL profile), columns = avg FPS, 1% low, 0.1% low,
p50/p95/p99 frame ms, plus machine/game settings header from
BENCHMARKS.md §1. Publish the raw capture CSVs, not just averages.
No number in the report may come from a different scene, camera,
resolution, or mod list than the row it sits in.
