# Changelog

## 1.2.0.85

Update the client and server together. Keep the existing mod ID `cbcatfix` and replace the older JAR.

### Fixed

- Large cluster rockets now release 8, 16 or 24 submunitions with one, two or three charges. HE, HEF, FLAK and Smoke retain each individual fuze in crafting order, including after a world reload. A single cluster shell still holds eight.
- The partially filled heavy autocannon cartridge now uses its casing texture for particles.
- With Armored Constructs and JEI installed, JEI skips the empty spacers in Arcon’s creative tab. The tab keeps its layout.
- Updated Ponder and JEI descriptions in English and Ukrainian to explain the three charge counts.

## 1.2.0.84

### FLAK

- Small, medium and large FLAK rockets release 32, 80 and 200 fragments per charge. Heavy autocannon rounds and their cluster variants use the medium profile. Large cannon shells use the large profile. The standard CBC light autocannon round keeps its original behavior.
- About 60% of fragments travel forward, 30% spread to the sides and 10% travel backward. Each fragment travels up to 7, 14 or 26 blocks and deals up to 3, 5 or 7 health points, depending on caliber. Distance and cover reduce damage. Armor and normal damage cooldowns apply.
- Opening blasts have less effect on terrain. Existing CBC fuzes still determine when the burst opens.
- Added caliber-specific flashes, smoke, short trails, flyby sounds and material effects. Client particle limits leave server damage unchanged.
- The previous standard FLAK preset upgrades automatically. Servers that customized any of the eight changed values keep that group of settings.

## 1.2.0.83

- On chunk load, restore saved ground rockets when a matching segment identifies the original orientation. Repair missing body sections and clear orphaned pieces.

## 1.2.0.82

- Updated the ART logo in the mod, resource pack, README and recipe editor.

## Changes from 1.2.0.50 through 1.2.0.81

- Added redstone rocket racks for floors, walls and ceilings. Small, medium and large racks hold 5, 3 and 2 rockets. Matching parallel racks take turns firing one rocket per pulse.
- Added nearest-slot loading, placement previews and contextual fin folding. Rockets accelerate along the full rack before steering begins.
- Mechanical Arms can transfer rockets from ground piles. Fuzes and control modules can be fitted on a pile, rack or launcher.
- Added onboard node graphs, radio commands and per-rocket telemetry for Create: Radiologistics. Each rocket runs its own program.
- Updated radar aiming to account for acceleration and fuel. The onboard control module continues to guide the rocket independently.
- Rocket mass and body size affect drag. All sizes use the same gravity.

## 1.2.0.49

### Added

- Heavy-autocannon FLAK shell, cartridge support and Medium FLAK rocket variants.

- Small Smoke, Large Cluster and Large FLAK rockets with existing
  fuel/payload variants, recipes, Ukrainian/English descriptions and Ponder.
- Opt-in payload runtime checks in `dev/payload-checks` for disposable saves.
- Separate base, Radars, Arcon and full development profiles, local dependency
  SHA-512 verification, and an automated dedicated-server compatibility matrix.
- Small launcher Ponder introduction and Shift summaries for launchers,
  modules and ammunition.
- Individual rocket slot loading, compact placed rocket stacks and Create
  placement assistance for existing launchers and piles.
- Mechanical Crafters assemble 12 configurable rocket families. JEI shows examples in the native Create category.
- The creative tab groups rockets by size and preserves extra item variants contributed by other mods.
- Legacy Rapid Cycling and Traverse sections keep their registry IDs and behave as standard sections.
- Launcher side-lane assembly, shared arming and sequential firing.

### Changed

- Airburst opening blasts now damage nearby blocks with CBC armor-aware resistance (power 1/1.5/2), while using a smaller independent flash/smoke presentation. Native sparks and small CBC smoke puffs supplement material impacts without changing fragment count, speed, damage or range.

- FLAK proximity detonations now use the fuze's actual detonation point across rocket sizes. Opening flashes follow the authoritative CBC explosion, large shells reject repeated detonation, and fragment impacts reuse CBC material effects with bounded client audio.
- Airburst now enforces caliber-specific 5/10/20-block traveled-distance limits, spends fragment energy on cover, scales residual entity damage, and synchronizes penetration/termination changes promptly.
- FLAK uses a compact CBC opening burst, layered CBC audio, size-scaled smoke and short visible tracers. Small/medium/large bursts contain 32/64/160 fragments (double with two payloads), at 18 blocks/tick in a 22-degree half-angle cone. Fragments respect armor and break vulnerable materials more effectively; spawn data fixes missing initial client fragments.

