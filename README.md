# NULL Engine

**Nothing Unnecessary Loaded, Lazily.**

A clean-room, client-side **entity-rendering optimization mod for Minecraft
1.20.1 (Fabric)**. It reduces the cost of drawing entities — mobs, players,
items, armor stands, nametags and shadows — without changing how the game looks.

> Status: **1.0.0** — distance culling (M1), nametag LOD (M2), opt-in occlusion
> culling (M4), and an in-game settings screen (ModMenu → NULL Engine → Config).
> See [`docs/ENGINE.md`](docs/ENGINE.md) for the full plan.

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
| `maxEntityDistance` | `96.0` | Entities farther than this (blocks) are not rendered; `<= 0` restores vanilla |
| `maxNametagDistance` | `64.0` | Nametags farther than this are skipped; `<= 0` disables |
| `occlusion` | `false` | Opt-in raycast occlusion culling (costly; can hide things through glass) |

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
