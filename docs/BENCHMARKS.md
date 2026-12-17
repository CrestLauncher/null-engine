# NULL Engine — benchmark protocol (Minecraft 1.20.1, Fabric)

Status: measurement protocol for NULL Engine **1.1.0**. Companion to
[`ENGINE.md`](ENGINE.md) §9–10. This document is deliberately stricter than a
"run around and look at F3" test: it defines the floor, the ceiling, the scenes,
the capture method, the gates, and the report format.

> **The one rule.** Every number in a comparison must come from the same
> machine, the same Minecraft/Fabric/mod versions, the same settings, the same
> world copy, and the same camera path. If any of those changes, the old
> baseline is invalid. Re-measure it.

> **What 1.1.0's defaults mean.** All distance gates default to `0` (vanilla),
> occlusion is off, and only **subpixel culling** is on. At 1080p / FOV 70° the
> projection math in §2.5 predicts that no tracked entity is small enough to be
> subpixel, so the **lossless default profile is expected to be at parity with
> vanilla**. Lunar-class gains require an **opt-in** distance/occlusion/shadow/
> block-entity profile, which is lossy by construction. This protocol keeps
> those two claims separate; do not mix them.

---

## 0. Run sheet (short version)

1. Freeze the rig: power plan, thermals, background apps, resolution, refresh
   rate, Java, mod jars. Record all of it.
2. Build the flat benchmark world, install the datapack, run the scene
   functions, and teleport to the scene camera.
3. Warm up 60 s (120 s for 11k / block-entity scenes). Confirm TPS 20, stable
   chunk count, and no FPS cap.
4. Capture 60 s of frame times with PresentMon (or RTSS/MangoHud). Repeat
   3× for screening, 5× for a publishable claim. Interleave configs.
5. Measure the **floor** in the same scene: kill the entities (total floor)
   and/or set NULL to `maxEntityDistance: 0.01` with `subpixelCulling: false`
   (render floor).
6. Compute median frame time, average FPS, 1% and 0.1% lows, and
   `S_max = T_baseline / T_floor`.
7. Reject any k× claim with `k > S_max`. Then run the visual and per-layer
   gates. Publish raw runs, not just the summary.

---

## 1. Principles

### 1.1 Controlled variables

| Variable | Requirement | Record |
| --- | --- | --- |
| Machine | Same physical machine for every config. No hardware, BIOS, or driver changes mid-matrix. | CPU, GPU, RAM, motherboard, OS build, driver version |
| Game | Minecraft **1.20.1**, same Fabric Loader, Fabric API, Sodium, and NULL jar. | `git rev-parse HEAD`, jar SHA-256, `latest.log` header |
| Java | Same vendor, major version, and JVM flags. | `java -version`, full command line |
| Settings | Same `options.txt`, Sodium config, resource packs, shaders off unless stated. | Copy of `options.txt`, `sodium-options.json` |
| World | Same world copy or seed, same gamerules, same chunks loaded, same time/weather. | World zip SHA-256, `server.properties`, gamerule dump |
| View | Same camera position/rotation; no mouse movement; HUD hidden; F3 closed during capture. | `tp` command, screenshot of F3 before capture |
| Server | Dedicated localhost server preferred; if integrated, use it for every config and say so. | `server.properties`, TPS, view/simulation distance |
| Capture | Same tool, same duration, same warmup, same start/stop procedure. | Tool version, CSV files, command line |

**Fixed video settings (headline matrix):**

- Fullscreen, **1920×1080** (or one fixed resolution for the whole matrix).
- Render distance **12**, simulation distance **12**.
- Graphics **Fancy**, smooth lighting on, entity shadows **on** (shadows are
  part of what NULL can cull; do not silently disable them).
- Clouds **off**, particles **minimal**, biome blend **0**, view bobbing **off**,
  dynamic FOV **off**, FOV **70**, GUI scale **2**.
- VSync **off**, Max Framerate at its highest value. In vanilla 1.20.1 the
  slider tops out at 260; if your build exposes "Unlimited", use it. Verify with
  PresentMon that no cap is active.
- No shaders, no resource pack, no OptiFine. Sodium is a separate row, not part
  of "vanilla".
- Hide the HUD with **F1** for screenshots and captures. Do not leave F3 open:
  the debug overlay itself changes frame time.

**View path:** use spectator mode and an exact teleport, for example:

```mcfunction
/gamemode spectator
/tp @s 0 -60 0 0 0
```

Yaw `0` faces south (`+Z`), pitch `0` is horizontal. The scene generator below
places every entity in front of that camera. Do not move the mouse, do not
sprint/fly, and do not open inventory. Record the exact `tp` line in the report.

### 1.2 Metrics

Capture a **frame-time series** `t_i` in milliseconds. Report:

- **p50 frame time** (median) — primary central metric.
- **Average FPS** = `1000 / mean(t_i)` (equivalently frames / elapsed time).
- **1% low** = `1000 / mean(worst 1% of frame times)`.
- **0.1% low** = `1000 / mean(worst 0.1% of frame times)`.
- **p95 / p99 / p99.9 frame time** — tail shape; useful when lows disagree.

Definitions matter. "1% low" here means the mean of the slowest 1% of frame
times, converted to FPS — not the 99th percentile frame time, and not the mean
of per-frame instantaneous FPS. State which definition you used if you compare
with another tool.

**Never report average FPS alone.** A config can raise the average while making
stutter worse; a config can lower the average slightly while fixing the tail.
The 1% and 0.1% lows are the point of an entity-culling mod in dense scenes.
Also never compare a median from one run with an average from another.

### 1.3 Warmup, duration, repetition

- Launch the client, join the world, run the scene, teleport, then **wait 60 s**
  without input. For 11k entities or block-entity remesh scenes, wait **120 s**.
  This covers chunk upload, entity tracking, JIT, and GC settling.
- Before capture: `/spark tps` (or F3) must show **20.0 TPS**; the F3 chunk
  count must be stable; the entity count must match the scene.
- Capture **60 s** after warmup. Do not trim arbitrarily; if you trim, trim the
  same first/last 2 s from every run and say so.
- **3 repetitions** per config for screening; **5** for a claim you publish.
  Interleave configs (A/B/A/B…, or a randomized Latin square) so thermal drift
  and background updates do not favor one config.
- Use the **median of the per-run medians**, and report the interquartile range
  (IQR) or 95% bootstrap CI. Do not pool all frames from all runs into one
  sample unless you also report per-run values.
- Discard a run only for a documented cause (crash, Windows update, thermal
  throttle, accidental mouse movement). Never discard a slow run just because
  it is inconvenient.

### 1.4 Capture conditions

- **Uncapped:** VSync off, max framerate at maximum, fullscreen. If the floor
  scene hits the cap, the measured floor frame time is too long and `S_max` is
  an underestimate. Raise resolution or render distance **for the whole matrix**
  until the floor is below the cap, or report the result as a lower bound.
- **No throttling:** laptop plugged in, performance power plan, GPU fans
  normal, ambient temperature recorded. Monitor GPU clock/temperature/power
  with Afterburner or `nvidia-smi`; discard runs with clock drops.
- **No background load:** close browsers, Discord overlay, OBS, Steam overlay,
  launchers, and indexers. Disable Windows Game Mode or keep it identical for
  every config; record which.
- **Same start state:** restart the client between configs (or at least reload
  the world) so config files are read from disk, then warm up again. The NULL
  config screen applies changes live, but file edits need a restart; prefer a
  clean restart for benchmark runs.
- **Autosave:** on a dedicated server, `/save-off` during capture and
  `/save-on` afterward, or keep autosave on for every config. Do not mix.

---

## 2. The floor and the theoretical ceiling

### 2.1 Definitions

Let:

- `T_B` = median frame time of the **baseline** config `B` (vanilla, Sodium,
  the NULL base profile, or Lunar Turbo).
- `T_floor` = median frame time with entity work removed, in the **same scene,
  camera, chunks, time, weather, and settings**.
- `FPS_empty = 1000 / T_floor`.
- `S_max(B) = T_B / T_floor = FPS_empty / FPS_B` (with FPS values derived from
  the same metric; ratios of medians and ratios of average FPS are close but
  not identical — state which you used).

The prompt's `T_Lunar` is the special case `B = Lunar Turbo`. The ceiling is
**per scene and per baseline**; it is not a global property of the mod.

A **k× win over baseline B** means:

```
FPS_mod >= k * FPS_B
```

Since no config can exceed the empty-entity floor:

```
FPS_mod <= FPS_empty
=> FPS_B <= FPS_empty / k          (necessary condition)
=> T_B  >= k * T_floor
=> S_max >= k
```

So: **if `S_max < k`, the k× claim is physically impossible** regardless of
implementation quality. If `S_max >= k`, the claim is possible but not proven;
you still have to measure it. The prompt's condition
`FPS_Lunar <= FPS_empty / k` is exactly this test with `B = Lunar`.

### 2.2 Three floors (do not confuse them)