- Removed the experimental thermobaric rocket, warhead and all associated content.

- Removed all AP rockets without compensation; retained hidden legacy IDs for
  safe cleanup. AP-only rocket tuning and names were removed. Cannon and
  autocannon AP ammunition are unchanged.
- Smoke/FLAK/cluster rockets share source-ammunition effects. Cluster rockets
  emit 8/16 submunitions and preserve both input fuze sets for double payload.
- Development integrations now use Radars 5.0-EA-3.1.4, Arcon
  1.05-prerelease-2.4 and the Aeronautics/Simulated/Offroad 1.3.2 bundle.
- Development toolchain updated to NeoForge 21.1.262 and ModDevGradle 2.0.148;
  Java 21 and Gradle 8.9 retained.
- Incompatible Kaboom 1.0.0-EA removed from automatic development loading.
- Maximum Small / Medium / Large launcher lengths are 3 / 5 / 8 blocks,
  including the breech; preparation lasts 20 / 40 / 100 ticks.
- Medium and Large recipes use steel structural materials and mechanisms.
- Cluster recipes consume eight fuzed submunitions and retain their fuze data.
- Module markings use original procedural gear and spring symbols instead of
  contours extracted from dependency artwork.
- Placement hints no longer appear over empty ground.

### Fixed

- Large FLAK now releases a forward CBC shrapnel cone instead of spherical AP rounds.

- Corrected new rocket model inheritance and variant parents; each uses its
  size's carrier and the source payload's textures, including small smoke.
- Cluster rocket submunitions now have a 600-tick lifetime, a narrow local
  release cone and a capped speed instead of the shell's short, wide dispersal.
- Ammunition component transfer, cluster payload visuals and ordinary HE
  rocket behavior.
- Exact slot rendering and interaction, launcher state preservation through
  disassembly, and invalid placement preview suppression.
- CBC dependency ordering that could close an optional-mod loading cycle.
- Corrected the steel launcher rail's missing particle texture reference.

### Compatibility

- Development Radars baseline updated to the user-supplied 5.1.3-nightly.
  Adapted weapon context, contact snapshots and airborne RWR type identifiers.
  Older Radars versions no longer satisfy the optional dependency minimum.
- Radars 5 electronic-warfare integration uses its public chaff, jamming and
  RWR APIs.
- Sable remains optional. Development compile/runtime baseline updated from
  2.0.5 to 2.0.6 for NeoForge 1.21.1.
- Jade and JEI integrations remain optional; Kaboom internals are not used.

### Performance

- Launcher geometry, stack shapes and stable render bounds use shared/cached
  sources. Arming corrections use vanilla tracked data rather than full
  contraption snapshots each tick.
- Verbose Mixin diagnostics and class exports are now opt-in for development.

### Internal

- Removed unused Java imports and consolidated rocket-item detection.
- Replaced the Mixin into our own large-rocket item factories with direct
  configuration calls, preserving one configuration pass per projectile.
- NeoForge and Sable build versions come from Gradle properties.
- Updated project description and issue tracker metadata; added build and
  installation documentation.
- Recorded DrLuckily's permission for CBCAT material, including the older
  projectile PNGs and launch recording, closing the resource-provenance gate.

### Known Issues

- Kaboom 1.0.0-EA calls the old Radars weapon-context API and crashes during
  weapon profile resolution with Radars 3.1.x. A compatible Kaboom update is pending.
- Known upstream missing-texture warnings and optional manual checks are
  documented in the pre-release audit report.
- Newer dependency versions other than the explicitly approved Sable update
  have not been adopted or qualified by this changelog.
- The final audit report distinguishes current test results from earlier runs.

## 1.1.0 — Live release — 2026-09-16

This is the live version of the Sable Rocket mod, published on `main`.

- Includes the accumulated rocket implementation, compatibility, balance,
  recipe, resource, and documentation changes from the development branch.
- Cleans up Git tracking of generated builds, caches, IDE files, and local
  Minecraft runtime data while preserving source assets and build dependencies.
- Uses `mod_version` in `gradle.properties` as the authoritative release version.

The previous `main` is preserved unchanged on `codex/main-before-live-1.1.0`.
The release is identified by tag `v1.1.0`.
