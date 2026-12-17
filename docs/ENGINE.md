# NULL Engine — entity-rendering engine (1.20.1 plan)

Status: 1.1.0 shipped (M0/M1/M2/M4/M5 + lossless subpixel culling, shadow and
block-entity gates, opaque-only DDA occlusion, bench counters). M3 is partial
(allocation-free gates; no renderer fast-path yet) and M6's launcher preset
integration lands via the Crest Launcher performance preset. Measurement
protocol and the per-scene speedup ceiling: [`BENCHMARKS.md`](BENCHMARKS.md).
Name: **NULL Engine** — "Nothing Unnecessary Loaded, Lazily".
Repo: `CrestLauncher/null-engine` (public, LGPL-3.0).
Scope: **Minecraft 1.20.1, Fabric only.** Everything else is explicitly out of
scope for v1.

This is a **first-party Java client mod**, not a launcher feature. The launcher
ships it (auto-install via the performance preset); the FPS gain lives inside
the game process.

---

## 1. What we are building

A clean-room entity-rendering optimization mod that reduces the CPU/GPU cost of
drawing entities (mobs, players, items, armor stands, nametags, shadows) without
changing how the game looks. Same problem domain as Lunar's "Turbo Entities",
different (original) implementation — no Lunar code, no decompiled derivatives.

Success = higher average FPS and, more importantly, better 1% lows in
entity-heavy scenes.

## 2. Goals / non-goals

Goals (v1, 1.20.1 Fabric):
- Cut per-entity frame cost in entity-dense scenes (armor stands, mob farms,
  busy lobbies).
- No visual regressions vs vanilla at the same settings.
- Coexist with Sodium, Iris, EntityCulling, MoreCulling, Lithium, ModernFix.
- One toggle ("Entity engine", default on) + a small config.

Non-goals (v1):
- 26.x / newest 1.21.x (new submit-node pipeline — separate effort).
- NeoForge / Forge / 1.8.
- Shader changes, block rendering, chunk rendering.
- A HUD (separate `HUD.md` plan).

## 3. Why 1.20.1 first

1.20.1 predates the 1.20.5 `EntityRenderState` extraction split and the 1.21.5+
`SubmitNodeCollector` / `FeatureRenderDispatcher` batching pipeline. In 1.20.1
entity rendering is still per-entity through `EntityRenderDispatcher.render` →
`EntityRenderer.render`, so **there is real, measurable headroom** in the hot
loop. The newer pipeline already batches more, so the same work pays less there.

Java 17, Fabric Loader, Yarn/Mojmap all stable for 1.20.1.

## 4. 1.20.1 rendering background (targets)

Per frame, roughly:

```
WorldRenderer.renderEntities(PoseStack, BufferSource, Camera, Frustum)
  └─ for each entity:
       EntityRenderDispatcher.shouldRender(entity, frustum, cx, cy, cz)   // frustum only
       EntityRenderDispatcher.render(entity, x, y, z, yaw, tickDelta,
                                    matrices, vertexConsumers, light)
         └─ EntityRenderer.render(entity, yaw, tickDelta, matrices,
                                   vertexConsumers, light)               // model → RenderType
              └─ ModelPart.render(...)  → VertexConsumer (per RenderType)
       (nametag)  EntityRenderer.renderLabelIfPresent(...)
       (shadow)   EntityRenderDispatcher.renderShadow(...)
```

Key facts:
- Vanilla culls **frustum only**; no distance LOD, no occlusion, no
  behind-camera early-out before state work.
- Batching is per `RenderType` via the `BufferSource`; per-entity model/pose
  work still happens for every submitted entity.
- `shouldRender` is cheap-ish, but `render` (pose, model parts, nametags,
  shadows) is where dense scenes die.
- 11k armor stands is the canonical stress: thousands of moving model parts,
  nametags, and shadows.

(Verify exact names/signatures against 1.20.1 Mojmap mappings before coding;
method names above are the familiar Yarn/Yarn-ish shapes.)

## 5. Optimization layers

Each layer is an independent, toggleable feature so regressions can be isolated.

### A. Cull — don't do work for entities you can't see
- Frustum + **distance** + **behind-camera** rejection before `render`.
- Optional **occlusion** cull (raycast from camera to entity AABB) for dense
  scenes; off by default on first release until tested.
- Skip nametags when beyond a configurable distance; skip shadows beyond a
  smaller distance.
- Reuse the existing `shouldRender` path where possible; inject early-outs at
  HEAD of `render` and skip the per-entity state build.

### B. LOD — cheaper draws at distance
- Distant players/mobs: skip nametag, skip shadow, optionally skip animation
  tick for the entity's model (pose from last tick) — visual-only, no gameplay
  effect.
- Configurable distances (near/mid/far), defaults tuned conservatively.

### C. State / allocation — reduce per-frame churn
- Cache `entity → EntityRenderer` lookup (vanilla does a map lookup per entity).
- Avoid per-entity `AABB`/`Vec3` allocations in culling/occlusion (mutable
  scratch objects).
- Reuse model-part buffers where safe.

### D. Batch — fewer draws where vanilla doesn't help
- Investigate grouping entity models by `RenderType` before flush; only if
  profiling shows state-change cost, since 1.20.1 already flushes per RenderType.

## 6. Milestones