| Floor | How to produce it | What it removes | Use |
| --- | --- | --- | --- |
| `T_floor_total` | `/kill @e[type=!player]` (or the scene clear function) | Entity ticking **and** entity rendering | Absolute upper bound; optimistic on an integrated server because the server tick also gets cheaper |
| `T_floor_render` | NULL with `maxEntityDistance: 0.01`, `subpixelCulling: false`, all other distances `0`, `occlusion:false` | Entity rendering only; entities still tick on the server | Correct ceiling for a render-only mod such as NULL |
| `T_floor_block` | `maxBlockEntityDistance: 0.01` with entity distance also `0.01`, or fill the block entities with air | Block-entity rendering | Ceiling for the chest scene; NULL's block-entity gate can target this |

**Important:** `maxEntityDistance: 0` means **vanilla**, not "no entities"
(`CullMath.exceedsDistanceSq` treats `<= 0` as "no limit"). Use a tiny positive
value such as `0.01` for the render floor. The in-game slider rounds to an
integer and cannot set `0.01`; edit `config/nullengine.json` and restart.

`T_floor_total` removes server tick cost too. On a singleplayer/integrated
server that can make the client frame time look better than any render-only mod
can achieve. For a render-only claim, use `T_floor_render` as the primary
ceiling and report `T_floor_total` as the absolute bound. On a dedicated
localhost server the difference is smaller; still report both.

### 2.3 Measuring the floor

For a scene that is already built and warm:

```mcfunction
# total floor: no entities at all (the player/camera entity remains)
/function bench:clear
# wait 15 s for the client entity list and chunk state to settle
# capture 60 s
# restore the scene
/function bench:stands_11k
```

For the render floor, stop the client, write:

```json
{
  "enabled": true,
  "maxEntityDistance": 0.01,
  "maxNametagDistance": 0.0,
  "occlusion": false,
  "maxShadowDistance": 0.0,
  "maxBlockEntityDistance": 0.0,
  "subpixelCulling": false,
  "subpixelThresholdPx": 0.5,
  "benchStats": false
}
```

to `config/nullengine.json`, restart, join the same scene, wait 15 s, capture.
Verify with F3 that the entity count is still the full scene total but the
rendered count is essentially just the player; if the count dropped, you killed
entities instead of culling rendering. Restore the normal config afterward.

**Exemptions affect the render floor.** Players (including other clients),
named entities, and glowing entities are never culled by the gates, so
`maxEntityDistance: 0.01` does **not** remove them. Use `T_floor_render` only in
single-client scenes with plain, unnamed entities. For the lobby/named scenes
use `T_floor_total` (kill), or strip names for a separate floor run and say so.

For the chest scene, `bench:clear` does **not** remove block entities. Use a
separate `T_floor_block` run with the chest wall filled with air, or with
`maxBlockEntityDistance: 0.01` (and entity distance `0.01` to remove entity
confounds). Report `S_max` against the entity floor and the block floor
separately; a NULL entity cull cannot beat the block floor.

### 2.4 Judging a 2× / 3× claim

1. Measure `T_B` and `T_floor` in the same scene and settings. Use medians.
2. Compute `S_max = T_B / T_floor`.
3. If `S_max < k` (or the CI upper bound is below `k`), reject the claim as
   impossible.
4. If `S_max >= k`, measure `T_mod`. The point estimate passes if
   `T_mod <= T_B / k`; a publishable claim also needs the 95% CI of the speedup
   to exclude `k` (or at least report the CI and do not overstate).
5. Check the 1% and 0.1% lows separately. A 2× average win with unchanged lows
   is not a 2× entity-culling win; it may just be a faster average with the same
   stutter.
6. State the baseline and the **profile**. A 2× win over **vanilla** is not a
   2× win over **Lunar Turbo**, and a 2× win with the opt-in LOD profile is not
   a 2× win with the lossless default profile. Compute `S_max(V)`,
   `S_max(Lunar)`, and `S_max(default)` separately and never mix their numbers.

Empty scene: `T_B ≈ T_floor`, so `S_max ≈ 1.0`. **A 2× claim in an empty world
is impossible by definition.** The empty scene is an overhead gate, not a
speedup scene.

### 2.5 Subpixel sanity (the only default-on optimization)

NULL's default profile enables `subpixelCulling` at `subpixelThresholdPx: 0.5`.
The implementation uses the pinhole projection:

```
h_px ≈ worldSize * viewportHeightPx / (2 * distance * tan(verticalFov / 2))
worldSize = max(entity.bbWidth, entity.bbHeight)
```

At 1920×1080, FOV 70°:

| Entity | Bbox size | Distance | Projected height |
| --- | --- | --- | --- |
| Armor stand | 1.975 | 93 | ~16 px |
| Cow | 1.4 | 65 | ~17 px |
| Villager | 1.95 | 45 | ~33 px |
| Item entity | 0.25 | 96 | ~2.0 px |
| Item entity | 0.25 | 160 | ~1.2 px |
| Small projectile | 0.25 | 160 | ~1.2 px |

To fall below **0.5 px**, a 0.25-block entity would need to be farther than
about **386 blocks** at 1080p/70° (a 0.5-block entity: about 771 blocks); item
entities are only tracked to 96 blocks and armor stands/cows/villagers to 160.
**Prediction: the default subpixel gate culls nothing at 1080p/70°, so the
default profile is pixel-identical and gives no measurable gain.** Verify with
`benchStats` (§4.2): the 10-second log should show `subpixel=0` in every standard
scene. If it is nonzero, record the resolution, FOV, entity type, and distance —
the prediction is wrong or the scene contains an unusually small bbox.

A gate that culls nothing is not necessarily free: the projection is still
computed per entity. Compare `S+NEdefault` with `S+NEbase` on `stands_11k`; if
the default profile is more than 2% slower, the subpixel check is a measurable
regression even with zero culls. That is exactly what G3 is for.

At lower resolutions or wider FOV the threshold can trigger: at 854×480 / FOV
110°, a 0.25-block item at 96 blocks is about 0.45 px and *would* be culled.
That is a separate diagnostic matrix, not the headline 1080p result. The
default profile's "lossless" claim depends on this gate being a no-op at the
tested resolution; state the resolution and FOV in every report.

---

## 3. Scenes

### 3.0 Common world and datapack setup

Create a **superflat** world (default flat preset, structures off, seed
`12345`, cheats on), or a dedicated server with:

```properties
level-type=minecraft:flat
generate-structures=false
level-seed=12345
spawn-monsters=false
spawn-animals=false
spawn-npcs=false
view-distance=12
simulation-distance=12
entity-broadcast-range-percentage=100
online-mode=false
sync-chunk-writes=false
```

In the world, run once:

```mcfunction
/gamemode spectator
/gamerule doDaylightCycle false
/gamerule doWeatherCycle false
/gamerule doMobSpawning false
/gamerule randomTickSpeed 0
/gamerule doFireTick false
/gamerule mobGriefing false
/gamerule keepInventory true
/time set 6000
/weather clear
/difficulty peaceful
/forceload add -112 -112 112 112
/tp @s 0 -60 0 0 0
```

`/forceload add` takes **block** coordinates and loads the 15×15 chunks from
chunk −7 to +7 (225 chunks, under the 256-chunk command limit). The 11k
"beyond 96" scene reaches chunk ~9; the server's view distance of 12 loads it,
so forceloading is for tick stability, not for rendering.

Datapack layout for 1.20.1:

```text
saves/Bench/datapacks/bench/
├── pack.mcmeta
└── data/bench/functions/
    ├── clear.mcfunction
    ├── reset_blocks.mcfunction
    ├── wall.mcfunction
    ├── chests.mcfunction
    ├── chests_far.mcfunction
    ├── stands_1k.mcfunction
    ├── stands_5k.mcfunction
    ├── stands_11k.mcfunction
    ├── stands_11k_far.mcfunction
    ├── cows_1k.mcfunction
    ├── occlusion_2k.mcfunction
    ├── shadows_2k.mcfunction
    ├── items_5k.mcfunction
    └── lobby_*.mcfunction
```

`pack.mcmeta` (1.20.1 data pack format is 15):

```json
{
  "pack": {
    "pack_format": 15,
    "description": "NULL Engine benchmark scenes"
  }
}
```

**Commands inside `.mcfunction` files have no leading slash.** Chat commands
do. Example `clear.mcfunction`:

```mcfunction
kill @e[tag=bench]
```

Run `/reload` after adding or editing the pack, then `/function bench:stands_11k`.
The 11k function has ~11k commands; the default
`maxCommandChainLength` (65536) is sufficient. Do not change it for one config
only.

`reset_blocks.mcfunction` should clear the scene blocks between runs:

```mcfunction
fill -30 -60 20 30 -40 21 minecraft:air
fill -12 -60 10 12 -21 10 minecraft:air
fill -12 -60 50 12 -21 50 minecraft:air
```

`wall.mcfunction` builds the occlusion wall; `chests.mcfunction` and
`chests_far.mcfunction` build the two block-entity walls (see §3.7–3.8).

### 3.1 The camera-aligned wedge generator

