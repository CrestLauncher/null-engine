# Changelog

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