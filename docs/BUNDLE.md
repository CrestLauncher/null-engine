# NULL Engine — compatible bundle pins

Pinned, compatible versions of the performance mods NULL Engine is tested
alongside, per Minecraft version. Every version below was checked against
the project's official Modrinth listing (Fabric loader, release channel
unless marked) on 2026-12-24 — **no versions were guessed**: cells marked
`GAP` had no matching Fabric release on the official listing at check time.
Download from the official project pages linked in [Sources](#sources);
do not redistribute jars whose license forbids it (see
[Licenses](#licenses)).

Rows are representative versions per supported series (see
`.github/workflows/build-series.yml` for the full NULL Engine matrix).
Modrinth `game_versions` are ranges in some cases (e.g. a build listed for
`26.1` may also cover `26.1.1`/`26.1.2`); the version number shown is the
release's own number.

| Minecraft | Sodium | Lithium | FerriteCore | ImmediatelyFast | ModernFix | EntityCulling |
| --- | --- | --- | --- | --- | --- | --- |
| 1.17.1 | mc1.17.1-0.3.4 | mc1.17.1-0.7.5 | 3.0.3 | GAP | GAP | 1.5.0-fabric-1.17 |
| 1.18.2 | mc1.18.2-0.4.1 | mc1.18.2-0.10.3 | 4.2.1-fabric | 1.1.12+1.18.2 | 5.18.0+mc1.18.2 | 1.6.1-1.18.2 |
| 1.19.4 | mc1.19.4-0.4.10 | mc1.19.4-0.11.1 | 5.2.0-fabric | 1.2.11+1.19.4-fabric | 5.7.2+mc1.19.4 | 1.12.3 (mc1.19.4) |
| 1.20.1 | mc1.20.1-0.5.13-fabric | mc1.20.1-0.11.4-fabric | 6.0.1 | 1.5.6+1.20.4-fabric | 5.25.2+mc1.20.1 | 1.12.3 (mc1.20.1) |
| 1.20.6 | mc1.20.6-0.5.11 | mc1.20.6-0.12.5 | 6.1.1-fabric (beta) | 1.3.0+1.20.6-fabric | 5.18.0+mc1.20.6 | 1.12.3 (mc1.20.6) |
| 1.21.1 | mc1.21.1-0.8.15-fabric | mc1.21.1-0.15.4-fabric | 7.0.3-fabric | 1.6.15+1.21.1-fabric | 5.25.1+mc1.21.1 | 1.12.3 (mc1.21.1) |
| 1.21.4 | mc1.21.4-0.6.13-fabric | mc1.21.4-0.15.3-fabric | 7.1.3-fabric | 1.8.8+1.21.4-fabric | 5.20.3+mc1.21.4 | 1.12.3 (mc1.21.4) |
| 1.21.8 | mc1.21.8-0.7.3-fabric | mc1.21.8-0.18.1-fabric | 8.0.4-fabric | 1.12.6+1.21.8-fabric | GAP upstream → mVUS fork 5.20.4-beta.54 (beta) | 1.12.3 (mc1.21.8) |
| 1.21.11 | mc1.21.11-0.8.15-fabric | mc1.21.11-0.21.4-fabric | 8.2.0-fabric | 1.14.4+1.21.11-fabric | GAP upstream → mVUS fork 5.26.3-build.2 | 1.12.3 (mc1.21.11) |
| 26.1.2 | mc26.1.2-0.9.4-fabric | mc26.1.2-0.24.7-fabric | 9.0.0-fabric | 1.15.4+26.1-fabric | 5.29.1+mc26.1.2 | 1.12.3 (mc26.1) |
| 26.4.1 | mc26.4-0.9.4-fabric | mc26.4-0.27.1-fabric | 9.0.0-fabric | 1.18.0+26.4-fabric | GAP upstream → mVUS fork 5.27.21-build.3 | 1.12.3 (mc26.4) |

Notes:

- **ModernFix**: upstream Fabric releases jump from 1.21.4 to
  26.1.2 (5.29.1); 1.21.5–1.21.11 and 26.2–26.4.1 are gaps upstream.
  The maintained fork **ModernFix-mVUS** (slug `modernfix-mvus`) fills
  1.21.5/1.21.8/1.21.11/26.x with beta/builds — treat those as less
  battle-tested than upstream releases.
- **ImmediatelyFast on 1.17.1** and **ModernFix on 1.17.1**: no Fabric
  release exists on the official listings (the series predates both
  projects' Fabric support). Omit them from 1.17.x bundles.
- **FerriteCore on 1.20.6** is a beta on Modrinth; everything else above
  is a release-channel build.
- **EntityCulling present changes NULL Engine behaviour**: while it is
  loaded, NULL's occlusion and tick culling are disabled at runtime
  (config screen labels this) to avoid double work.
- Versions for non-representative patches (e.g. 1.21.2, 1.21.3,
  26.1.1, 26.3) were not individually re-verified; pick the listed pin
  only where Modrinth marks the build for that exact game version,
  otherwise take the nearest listed series build explicitly marked
  for your version. Gaps above are marked, not filled by guessing.

## Sources

Official download pages (Modrinth) and source repositories:

| Mod | Download (official) | Source |
| --- | --- | --- |
| Sodium | https://modrinth.com/mod/sodium | https://github.com/CaffeineMC/sodium |
| Lithium | https://modrinth.com/mod/lithium | https://github.com/caffeinemc/lithium-fabric |
| FerriteCore | https://modrinth.com/mod/ferritecore | https://github.com/malte0811/FerriteCore |
| ImmediatelyFast | https://modrinth.com/mod/immediatelyfast | https://github.com/RaphiMC/ImmediatelyFast |
| ModernFix | https://modrinth.com/modernfix | https://github.com/embeddedt/ModernFix |
| ModernFix-mVUS (fork) | https://modrinth.com/mod/modernfix-mvus | https://github.com/coredex-source/ModernFix---mVUS |
| EntityCulling | https://modrinth.com/mod/entityculling | https://github.com/Meldexun/EntityCulling |

## Licenses

As declared on each project's Modrinth listing (check the project page
before redistributing any jar in a Crest Launcher preset):

| Mod | License |
| --- | --- |
| Sodium | Polyform Shield 1.0.0 |
| Lithium | LGPL-3.0-only |
| FerriteCore | MIT |
| ImmediatelyFast | LGPL-3.0-or-later |
| ModernFix | LGPL-3.0-only |
| ModernFix-mVUS | LGPL-3.0-only |
| EntityCulling | tr7zw Protective License (custom; check terms before rebundling) |