The scenes below place entities in a **wedge** in front of the camera: all
points satisfy `3 <= r <= r_max`, `|angle from +Z| <= 33°`, with `r_max <= 93`
for "within 96" scenes. With the camera at `(0, -60, 0)`, yaw `0`, every entity
is in front of the camera and inside a 70° FOV (33° < 35° half-angle), and
within 96 blocks. This avoids the common mistake of building a square grid
whose near corners are behind the camera or whose far corners are outside the
tracking range.

Use the generator in [Appendix A](#appendix-a-scene-generator). Example
invocations (run from the datapack's `functions` directory):

```bash
python3 gen_scene.py --preset stands --count 1000  --rmin 3 --rmax 93  > stands_1k.mcfunction
python3 gen_scene.py --preset stands --count 5000  --rmin 3 --rmax 93  > stands_5k.mcfunction
python3 gen_scene.py --preset stands --count 11025 --rmin 3 --rmax 93  > stands_11k.mcfunction
python3 gen_scene.py --preset stands --count 11025 --rmin 100 --rmax 145 > stands_11k_far.mcfunction
python3 gen_scene.py --preset cows   --count 1000  --rmin 5 --rmax 65  > cows_1k.mcfunction
python3 gen_scene.py --preset stands --count 2000  --rmin 28 --rmax 90 > occlusion_2k.mcfunction
python3 gen_scene.py --preset stands --count 2000  --rmin 40 --rmax 90 > shadows_2k.mcfunction
python3 gen_scene.py --preset items  --count 5000  --rmin 60 --rmax 95 --y -59.5 > items_5k.mcfunction
python3 gen_scene.py --preset villagers    --count 200 --rmin 5 --rmax 45 > lobby_villagers.mcfunction
python3 gen_scene.py --preset named-stands --count 200 --rmin 4 --rmax 50 > lobby_stands.mcfunction
python3 gen_scene.py --preset items        --count 500 --rmin 3 --rmax 35 --y -59.5 > lobby_items.mcfunction
```

The generator prints the **actual** count to stderr (ring rounding means it is
not exact). Reference output for the commands above: 1008, 5033, 10953, 11017,
998, ~2000, ~2000, ~5000, 198, 207, 518. Record your actual counts; do not
label a run "11k" if the function summoned 10,953 — say "10,953 (target 11k)".

Entity tracking ranges matter. In 1.20.1, armor stands, cows, and villagers use
a 10-chunk (160-block) client tracking range; item entities use 6 chunks (96
blocks). Keep scenes inside those ranges and verify the F3 total entity count.
If the total is lower than expected, the server is not sending them; fix the
scene before benchmarking.

### 3.2 Scene table

"Default effect" = shipped 1.1.0 defaults (all distances `0`, occlusion
`false`, subpixel on). "Opt-in test" = the row that actually exercises a layer.
"Lossless?" refers to the **default** profile; opt-in profiles are lossy unless
stated.

| ID | Scene | Count (reference) | Default effect | Opt-in test | Lossless at default? |
| --- | --- | --- | --- | --- | --- |
| `empty` | Empty flat world | 0 | None; overhead control | — | Yes |
| `stands_1k` | Armor stands, within 96 | 1,008 | Distance off; subpixel no-op (large) | `S+NEdist96` (no-op within 96) | Yes |
| `stands_5k` | Armor stands, within 96 | 5,033 | Same | `S+NEdist96` (no-op) | Yes |
| `stands_11k` | Armor stands, within 96 | 10,953 | Same | `S+NEdist96` (no-op) | Yes |
| `stands_11k_far` | Armor stands, 100–145 | 11,017 | Distance off; subpixel no-op (~15 px) | **`S+NEdist96`** | Yes (default) / No (opt-in) |
| `cows_1k` | 1,000 cows, within 65 | 998 | Distance off; subpixel no-op | `S+NEdist96` far variant | Yes |
| `occlusion_2k` | 2,000 stands behind solid wall | ~2,000 | Occlusion off | **`S+NEocc`** | Yes |
| `chests_1k` | 1,000 chests at 10 blocks | 1,000 blocks | Block-entity distance off | `S+NEbe` threshold 5 | Yes (default) / No (opt-in) |
| `chests_1k_far` | 1,000 chests at 50 blocks | 1,000 blocks | Block-entity distance off | **`S+NEbe32`** | Yes (default) / No (opt-in) |
| `lobby_900` | 200 villagers + 500 items + 200 named stands | ~900 | Distance off; named stands exempt | `S+NEtag32` does **not** affect named stands | Yes (default) |
| `nametag_players` | Second client's player tag at 40 blocks | 1 player | Nametag distance off | **`S+NEtag32`** (other players only) | Yes (default) / No (opt-in) |
| `shadows_2k` | 2,000 stands at 40–90 | ~2,000 | Shadow distance off | **`S+NEshadow32`** | Yes (default) / No (opt-in) |
| `items_5k` | 5,000 items at 60–95 | ~5,000 | Subpixel on (likely no-op at 1080p) | **`S+NEsubpixel`** / threshold 2.0 diagnostic | Yes (default) / No (diagnostic) |

### 3.3 Empty flat world (`empty`)

Purpose: overhead gate and the `S_max ≈ 1` control. No entities at all.

```mcfunction
/function bench:clear
/tp @s 0 -60 0 0 0
```

Wait 60 s. F3 should show essentially one entity (the player/camera) and a
stable chunk count. Capture. This is both `T_B` and `T_floor_total`; the render
floor is also this scene (there is nothing to cull), so `S_max` is ~1.00.

What it tests: the mod must not cost anything when there is nothing to cull.
A 2% median regression here fails the release gate even if every entity scene
looks faster.

### 3.4 Armor stands (`stands_1k`, `stands_5k`, `stands_11k`)

Plain armor stands are the canonical stress: thousands of model parts, shadows,
and (if named) labels. Use **plain** stands for the primary runs; armor items
are an optional extra-cost variant.

```bash
python3 gen_scene.py --preset stands --count 11025 --rmin 3 --rmax 93 > stands_11k.mcfunction
```

Then:

```mcfunction
/function bench:clear
/function bench:stands_11k
/tp @s 0 -60 0 0 0
```

All stands are within 93 blocks, in front of the camera. At the default
`maxEntityDistance: 0`, the distance gate is off; at `S+NEdist96`, it is also a
no-op because every stand is within 96. The default subpixel gate projects a
~2-block stand at 16+ px even at 93 blocks, so it is a no-op too. **This is a
control that should show parity for 1.1.0.** If the default profile shows a
large win here, something else is culling (or the measurement is wrong) —
investigate before celebrating.

Optional named variant (tests the **exemption**, not M2):

```bash
python3 gen_scene.py --preset named-stands --count 2000 --rmin 3 --rmax 90 > stands_named_2k.mcfunction
```

Named entities are exempt from every cull layer (`hasCustomName()` is checked in
the dispatcher and the nametag mixin). A named stand at 100+ blocks should
therefore **not** be culled even with `S+NEdist96`; use the far named variant as
a negative control for the exemption. It is **not** a test of nametag LOD:
vanilla only shows labels for named entities, and named entities are exempt, so
the nametag distance gate cannot hide a named mob's label. M2 only affects
other players' tags; use the two-client `nametag_players` scene (§3.9).

Optional armor variant (more expensive, optional):

```mcfunction
summon minecraft:armor_stand 0 -60 10 {NoGravity:1b,Invulnerable:1b,Silent:1b,Tags:["bench"],ArmorItems:[{},{},{id:"minecraft:diamond_chestplate",Count:1b},{}]}
```

`ArmorItems` order is feet, legs, chest, head. Armor adds model layers and
texture work; use it only if you are testing armor-specific rendering. Keep the
primary 11k scene plain so results are comparable with the canonical stress.

What it stresses: per-entity pose/model-part submission, shadow rendering, and
(at 11k) CPU-side render-list work. Which layer: distance cull (only in the
"far" variant), nametag LOD (only other players), shadows (opt-in), and general
per-entity overhead.

### 3.5 Armor stands beyond 96 (`stands_11k_far`)

This is the direct M1 test. The camera is unchanged; entities are at
100–145 blocks, inside the 160-block armor-stand tracking range, but beyond a
`maxEntityDistance: 96` setting.

```bash
python3 gen_scene.py --preset stands --count 11025 --rmin 100 --rmax 145 > stands_11k_far.mcfunction
```

```mcfunction
/function bench:clear
/function bench:stands_11k_far
/tp @s 0 -60 0 0 0
```

Vanilla draws all of them (frustum only). The **default** profile does not cull
them (distance off; subpixel projects ~15 px at 100 blocks). `S+NEdist96`
should cull all of them. This is where a large speedup is physically possible;
it is also where the "identical visuals" claim does **not** hold literally. At
96 blocks a 2-block-tall entity is roughly 16 px tall at 1080p/70° vertical
FOV — clearly visible if you look at it. Treat this scene as a
performance/visual trade-off and report the pop-in distance; do not use it to
claim pixel-identical output.

### 3.6 Cows (`cows_1k`)

1,000 cows with `NoAI:1b` for a static, reproducible render load:

```bash
python3 gen_scene.py --preset cows --count 1000 --rmin 5 --rmax 65 > cows_1k.mcfunction
```

```mcfunction
/function bench:clear
/function bench:cows_1k
/tp @s 0 -60 0 0 0
```

All cows are within 65 blocks, so the default distance gate is off and the
subpixel gate projects ~17 px (no-op). This tests living-entity models (legs,
head, texture, shadow) rather than the simpler armor-stand model. Run a separate
`cows-ai` variant only qualitatively: AI cows move, so their positions and
frame-to-frame load are not reproducible; do not use them for headline numbers.
If you want a distance-cull cow scene, generate the same count at
`--rmin 100 --rmax 145` and label it separately (cow tracking is 160 blocks).

What it stresses: skinned/living model submission, texture binds, shadows, and
(at higher counts) CPU render-list pressure. Which layer: distance (far
variant), shadows (opt-in), general per-entity cost.

### 3.7 Hidden behind a wall (`occlusion_2k`)

Build a solid wall that hides the entities from the camera, then put 2,000
stands behind it:

```mcfunction
# wall.mcfunction
fill -30 -60 20 30 -40 21 minecraft:stone
```

```bash
python3 gen_scene.py --preset stands --count 2000 --rmin 28 --rmax 90 > occlusion_2k.mcfunction
```

```mcfunction
/function bench:clear
/function bench:wall
/function bench:occlusion_2k
/tp @s 0 -60 0 0 0
```

The wall occupies `z = 20..22`; the nearest stands are at `z >= 23.5`, so they
are fully behind it. All are within 90 blocks and in front of the camera.
Vanilla still submits them (frustum culling does not know about the wall);
NULL's opt-in occlusion DDA should reject them when all three sampled points are
hidden.

Config for this scene (distance, nametag, shadow, block-entity, and subpixel
gates off, so the only variable is occlusion):

```json
{
  "enabled": true,
  "maxEntityDistance": 0.0,
  "maxNametagDistance": 0.0,
  "occlusion": true,
  "maxShadowDistance": 0.0,
  "maxBlockEntityDistance": 0.0,
  "subpixelCulling": false,
  "subpixelThresholdPx": 0.5,
  "benchStats": false
}
```

Compare with the identical config and `occlusion: false`. This is an A/B of one
feature. The wall scene is visually lossless (the wall hides everything).
Occlusion is **opaque-full-block only** (`canOcclude()` + `isOpaqueFullCube`):
glass, slabs, fences, and fancy-mode leaves never occlude, so a glass variant
should also be lossless — verify it; if it is not, that is a bug. The gate also
skips entities within 12 blocks (`distSq > 144`) and entities wider/taller than
4 blocks; keep the scene outside 12 blocks and use plain stands.

Note: NULL injects at the head of `shouldRender`, so the occlusion DDA may run
for entities that vanilla would later reject by frustum. Keep the scene's
entities in front of the camera to measure the intended case; a scene with many
off-screen entities measures raycast overhead, not culling benefit.

What it stresses: the cost of three voxel rays per entity versus the cost of
submitting 2,000 hidden models. Which layer: M4 occlusion only.

### 3.8 Chest/block-entity room (`chests_1k`, `chests_1k_far`)

A wall of 1,000 chests in front of the camera:

```mcfunction
# chests.mcfunction
fill -12 -60 10 12 -21 10 minecraft:chest
```

```mcfunction
/function bench:clear
/function bench:chests
/tp @s 0 -60 0 0 0
```

The wall is 25 wide × 40 tall at `z = 10`, all within 10 blocks of the camera.
Adjacent chests merge into double chests; that changes the number of rendered
models but still leaves 1,000 block entities. Record the merge and keep the
same layout for every config. If you need isolated single chests, use a
checkerboard with air gaps (a generated `setblock` function); do not switch
between merged and isolated layouts mid-matrix.

At the **default** `maxBlockEntityDistance: 0`, this scene is a negative
control: expect parity with vanilla. To exercise the block-entity gate, use a
far wall:

```mcfunction
# chests_far.mcfunction
fill -12 -60 50 12 -21 50 minecraft:chest
```

```mcfunction
/function bench:clear
/function bench:chests_far
/tp @s 0 -60 0 0 0
```

With `maxBlockEntityDistance: 32` and all other gates off, all 1,000 chests are
beyond 32 blocks and should be skipped. This is an opt-in, lossy test (chests
disappear at distance); it is not part of the lossless default gate. Beacons are
exempt by design; do not use a beacon as the test block.

To get a block-entity ceiling, remove the wall (`/fill ... minecraft:air`), wait
30 s for the chunk remesh, and capture `T_floor_block`. `bench:clear` does not
remove block entities. If you use `maxBlockEntityDistance: 0.01` for the floor,
also set `maxEntityDistance: 0.01` so entity rendering cannot confound the
measurement.

What it stresses: block-entity renderer submission, chunk mesh/berm work, and
the boundary of the mod's scope. Which layer: block-entity distance gate (opt-in;
default off).

### 3.9 Lobby/village proxy (`lobby_900`) and player nametags (`nametag_players`)

A combined scene: 200 villagers with varied professions/types, 500 item
entities, and 200 named armor stands. This is the closest reproducible proxy
for a busy lobby without real players.

```bash
python3 gen_scene.py --preset villagers    --count 200 --rmin 5 --rmax 45 > lobby_villagers.mcfunction
python3 gen_scene.py --preset items        --count 500 --rmin 3 --rmax 35 --y -59.5 > lobby_items.mcfunction
python3 gen_scene.py --preset named-stands --count 200 --rmin 4 --rmax 50 > lobby_stands.mcfunction
```

```mcfunction
/function bench:clear
/function bench:lobby_villagers
/function bench:lobby_items
/function bench:lobby_stands
/tp @s 0 -60 0 0 0
```

Everything is within 50 blocks. The default profile has all distances off, so
it should be near parity. **Named stands are exempt from the nametag gate**, so
`maxNametagDistance: 32` will not hide their labels; do not use them to test
M2. Their labels are a good negative control: with `S+NEtag32`, the named
stands' labels must remain, and `benchStats` should show no nametag culls for
them. The items use `Age:-32768s` and `PickupDelay:32767s` so they do not
despawn or get picked up; their spin/bob animation is not guaranteed to be
phase-identical across runs, so use this scene for performance and human
inspection, not for pixel-diff acceptance.

To actually test M2, use **two clients** on the same server:

- Client A: the benchmark camera at `(0, -60, 0)`, yaw `0`.
- Client B: a second player at `(0, -60, 40)`, stationary, no armor/held item
  changes, default skin.
- On A: capture with `maxNametagDistance: 0` (vanilla) and then `32`
  (`S+NEtag32`, all other gates off). B's player entity is exempt from distance
  culling (all players are), so the only variable is B's label.
- At 40 blocks, the 32-block nametag gate should hide B's label. This is an
  opt-in, lossy change (the label disappears); it is not lossless. If the label
  does not disappear, the gate, the exemption, or the `LivingEntityRenderer`
  override chain is wrong (see Appendix C).

Real players cannot be summoned in vanilla. A player-rendering test needs a
second client (or a bot); note it as a gap rather than substituting an armor
stand and calling it a player.

What it stresses: mixed renderers, many nametags (players only for M2), item
entities, villager profession layers, and shadow/texture state changes. Which
layer: all; use the matrix rows to isolate distance, nametag, shadow,
block-entity, and occlusion.

### 3.10 Shadows (`shadows_2k`)

2,000 plain stands at 40–90 blocks, all within 96, with the shadow gate set to
32:

```bash
python3 gen_scene.py --preset stands --count 2000 --rmin 40 --rmax 90 > shadows_2k.mcfunction
```

```mcfunction
/function bench:clear
/function bench:shadows_2k
/tp @s 0 -60 0 0 0
```

Config for isolation:

```json
{
  "enabled": true,
  "maxEntityDistance": 0.0,
  "maxNametagDistance": 0.0,
  "occlusion": false,
  "maxShadowDistance": 32.0,
  "maxBlockEntityDistance": 0.0,
  "subpixelCulling": false,
  "subpixelThresholdPx": 0.5,
  "benchStats": false
}
```

All stands are beyond 32 blocks, so their blob shadows should be skipped while
the models remain. This is an opt-in, lossy change (shadows disappear at
distance); it is not part of the lossless default gate. Compare with
`maxShadowDistance: 0` and check `benchStats` shadow counts. The shadow pass is
usually a smaller cost than model submission; report the delta honestly even if
it is small.

What it stresses: the per-entity shadow pass for entities that survive the
model gates. Which layer: `maxShadowDistance` only.

### 3.11 Subpixel items (`items_5k`)

5,000 item entities at 60–95 blocks, all within the 96-block item tracking
range:

```bash
python3 gen_scene.py --preset items --count 5000 --rmin 60 --rmax 95 --y -59.5 > items_5k.mcfunction
```

```mcfunction
/function bench:clear
/function bench:items_5k
/tp @s 0 -60 0 0 0
```

At 1080p/70°, a 0.25-block item at 95 blocks is ~2.0 px, so the **default 0.5 px
threshold should not cull it**. This scene is therefore a check that the
default subpixel gate is a no-op at the headline resolution: `benchStats`
should show `subpixel=0` (or only a handful of edge cases), and the default
profile should be at parity.

To exercise the mechanism, use a **diagnostic** threshold of `2.0` or `3.0`
(`subpixelThresholdPx`) and compare with `subpixelCulling:false`. That is not
the default and is visually lossy (items below the threshold disappear); label
it clearly. A low-resolution/high-FOV matrix (e.g. 854×480, FOV 110) can also
make the default threshold trigger; keep it separate from the headline 1080p
matrix and record the projection math.

What it stresses: the subpixel decision and the cost of thousands of tiny item
renders. Which layer: `subpixelCulling` / `subpixelThresholdPx`.

---

## 4. Tools

### 4.1 F3 (counts, not capture)

Before every capture, open F3 and record:

- **E:** rendered/total entities. In 1.20.1 this is a fraction; the exact
  formatting varies by version. The **total** must match the scene (minus the
  player), and the rendered count must be plausible for the camera.
- **C:** rendered/loaded chunks. It must be stable after warmup.
- TPS (from `/spark tps` or the server console) must be 20.0.

Close F3 before capturing. The debug overlay costs frame time and will bias
every config.

### 4.2 `benchStats`: the cull-decision oracle

Set `benchStats: true` for validation runs (not for headline captures). NULL
logs a line every 10 s:

```text
[bench] considered=<n> distance=<n> occlusion=<n> subpixel=<n> shadow=<n> blockEntity=<n> nametag=<n>
```

Counters reset after each line, so the values are per-interval rates. Use them
to verify that a layer actually did something:

- `S+NEdist96` in `stands_11k_far`: `distance` should be large (roughly the
  number of culled entities per frame, accumulated over 10 s).
- `S+NEocc` in `occlusion_2k`: `occlusion` should be ~2,000 per frame.
- `S+NEshadow32` in `shadows_2k`: `shadow` should be ~2,000 per frame.
- `S+NEbe32` in `chests_1k_far`: `blockEntity` should be ~1,000 per frame, **if
  a summary line is emitted**. In the current code `CullStats.maybeLog` is
  called only from the entity dispatcher gate; a scene whose only entity is the
  exempt player may never log. Add one plain, unnamed, non-exempt entity (or
  verify a build that logs from the block-entity/nametag gates) to trigger the
  summary, and record the caveat; use RenderScope for attribution if needed.
- `S+NEdefault` in `stands_11k`: `subpixel` should be **0** at 1080p/70° if the
  projection prediction is right.
- `S+NEtag32` with named stands: `nametag` should be **0** for named entities
  (exemption); with a second player at 40 blocks, it should be nonzero (again,
  ensure a summary line is triggered; players are exempt from `considered`).

`benchStats` itself adds logging overhead; do not capture frame times with it
enabled. It is a correctness/attribution tool.

### 4.3 spark

spark is the live sampler for attribution, not for headline FPS. Run it
separately from the frame-time capture; sampling has overhead.

```mcfunction
/spark tps
/spark profiler start --timeout 60 --thread *
# ... let the scene run ...
# it stops automatically; open the link
/spark profiler stop
```

`--thread *` tracks all threads; use `--thread "Render thread"` (or the exact
thread name in your log) to focus on client rendering. Look for:

- `LevelRenderer.renderEntities` / `EntityRenderDispatcher.shouldRender`
- `EntityRenderer.render` / `LivingEntityRenderer.render`
- `EntityRenderDispatcher.renderShadow`
- `BlockEntityRenderer.render` (for the chest scene)

Allocation profiling: use spark's allocation mode if your build exposes it;
otherwise use Java Flight Recorder or async-profiler in allocation mode. The
target is zero new per-frame allocations in the cull/LOD hot path, not just a
lower sample count. State the spark version and whether it ran on the client,
the integrated server, or both.

### 4.4 RenderScope

RenderScope is a client-side render profiler that attributes renderer calls to
specific entities and block entities. A 1.20.1 Fabric build exists (by
AlexFirst; verify the exact file/version before installing). Use it to answer
"which entity/block entity is expensive?" — for example, to confirm that the
chest scene is dominated by `BlockEntityRenderer` and that the armor-stand
scene is dominated by entity model submission.

Do not use RenderScope numbers as headline FPS; it adds instrumentation
overhead. Use it after the frame-time matrix to explain the result, and record
its version.

### 4.5 PresentMon / Afterburner / MangoHud

**Windows, primary:** Intel PresentMon captures per-present frame intervals.

PresentMon v2.x:

```bat
PresentMon.exe --process_name javaw.exe --timed 60 --terminate_after_timed --output_file run-a1.csv
```

PresentMon v1.x uses single-dash flags:

```bat
PresentMon.exe -process_name javaw.exe -timed 60 -terminate_after_timed -output_file run-a1.csv
```

Use the `msBetweenPresents` column (v2 CSV may spell it `MsBetweenPresents`;
match case-insensitively). If multiple `javaw.exe` processes exist, select the
PID explicitly. Start PresentMon after warmup, not before world load.

**MSI Afterburner + RTSS:** enable frametime logging to CSV; it is useful when
PresentMon is unavailable and for GPU clock/temperature/power monitoring. The
RTSS overlay itself costs a little; keep it identical across configs or turn it
off during the PresentMon capture. Never use Afterburner's average FPS as the
only number.

**Linux:** MangoHud can log frametimes (`fps.csv`/`frametime` column) and GPU
clocks. Run with VSync disabled (`vblank_mode=0` for GL) and verify the same
uncapped condition. Record the driver/Mesa version.

**Screenshots:** F2 writes PNGs at the framebuffer resolution. Compare with
ImageMagick `compare -metric AE a.png b.png diff.png`, or a small PIL script.
For the static lossless scenes, `AE = 0` is the target.

---

## 5. Comparison matrix

### 5.1 Config rows

All NULL rows assume `config/nullengine.json` is written while the client is
closed, then the client is restarted. The in-game screen applies changes live,
but file edits need a restart.

| ID | Mods / state | `config/nullengine.json` | Purpose |
| --- | --- | --- | --- |
| `V` | Fabric Loader + Fabric API only | absent | Vanilla baseline |
| `V+S` | + Sodium (same version/config) | absent | Sodium baseline |
| `S+NEoff` | + NULL, master off | `{"enabled":false}` | Install overhead control |
| `S+NEbase` | NULL enabled, every gate off | all distances `0`, `occlusion:false`, `subpixelCulling:false` | Per-layer control |
| `S+NEdefault` | Shipped 1.1.0 defaults | all distances `0`, `occlusion:false`, `subpixelCulling:true`, `subpixelThresholdPx:0.5` | Lossless default |
| `S+NEsubpixel` | Subpixel only | `subpixelCulling:true`, threshold `0.5`, all else off | Default-layer isolation |
| `S+NEdist96` | Distance only | `maxEntityDistance:96`, all else off | M1 isolation |
| `S+NEtag32` | Nametag only | `maxNametagDistance:32`, all else off | M2 isolation (players) |
| `S+NEshadow32` | Shadow only | `maxShadowDistance:32`, all else off | Shadow-gate isolation |
| `S+NEbe32` | Block entity only | `maxBlockEntityDistance:32`, all else off | Block-entity isolation |
| `S+NEocc` | Occlusion only | `occlusion:true`, all else off | M4 isolation |
| `S+NEperf` | Opt-in performance profile | distance 96, nametag 32, shadow 32, block entity 64, subpixel true, occlusion true | Lossy "max gain" profile |
| `S+NEfloor` | Render floor (diagnostic) | `maxEntityDistance:0.01`, `subpixelCulling:false`, all else off | `T_floor_render` |
| `Lunar-off` | Lunar Client, Turbo Entities off | n/a | Competitor baseline |
| `Lunar-on` | Lunar Client, Turbo Entities on | n/a | Competitor result |

Full JSON for the two most useful rows.

`S+NEdefault` — shipped 1.1.0 defaults:

```json
{
  "enabled": true,
  "maxEntityDistance": 0.0,
  "maxNametagDistance": 0.0,
  "occlusion": false,
  "maxShadowDistance": 0.0,
  "maxBlockEntityDistance": 0.0,
  "subpixelCulling": true,
  "subpixelThresholdPx": 0.5,
  "benchStats": false
}
```

`S+NEperf` — opt-in, lossy; label every result with this profile:

```json
{
  "enabled": true,
  "maxEntityDistance": 96.0,
  "maxNametagDistance": 32.0,
  "occlusion": true,
  "maxShadowDistance": 32.0,
  "maxBlockEntityDistance": 64.0,
  "subpixelCulling": true,
  "subpixelThresholdPx": 0.5,
  "benchStats": false
}
```

Notes:

- `maxNametagDistance: 64` is a no-op in vanilla 1.20.1 (vanilla already stops
  at 64). More importantly, **named entities are exempt** from the nametag
  gate, so the gate only affects other players' labels. Use 32 and a second
  client; do not claim a nametag win from named armor stands.
- `S+NEoff`, `S+NEbase`, and `S+NEdefault` are not the same as `V`: installing
  Fabric API/NULL changes the mod list. Compare `S+NEdefault` against
  `S+NEbase` for the default layer's incremental effect, and against `V`/`V+S`
  for the user-visible effect.
- Lunar is a separate launcher and cannot be combined with Fabric NULL. Run it
  on the same machine, same world copy, same settings, same camera. If Lunar
  cannot load the exact 1.20.1 world/datapack or the same video settings, mark
  the comparison "not comparable" rather than fudging it.
- `S+NEperf` is deliberately lossy. Never present its numbers as "identical
  visuals"; pair them with the pop-in/label/shadow/block-entity visual evidence.

### 5.2 Results matrix template

One cell = `p50 ms / avg FPS / 1% low / 0.1% low`. Use `—` for not measured.
The last four columns are optional diagnostics; keep the core columns for every
claim.

| Config | empty | stands_1k | stands_5k | stands_11k | stands_11k_far | cows_1k | occlusion_2k | chests_1k | lobby_900 | chests_1k_far | shadows_2k | items_5k |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| V | | | | | | | | | | | | |
| V+S | | | | | | | | | | | | |
| S+NEoff | | | | | | | | | | | | |
| S+NEbase | | | | | | | | | | | | |
| S+NEdefault | | | | | | | | | | | | |
| S+NEsubpixel | | | | | | | | | | | | |
| S+NEdist96 | | | | | | | | | | | | |
| S+NEtag32 | | | | | | | | | | | | |
| S+NEshadow32 | | | | | | | | | | | | |
| S+NEbe32 | | | | | | | | | | | | |
| S+NEocc | | | | | | | | | | | | |
| S+NEperf | | | | | | | | | | | | |
| Lunar-off | | | | | | | | | | | | |
| Lunar-on | | | | | | | | | | | | |

`nametag_players` is a separate two-client table: capture A's frame time with
B's label visible (distance 0) and hidden (distance 32). Do not put it in the
single-client matrix.

### 5.3 Ceiling matrix template

`S_max` is per scene and per baseline. Fill both the median-frame-time and
average-FPS versions; flag any cell where the floor hit the FPS cap.

| Scene | `T_floor_total` | `T_floor_render` | `S_max(V)` | `S_max(default)` | `S_max(Lunar)` | 2× feasible? | 3× feasible? |
| --- | --- | --- | --- | --- | --- | --- | --- |
| empty | | | ~1.00 | ~1.00 | ~1.00 | No | No |
| stands_1k | | | | | | | |
| stands_5k | | | | | | | |
| stands_11k | | | | | | | |
| stands_11k_far | | | | | | | |
| cows_1k | | | | | | | |
| occlusion_2k | | | | | | | |
| chests_1k | | | | | | | |
| chests_1k_far | | | | | | | |
| lobby_900 | | | | | | | |
| shadows_2k | | | | | | | |
| items_5k | | | | | | | |

---

## 6. Acceptance gates

A release claim passes only if **all** gates pass. Gates are evaluated on the
same matrix; do not cherry-pick a scene.

### G0 — Build and config sanity

- The jar loads on 1.20.1 Fabric, the config file persists, and the in-game
  screen opens.
- The config has the expected nine keys and the intended defaults (all
  distances `0`, `occlusion:false`, `subpixelCulling:true`,
  `subpixelThresholdPx:0.5`, `benchStats:false`).
- The scene's F3 total entity count matches the expected count.
- The floor config (`0.01`) actually culls rendering; the kill floor actually
  removes entities.
- Record `git rev-parse HEAD`, jar SHA-256, Fabric/Sodium/NULL versions.

### G1 — Empty-world overhead within noise (±2%)

Compare `S+NEoff`, `S+NEbase`, and `S+NEdefault` with `V+S` in the empty scene,
5 runs each, interleaved.

- Pass: `|median(T_NE) - median(T_VS)| / median(T_VS) <= 0.02`, and the 95% CI
  of the difference is consistent with "within noise" (upper bound <= 2%).
- Also check the 1% low: it must not be worse than the run-to-run noise of
  `V+S` (report the CI; a 2% median regression is a fail even if the average
  FPS looks fine).
- If the rig's own repeatability CV is >2%, fix the rig (thermals, background
  load, cap) before judging the mod.

