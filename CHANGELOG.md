# Changelog

## Post-1.1.0 bugfix backport

- Fix large HE rocket payload defaults to match recipes using the normal CBC HE shell.
- Use the normal CBC HE shell's direct-hit damage while preserving rocket flight parameters.
- Fix the CBC dependency ordering cycle.
- Preserve projectile, fuze, tracer, and cartridge data through heavy-ammunition crafting.
- Preserve cannon mount aim across disassembly and reassembly when its orientation is unchanged.
- Reject welding incompatible horizontal and vertical twin-autocannon layouts.
- Render heavy projectiles and cluster submunitions using their ammunition models.

This selective backport does not include newer Radars integration, dependency upgrades,
launcher progression, placement hints, or balance changes.

## 1.1.0 — Live release — 2026-09-16

This is the live version of the Sable Rocket mod, published on `main`.

- Includes the accumulated rocket implementation, compatibility, balance,
  recipe, resource, and documentation changes from the development branch.
- Cleans up Git tracking of generated builds, caches, IDE files, and local
  Minecraft runtime data while preserving source assets and build dependencies.
- Uses `mod_version` in `gradle.properties` as the authoritative release version.

The previous `main` is preserved unchanged on `codex/main-before-live-1.1.0`.
The release is identified by tag `v1.1.0`.
