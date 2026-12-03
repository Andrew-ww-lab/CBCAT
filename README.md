# CBCAT Fix / Sable Rocket

Rocket launcher progression, ammunition, loading assistance and compatibility
fixes for Create Big Cannons: Advanced Technologies on Minecraft 1.21.1 NeoForge.

See [Developer architecture](docs/ARCHITECTURE.md) for data ownership, integration boundaries and validation.

## Installation

Install the mod on both client and server, together with Create, Create Big
Cannons, CBC: Advanced Technologies and their required libraries. Use Java 21.
Do not install a second CBCAT Fix JAR alongside an older version.

The development baseline is NeoForge 21.1.262, Create 6.0.10, CBC 5.11.7,
CBCAT 0.1.4c and RitchiesProjectileLib 2.1.2. Create also requires Flywheel,
Ponder and Registrate. The loader's accepted version ranges are in
`src/main/resources/META-INF/neoforge.mods.toml`; broader ranges do not mean
every version combination has been tested.

Sable, Create: Radars, Create: Kaboom, Jade and JEI are optional integrations.
The development build uses Sable 2.0.6, Radars 5.1.3-nightly,
Jade 15.10.6 and JEI 19.27.0.340. Public Radars 0.4.x is not a substitute for
the Radars 5 API used here. Aeronautics is included in the full development
profile but is not a required dependency of this mod. Its 1.3.2 bundle includes
Simulated and Offroad 1.3.2. Arcon 1.05-prerelease-2.4 is available in the
`arcon` and `full` development profiles. Kaboom 1.0.0-EA is excluded from all
profiles because its Radars adapter uses an incompatible API.

## Launchers and ammunition

- Payload update: Small Smoke uses the heavy-autocannon smoke shell; Large Cluster retains its selected submunitions
  (8 or 16); Large FLAK uses the existing large FLAK shell effect.
  Mechanical Crafters store the supplied charge and propellant quantities on the output item.
- AP rockets of every size are removed without replacement. Hidden registry
  tombstones let legacy stacks/projectiles disappear without missing-ID failures.
  AP cannon and autocannon ammunition remain available.
- Heavy-autocannon FLAK shells and Medium FLAK rockets share a forward airburst.
  Large FLAK uses the same cone with more fragments. Fuzes control detonation;
  default counts are 64/160 (32 for small rockets), doubled by two rocket payloads. Fragment speed is
  18 blocks/tick inside a 22-degree half-angle cone, independent of carrier speed.
  Small/medium/large fragments travel at most 5/10/20 blocks; cover consumes their momentum and reduces
  damage behind it. Strong CBC armor stops them.
- Cluster rockets release submunitions in an 8-degree half-angle cone, at up to
  4 blocks/tick, with a 600-tick lifetime. Their configured fuzes still apply.
- Maximum launcher length, including the breech: Small 3, Medium 5, Large 8 blocks.
- Assembly prepares the launcher for 20 / 40 / 100 ticks respectively.
- Insert rockets into individual compatible empty tubes. A Mechanical Arm can also load an assembled pod while its breech occupies the selected deposit position.
  Removal and fuze editing preserve individual rocket data.
- Hold a rocket and aim at an existing launcher or rocket pile to preview the
  next valid position. Empty ground intentionally has no placement hint.
- Hold Shift over items for Create-style summaries. The Small launcher has
  an introductory Ponder scene; the four new payloads have
  a shared payload tutorial, including fuel/payload variants.
- Existing Rapid Cycling and Traverse sections have standard launcher behavior.
  Their registry entries remain available for old saves.
- Cluster assembly requires eight fuzed submunitions. Each secondary fuze is
  retained separately from the main fuze. Consult JEI for the current recipes.

## Building

Use the committed Gradle wrapper with Java 21. Supply the exact local dependency
JARs declared by `build.gradle` in `libs/`, obtained from their publishers.
Some development integrations are early-access distributions. Do not substitute
similarly named public releases without checking their APIs.

```powershell
./gradlew.bat build
./gradlew.bat runClient -PminimalRuntime
./gradlew.bat runClient -PintegrationProfile=full
./gradlew.bat verifyLocalDependencies -PintegrationProfile=full
```

`integrationProfile` selects `base` (required mods only), `radars`
(Sable/Aeronautics + Radars + Jade/JEI), `arcon` (Sable/Aeronautics + Arcon +
Jade/JEI), or `full` (default: both Radars and Arcon). `minimalRuntime` remains an alias
for `base`. Compile-only adapters still need their declared local JARs.
Compilation verifies local dependency hashes against `libs/dependencies.json`.

Run the dedicated-server compatibility matrix against an existing server world:

```powershell
./dev/check-integrations.ps1 -ServerDirectory <existing-server-directory> -Offline
```

The script checks both Gradle status and audit completion markers. It refuses
to create a new world. Use an existing backed-up validation world; the game saves
it during normal shutdown. Logs are written to `build/integration-checks/`.

The release version has one source: `mod_version` in `gradle.properties`.
The Sable development version is controlled by `sable_version`.
Use `-PverboseDiagnostics` only when detailed Mixin logs/exports are needed.
Optional audit harnesses under `dev/` are not part of the release JAR.

## Release status and licensing

The current dependency update and its validation limits are documented in the
[integration report](docs/integration-upgrade-20261018.md). Kaboom 1.0.0-EA is
excluded due to its incompatible Radars weapon adapter; a compatible update is
pending. See the earlier
[audit report](docs/prerelease-audit-20261012.md) for runtime results, known
upstream warnings and remaining optional manual checks. This does not establish
compatibility with untested newer dependency versions.

Module gear/spring markings now use original procedural geometry; see
[their provenance](docs/module-marking-provenance.md). DrLuckily has confirmed
that the older projectile PNGs and launch recording also originate from CBCAT
and are covered by the permission for CBCAT material used here. Original project code is licensed
under MIT, copyright 2026 DrLuckily; see [LICENSE](LICENSE) and
[third-party notices](THIRD_PARTY_NOTICES.md).
Dependency licenses are not covered by this project's MIT metadata label.

Report reproducible issues at [the project issue tracker](https://github.com/Andrew-ww-lab/CBCAT/issues).