A mod that costs >2% in an empty world is not shippable as a "free" optimization,
regardless of entity-scene gains.

### G2 — No visual diffs at lossless defaults

Define the **lossless default** precisely:

- `maxEntityDistance = 0`, `maxNametagDistance = 0`, `maxShadowDistance = 0`,
  `maxBlockEntityDistance = 0`;
- `occlusion = false`;
- `subpixelCulling = true`, `subpixelThresholdPx = 0.5`;
- no shaders/resource packs; same time/weather/particles.

At 1920×1080 / FOV 70°, the projection math in §2.5 predicts **zero subpixel
culls** for every tracked entity in these scenes. Verify with `benchStats`:
`subpixel=0` in the 10-second log. If it is zero, the default profile must be
pixel-identical to vanilla on static scenes (`empty`, `stands_*`, `cows_1k`,
`occlusion_2k` with the wall, `chests_1k`).

- **Target:** `AE = 0` (pixel-identical) between `V+S` and `S+NEdefault`.
- **Driver tolerance:** if `AE > 0`, allow at most **0.001% of pixels** (about
  20 px at 1080p) with a per-channel difference **<= 2/255**, and only along
  high-contrast edges. Any contiguous diff region larger than 2×2 px, or any
  diff > 8/255, is a fail.
- **Entity-count cross-check:** the F3 rendered/total counts must match; a
  missing entity is not a "subpixel" difference.