**M0 — scaffold (repo, build, CI)**
- Gradle + Fabric Loom, Java 17, Mojmap, Mixin, entrypoint, empty config.
- GitHub Actions: `./gradlew build` on push; jar artifact.

**M1 — Cull (the 80/20 slice)**
- Distance + behind-camera cull; nametag/shadow distance cuts.
- Acceptance: measurable FPS/1% low gain in the armor-stand scene; no visible
  pop-in at default distances; toggles work.

**M2 — LOD**
- Distant pose/animation skip, shadow/nametag LOD, configurable ranges.

**M3 — Allocation/state**
- Renderer cache, scratch objects, measure with `spark` allocation profile.

**M4 — Occlusion (opt-in)**
- Raycast occlusion for dense scenes; default off until proven.

**M5 — Config screen**
- JSON config + simple in-game screen (optional ModMenu entry). No hard
  dependency on Cloth Config unless needed.

**M6 — Release**
- Modrinth project, versioned jar, changelog, launcher preset entry.

## 7. Repo layout and toolchain

```
null-engine/
├─ build.gradle(.kts)        Fabric Loom, Java 17, Mojmap
├─ gradle.properties         minecraft_version=1.20.1, loader, yarn/mojmap, mod_version
├─ src/main/java/com/crestlauncher/nullengine/
│    ├─ NullEngineClient.java  ClientModInitializer
│    ├─ config/Config.java   JSON config + defaults
│    ├─ cull/                frustum/distance/occlusion
│    ├─ lod/                 nametag/shadow/pose LOD
│    ├─ mixin/               narrow, documented mixins
│    └─ bench/               debug counters (optional)
├─ src/main/resources/       fabric.mod.json, mixins.json, lang, icon
└─ .github/workflows/build.yml
```

Decisions:
- **Mojmap** (not Yarn) so the same code ports to NeoForge/Forge later.
- Mixins: `@Inject`/`@Redirect` preferred; `@Overwrite` only when profiling
  proves the wrapper allocation matters (see MoreCulling issue #409 as a
  cautionary tale).
- License: MIT or LGPL-3.0 (perf mods commonly LGPL); decide before publishing.

## 8. Compatibility test matrix

- Sodium 0.5.x (1.20.1) — must not fight chunk renderer; entity path is separate.
- Iris 1.6.x — shadows/nametags LOD must respect shader pipelines.
- EntityCulling — should stack (ours = distance/LOD, theirs = occlusion raycast);
  detect and warn if both do occlusion.
- MoreCulling — stack; avoid double-culling the same model faces.
- Lithium, ModernFix, ImmediatelyFast — smoke test.
- Vanilla — baseline.

## 9. Benchmark harness

Scenes (all reproducible):
1. **Armor stands** — `/summon` ring/grid, 1k / 5k / 11k.
2. **Mob farm** — dense hostile mobs in a box.
3. **Lobby** — many players + nametags (MCC-style if reproducible locally).
4. **Empty world** — regression check (mod must not cost anything).

Metrics: average FPS, **1% low**, frame time p50/p95/p99, CPU time in entity
render (spark), allocation rate (spark). Record on a fixed render distance and
seed; publish before/after tables in the repo.

## 10. Acceptance criteria (v1)

- Armor-stand scene (5k+): **≥20% average FPS** and **≥15% better 1% low** with
  the engine on vs off (target; refine after first baseline).
- Empty world: within noise (±2%) of vanilla.
- Zero new per-frame allocations in the cull/LOD hot path (spark).
- No visual regressions at default distances across the compatibility matrix.
- Toggle + config persist across restarts.

## 11. Risks

- **Mixin fragility** across 1.20.x point releases (pin exact version in
  `gradle.properties`; CI catches mapping breaks).
- **Over-culling** pop-in (default distances conservative; per-feature toggles).
- **Iris/shader interactions** (gate LOD when shaders active; test).
- **Scope creep** into chunk/block rendering (resist; separate module later).

## 12. Distribution

- Modrinth project `nullengine` (Fabric, 1.20.1), LGPL-3.0.
- Launcher: add to the 1.20.1 Fabric performance preset once v1 ships; keep it
  optional until it's proven.
- Versioning: `mod_version` semver; tag releases; CI uploads the jar.

## 13. Explicitly out of scope (later plans)

- 26.x / newest 1.21.x: new submit-node pipeline; needs its own design.
- NeoForge/Forge ports.
- 1.8.x legacy (Turbo-Nametags-style work).
- Crest HUD (see `HUD.md`).

## 14. Clean-room and licensing

- Behavior derived only from **public documentation, the Minecraft wiki, and our
  own profiling**.
- No Lunar jars, no decompiled Lua n/Apollo code, no copied source. If a
  technique is discovered independently, document the reasoning in the PR.
- Keep a short `CLEANROOM.md` note in the repo stating the above.

## 15. Repo creation checklist (run when out of Plan mode)

```bash
# from the launcher repo root, or any dir
gh repo create CrestLauncher/null-engine --public \
  --description "NULL Engine — Nothing Unnecessary Loaded, Lazily (Fabric 1.20.1)"
# then scaffold with Fabric example mod and push
```

Decide first: **public vs private** (recommend public + MIT/LGPL if it's meant
to be community-facing; private until v1 if you want to keep it closed).