- If `benchStats` shows nonzero subpixel culls, the default is **not**
  pixel-identical by design; the diff must be confined to entities whose
  projected height is below 0.5 px. Record the resolution/FOV/entity type. At
  1080p/70° this should not happen; if it does, the prediction or the scene is
  wrong.

**Why the subpixel threshold?** A 1/255 channel difference is below the
perceptual threshold on an 8-bit SDR display; a 2/255 tolerance absorbs driver
rounding/dither without hiding geometry. But a threshold alone is not enough: a
one-pixel geometric shift can produce thousands of large edge differences, and
a missing distant entity can be small. Therefore: (a) require zero diffs on
static lossless scenes where possible, (b) bound the *area* as well as the
per-pixel value, and (c) always compare rendered entity counts. If a diff is
confined to a subpixel edge and the counts match, it is acceptable; if a whole
silhouette vanished, it is not, even if the pixel count is small.

**Opt-in profiles are not lossless.** `S+NEdist96` culls entities beyond 96;
at 1080p/70° a 2-block entity at 96 blocks is ~16 px tall, so the pop-in is
visible if you look. `S+NEtag32` hides other players' labels in the 32–64 band.
`S+NEshadow32` removes shadows beyond 32. `S+NEbe32` removes chests beyond 32.
`S+NEocc` is lossless for a solid wall and for glass/leaves (only opaque full
cubes occlude), but verify. Report pop-in and label/shadow/block-entity changes
as explicit trade-offs; do not put them under "identical visuals".

### G3 — Per-layer isolation

Run one feature at a time against `S+NEbase` (all gates off):

- subpixel only (`S+NEsubpixel`);
- distance only (`S+NEdist96`);
- nametag only (`S+NEtag32`, two-client scene);
- shadow only (`S+NEshadow32`);
- block entity only (`S+NEbe32`);
- occlusion only (`S+NEocc`);
- default (`S+NEdefault`);
- performance profile (`S+NEperf`).

Pass criteria:

- A layer that is inactive in a scene must be within ±2% of `S+NEbase` (no
  accidental global cost).
- A layer that targets a scene must improve the relevant metric (median and/or
  1% low) by more than the rig noise; report both.
- `S+NEdefault` must be within ±2% of `S+NEbase` on every 1080p scene if the
  subpixel gate is truly a no-op. If it is not, the subpixel gate is culling
  something; investigate before calling the default lossless.
- `S+NEperf` must not be worse than the best individual layer by more than 2%
  in any scene. If it is, the layers interact badly (double raycast, redundant
  checks, config precedence); investigate before shipping.
- Named entities must remain unculled in every layer (negative control). If a
  named stand disappears with `S+NEdist96`, the exemption is broken.

Do not tune multiple layers and report only the combined result; that makes
regressions impossible to attribute.

### G4 — Measurement quality

- Floor FPS is below the cap (or the result is labeled a lower bound).
- TPS is 20.0 during capture; no watchdog warnings; no autosave hitch.
- Median run-to-run CV < 2% (screening) and the 95% CI is reported.
- No thermal throttle; GPU/CPU clocks stable within 5% of the run start.
- Same camera, same chunks, same entity counts across configs.

### G5 — Claim feasibility

For every claimed k×:

- `S_max >= k` using the appropriate baseline and floor (render floor for a
  render-only mod; total floor as the absolute bound).
- The measured speedup's CI is reported; do not claim a point estimate that is
  inside the noise band.
- The 1% and 0.1% lows are reported alongside the average; a k× average claim
  with unchanged lows is labeled as such.
- The claim names the **profile** (default vs opt-in) and the **baseline**
  (vanilla, Sodium, base NULL, or Lunar). A 2× win with `S+NEperf` is not a 2×
  win with `S+NEdefault`.

### G6 — Compatibility smoke tests

At minimum: Sodium, Iris (shaders off and on, separately), EntityCulling,
MoreCulling, Lithium, ModernFix, ImmediatelyFast. Record versions. Pass: no
crash, no double-cull warning, no obvious visual regression, and the entity
counts still match. Iris/shaders-on is a separate matrix; do not mix it into the
headline "shaders off" numbers.

---

## 7. Reporting template

Copy this into the PR or release notes. Replace every `<...>`.

### 7.1 Hardware and software

| Field | Value |
| --- | --- |
| CPU | `<model, cores/threads, P/E config>` |
| GPU | `<model, VRAM>` |
| GPU driver | `<version>` |
| RAM | `<size, speed, CL>` |
| Storage | `<model>` |
| OS | `<build>` |
| Java | `<vendor, version, flags>` |
| Launcher | `<name/version>` |
| Minecraft / Fabric | `1.20.1 / <loader>` |
| Fabric API | `<version>` |
| Sodium | `<version or "none">` |
| NULL Engine | `<version, git commit, jar SHA-256>` |
| Display | `<resolution, refresh, fullscreen>` |
| Power/thermals | `<plan, ambient, max GPU temp>` |

### 7.2 Settings and world

```text
options.txt (relevant keys): renderDistance=12, simulationDistance=12,
graphicsMode=1, ao=true, renderClouds=false, particles=2, bobView=false,
fov=70, guiScale=2, vsync=false, maxFps=<max>, fullscreen=true
Sodium: <file or "none">
Shaders/resource packs: none
World: superflat, seed 12345, structures off; world zip SHA-256 <...>
Gamerules: doDaylightCycle=false, doWeatherCycle=false, doMobSpawning=false,
randomTickSpeed=0, doFireTick=false, mobGriefing=false
Server: <dedicated localhost | integrated>; view=12, simulation=12,
entity-broadcast-range-percentage=100
Camera: /tp @s 0 -60 0 0 0; spectator; F1 HUD off; F3 closed
Capture: <PresentMon version/command | RTSS | MangoHud>; 60 s after 60 s warmup
NULL profile: <S+NEdefault | S+NEdist96 | S+NEperf | ...>; full JSON attached
```

### 7.3 Raw results

Keep one row per run; do not publish only the medians.

| Scene | Config | Run | p50 ms | avg FPS | 1% low | 0.1% low | p99 ms | TPS | Notes |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| stands_11k_far | V | 1 | | | | | | | |
| stands_11k_far | V | 2 | | | | | | | |
| stands_11k_far | S+NEdist96 | 1 | | | | | | | |
| ... | | | | | | | | | |

### 7.4 Summary and S_max (worked example)

> **The numbers below are EXAMPLES, not measurements. Replace every one.**

Example scene: `stands_11k_far`, baseline `V` (vanilla + Sodium), profile
`S+NEdist96` (distance gate on, all other gates off), 5 runs.

| Quantity | Example value |
| --- | --- |
| `T_V` (median frame time) | 20.00 ms (50.0 FPS) |
| `T_N` (`S+NEdist96` median) | 12.00 ms (83.3 FPS) |
| Measured speedup `T_V / T_N` | 1.67× |
| `T_floor_render` | 6.00 ms (166.7 FPS) |
| `S_max(V)` | 20.00 / 6.00 = **3.33×** |
| `T_floor_total` | 5.50 ms (181.8 FPS) |
| `S_max_total(V)` | 20.00 / 5.50 = **3.64×** (absolute bound) |

Feasibility checks:

- 2× claim: needs `T_N <= 20.00 / 2 = 10.00 ms` (>= 100 FPS). Measured
  12.00 ms → **fails 2×**.
- 3× claim: needs `T_N <= 6.67 ms` (>= 150 FPS). `S_max(V) = 3.33`, so 3× is
  just barely feasible in principle (it would require removing essentially all
  remaining entity render cost); measured 12.00 ms → **fails**.
- 3.5× claim: needs `T_N <= 5.71 ms`, below the 6.00 ms render floor →
  **impossible**; reject without running.
- Equivalent check: `FPS_V = 50.0 <= FPS_empty / k`. For `k = 3`,
  `166.7 / 3 = 55.6` → 50.0 ≤ 55.6, feasible. For `k = 3.5`,
  `166.7 / 3.5 = 47.6` → 50.0 > 47.6, impossible.

Baseline/profile matters. If `S+NEdefault` has `T_default = 20.00 ms` in this
scene (distance off; subpixel no-op), its measured speedup is 1.00× and its
`S_max` is still 3.33× — **the ceiling is not the result**. If `Lunar-on` has
`T_Lunar = 14.00 ms` (71.4 FPS) in the same scene, then
`S_max(Lunar) = 14.00 / 6.00 = 2.33×`. A 2× win over Lunar needs
`T_N <= 7.00 ms`; a 3× win over Lunar is impossible (`S_max < 3`), even though
3× over vanilla is (barely) feasible. Never mix the two claims.

Verdict line:

```text
Claim: <k>× vs <baseline> with <profile> in <scene>.
S_max = <...>; measured = <...>; 95% CI = <...>.
Verdict: PASS / FAIL (physically impossible) / FAIL (not demonstrated).
1% low: <...>; 0.1% low: <...>.
Visual status: <lossless default | opt-in trade-off: pop-in/labels/shadows/chests>.
```

### 7.5 Visual and profiler evidence

| Gate | Scene(s) | Result | Evidence |
| --- | --- | --- | --- |
| G1 empty overhead | empty | `<+0.4%>` | 5 runs, CI |
| G2 pixel identity | stands_11k, cows_1k, chests_1k | `AE=0` | PNGs + `compare` output |
| G2 subpixel check | items_5k | `subpixel=0` at 1080p | benchStats log |
| G2 pop-in | stands_11k_far | `<distance>` | 60 fps dolly video |
| G3 isolation | all | `<per-layer table>` | matrix rows |
| G4 quality | all | `<CV, TPS, clocks>` | CSVs |
| G5 feasibility | all | `<S_max table>` | calculation |
| G6 compatibility | smoke list | `<pass/fail>` | logs |

Profiler attribution (spark/RenderScope): `<top frames and percentages; state
that instrumentation was not active during the headline capture>`.

### 7.6 Reproduction

- World zip + SHA-256: `<...>`
- Datapack zip + SHA-256: `<...>`
- Exact generator commands / function names: `<...>`
- Exact PresentMon/RTSS command: `<...>`
- Raw CSV directory: `<...>`
- Known deviations from this protocol: `<...>`

---

## Appendix A: scene generator

Save as `gen_scene.py` (Python 3, no third-party dependencies). It prints
`summon` lines to stdout and the actual count to stderr. The camera is assumed
at `(0, y, 0)`, yaw `0` (facing `+Z`).

```python
#!/usr/bin/env python3
"""Generate a 1.20.1 mcfunction for a camera-aligned entity wedge.

Camera: (0, y, 0), yaw 0 (+Z). All points are within `half_angle` of +Z and
within `rmax` blocks, so they are in front of the camera and inside a 70-degree
FOV when half_angle <= 34. Ring spacing is chosen from the sector area so the
actual count is close to --count.
"""
import argparse
import math
import sys

PRESETS = {
    "stands": '{NoGravity:1b,Invulnerable:1b,Silent:1b,Tags:["bench"]}',
    "named-stands": ('{NoGravity:1b,Invulnerable:1b,Silent:1b,'
                     'CustomName:\'{"text":"AS"}\',CustomNameVisible:1b,'
                     'Tags:["bench"]}'),
    "cows": '{NoAI:1b,Silent:1b,PersistenceRequired:1b,Tags:["bench"]}',
    "cows-ai": '{Silent:1b,PersistenceRequired:1b,Tags:["bench"]}',
    "items": ('{Item:{id:"minecraft:diamond",Count:1b},Age:-32768s,'
              'PickupDelay:32767s,NoGravity:1b,Tags:["bench"]}'),
}
TYPES = ["plains", "desert", "jungle", "savanna", "snow", "swamp", "taiga"]
JOBS = ["farmer", "librarian", "cleric", "armorer", "weaponsmith", "toolsmith",
        "butcher", "cartographer", "fisherman", "shepherd", "fletcher",
        "leatherworker", "mason", "nitwit", "unemployed"]


def points(n, rmin, rmax, half_deg):
    half = math.radians(half_deg)
    area = 0.5 * (rmax * rmax - rmin * rmin) * (2 * half)
    spacing = math.sqrt(area / max(n, 1))
    pts, r = [], rmin
    while r <= rmax:
        arc = 2 * half * r
        k = max(1, int(round(arc / spacing)))
        for i in range(k):
            th = -half + (i + 0.5) * (2 * half / k)
            x, z = r * math.sin(th), r * math.cos(th)
            if math.hypot(x, z) <= rmax + 1e-6:
                pts.append((x, z))
        r += spacing
    return pts


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--preset", required=True,
                    choices=sorted(PRESETS) + ["villagers"])
    ap.add_argument("--count", type=int, required=True)
    ap.add_argument("--rmin", type=float, default=3.0)
    ap.add_argument("--rmax", type=float, default=93.0)
    ap.add_argument("--half-angle", type=float, default=33.0)
    ap.add_argument("--y", type=float, default=-60.0)
    a = ap.parse_args()

    pts = points(a.count, a.rmin, a.rmax, a.half_angle)
    for i, (x, z) in enumerate(pts):
        if a.preset == "villagers":
            t = TYPES[i % len(TYPES)]
            j = JOBS[i % len(JOBS)]
            nbt = ('{NoAI:1b,Silent:1b,PersistenceRequired:1b,'
                   'CustomName:\'{"text":"V"}\',CustomNameVisible:1b,'
                   f'VillagerData:{{type:"minecraft:{t}",'
                   f'profession:"minecraft:{j}",level:3}},Tags:["bench"]}')
            eid = "minecraft:villager"
        else:
            nbt = PRESETS[a.preset]
            eid = {"stands": "minecraft:armor_stand",
                   "named-stands": "minecraft:armor_stand",
                   "cows": "minecraft:cow",
                   "cows-ai": "minecraft:cow",
                   "items": "minecraft:item"}[a.preset]
        print(f"summon {eid} {x:.2f} {a.y:g} {z:.2f} {nbt}")
    print(f"# generated {len(pts)} entities (requested {a.count})",
          file=sys.stderr)


if __name__ == "__main__":
    main()
```

Sanity checks after generating:

```bash
wc -l stands_11k.mcfunction        # should be close to 11,025
head -2 stands_11k.mcfunction      # each line starts with "summon"
```

If the actual count is more than ~2% off the target, adjust `--rmin/--rmax` or
accept the printed count and label the scene with it.

---

## Appendix B: frame-time analysis

Save as `analyze_frames.py`. It accepts a PresentMon CSV (or any CSV with a
`frametime`/`msBetweenPresents` column) and prints the metrics used above.

```python
#!/usr/bin/env python3
import csv
import math
import statistics
import sys

path = sys.argv[1]
rows = list(csv.DictReader(open(path, newline="", encoding="utf-8-sig")))
if not rows:
    raise SystemExit("empty CSV")

keys = list(rows[0].keys())
col = next((k for k in keys if "betweenpresents" in k.lower()), None)
if col is None:
    col = next((k for k in keys if "frametime" in k.lower()), None)
if col is None:
    raise SystemExit(f"no frame-time column in {keys}")

t = sorted(float(r[col]) for r in rows if r[col] not in ("", None))
n = len(t)
if n < 100:
    raise SystemExit("too few frames")


def low(p):
    k = max(1, math.ceil(n * p))
    worst = t[-k:]
    return 1000.0 / statistics.mean(worst)


def pct(p):
    return t[min(n - 1, max(0, int(round(p * (n - 1)))))]


print(f"frames={n}")
print(f"p50_ms={statistics.median(t):.3f}")
print(f"avg_fps={1000.0 / statistics.mean(t):.3f}")
print(f"p95_ms={pct(0.95):.3f} p99_ms={pct(0.99):.3f} "
      f"p99.9_ms={pct(0.999):.3f}")
print(f"low_1pct_fps={low(0.01):.3f}")
print(f"low_0.1pct_fps={low(0.001):.3f}")
```

Run it on each raw CSV; keep the per-run output next to the CSV. Compute the
median of the per-run medians in a spreadsheet or a second script; do not pool
runs.

---

## Appendix C: things to verify on your build (uncertainties)

Marked uncertain because they depend on the exact 1.20.1 build, mappings,
resolution, or tool version:

1. **Subpixel no-op at 1080p.** The §2.5 calculation predicts zero subpixel
   culls at 1080p/70° for tracked entities. Verify with `benchStats`; if it is
   nonzero, record the resolution, FOV, entity bbox, and distance. This is the
   difference between "lossless default" and "default is a no-op that changes
   nothing (and gains nothing)."
2. **Named-entity exemption and `shouldShowName` override.** The dispatcher and
   nametag mixin both exempt `hasCustomName()`. Therefore `maxNametagDistance`
   is intended to affect only other players' labels, and named armor stands are
   never culled. In 1.20.1, `LivingEntityRenderer` overrides `shouldShowName`
   (and `PlayerRenderer` inherits that override); verify it delegates to
   `super.shouldShowName`, otherwise the `EntityRenderer` mixin never runs for
   players/mobs at all. The two-client test and `benchStats` are the ground
   truth; verify with `nametag=0` for named stands and a nonzero count for the
   second player.
3. **F3 entity format.** 1.20.1 shows a rendered/total fraction in the `E:`
   line, but the exact formatting and whether "total" includes all loaded
   entities or only tracked entities should be confirmed in-game.
4. **Max framerate cap.** Vanilla 1.20.1's slider tops out at 260; whether the
   label says "Unlimited" and whether a driver/compositor cap remains must be
   checked with PresentMon. If the floor hits the cap, `S_max` is a lower bound.
5. **Nametag cutoff.** The 64-block vanilla cutoff is confirmed in the 1.20.1
   `EntityRenderer` patch (`< 4096.0`), but verify against your mapped source.
   With named entities exempt, a 64 setting is doubly ineffective; use 32 and
   other players.
6. **Entity tracking ranges.** Armor stands/cows/villagers are documented at
   10 chunks (160 blocks) and items at 6 chunks (96 blocks); verify with F3
   totals in your world. If the total is lower than the scene count, the server
   is not sending them.
7. **Chest BER vs barrel.** Chests definitely have a block-entity renderer;
   barrels may render their lid as a block model rather than a BER. Use chests
   for the BER stress, accept double-chest merging, or verify the barrel
   renderer in your mapped source before substituting.
8. **Occlusion glass/leaves.** The code occludes only `canOcclude()` +
   `isOpaqueFullCube`, so glass/leaves should never be culled; verify in-game
   with a glass-wall variant. If entities disappear through glass, that is a
   bug.
9. **Item `Age:-32768s`.** The common "never despawn" trick; verify that it also
   freezes the visual age/bob phase in 1.20.1. If not, do not use item scenes
   for pixel diffs.
10. **RenderScope.** A 1.20.1 Fabric build exists (by AlexFirst), but verify the
    exact version, command/UI, and overhead before using it.
11. **spark allocation profiling.** The `--alloc` mode depends on the spark
    build; if unavailable, use JFR/async-profiler in allocation mode.
12. **`benchStats` overhead and trigger.** It logs every 10 s and increments
    counters on the render thread; use it for validation, not headline capture.
    `CullStats.maybeLog` is currently called only from the entity dispatcher
    gate, so pure block-entity scenes or player-only nametag scenes may never
    emit a line. Verify the log line appears; add one plain non-exempt entity
    if necessary, and record the caveat.
13. **Lunar Turbo comparability.** Lunar is a separate launcher; confirm it can
    run the same 1.20.1 world, the same settings, and the same camera. If not,
    mark the comparison "not comparable" rather than mixing launchers.
14. **Dedicated vs integrated server.** A dedicated localhost server is cleaner
    for client frame time, but it adds network/tracking overhead and requires
    the world/datapack on the server. If you use an integrated server, keep it
    for every config and say so; do not mix the two in one matrix.

---

## Appendix D: one-page checklist

- [ ] Same machine, OS, driver, Java, jars (hash recorded).
- [ ] Same world zip, gamerules, time/weather, chunks, camera.
- [ ] VSync off, max FPS max, fullscreen, shaders/resource packs off.
- [ ] Warmup 60 s (120 s for 11k/chest); TPS 20; counts stable.
- [ ] F3 closed during capture; HUD hidden for screenshots.
- [ ] 3 runs screening / 5 runs final; interleaved; raw CSVs kept.
- [ ] Floor measured: kill floor and/or `maxEntityDistance: 0.01`.
- [ ] `S_max` computed per scene and baseline; k× claim checked against it.
- [ ] 1% and 0.1% lows reported, not just average FPS.
- [ ] Empty-world overhead within ±2%.
- [ ] Default profile pixel-identical; `benchStats` shows `subpixel=0` at 1080p.
- [ ] Per-layer rows measured; no layer regresses an unrelated scene.
- [ ] Named entities verified unculled; nametag test uses a second player.
- [ ] Opt-in pop-in/label/shadow/chest changes reported as trade-offs.
- [ ] Compatibility smoke tests logged.
- [ ] Report includes hardware, settings, raw table, S_max example, verdict,
      profile, and known uncertainties.
