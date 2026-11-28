# CBCAT Fix developer architecture

CBCAT Fix extends CBC Advanced Technologies on Minecraft 1.21.1 with NeoForge. The mod is installed on both sides. Java 21, Gradle and ModDevGradle build one production JAR. See the [README](../README.md) for installation and [dependency manifest](../libs/dependencies.json) for pinned local inputs.

## Ownership and entry points

| Area | Responsibility |
|---|---|
| CbcatFix | Registers deferred registries, event listeners, server config, sounds and block-entity extensions during the NeoForge lifecycle. CBCAT recipe serializers are initialized before registry events. |
| munitions | Native CBC/CBCAT item, block and entity extensions. CbcatFixMunitions owns registrations. AmmunitionCatalog populates creative entries after upstream entries exist. The loading package owns large-shell loading variants. |
| crafting | Reads native fuze and projectile ItemStack components. Recipe mixins call these checks during matching and assembly. Mechanical-crafting output must reflect the actual input stacks. |
| rocket | Ground piles, layout and interaction, mounted storage, cooldowns, Sable transfers, models' shared coordinate conventions and per-entity state. RocketTargetResolver resolves an interaction with an extension block back to its root and slot. |
| balance and config | BalanceDefaults supplies defaults. CbcatFixConfig defines the server configuration. Persistent item identities are independent of these values. |
| client | Renderers, placement previews, model registration, sounds, tooltips and Ponder. Client renderers read synchronized state. Resource reloads rebuild the model index. Client level unload clears the tracked sound instances. |
| compat | JEI and Jade discovery entry points and integrations. RadarFuzes identifies the optional dependency's item without resolving Radars classes on a base server. |
| mixin | Targets and injection points for dependency classes. cbcatfix.mixins.json separates client entries. CbcatFixMixinPlugin gates optional targets using mod presence and, where two Radars versions differ, target class availability. |

## State, storage and compatibility

The authoritative stored round is an ItemStack. Native CBC components hold its projectile and fuze. RocketComponents supplies the module socket, individual controller address and propellant count. The server handles mutations. Each pod or pile stores its individual rounds. Moving a round must preserve the entire stack, including components belonging to another mod. The read-only list returned by RocketBlockEntity.getRockets is a live view. Its elements are mutable Minecraft stacks, so callers that take ownership should request a copy.

Entity persistence uses Minecraft NBT. RocketFlightState reads the common durability versions and mass fallback for both CBCAT base classes. The mixins supply their own class defaults. Keep old NBT keys and the order of spawn-buffer fields stable. The server owns entity state. Item component stream codecs, block-entity updates, additional spawn data and synced entity data serve different lifetimes.

Sable assembly moves a storage snapshot through LauncherTransfer. The source is cleared on successful receipt. The optional path is loaded only for installations with Sable. The Radars mount adapter registers during common setup when Radars is present. A module stores a controller address. During powered flight after launcher clearance, the server reads the bound controller's selected contact through RadarNetworkApi. The module drives the shared RocketSteering controller. A missing contact, unavailable dimension or unloaded controller suspends steering.

Legacy rail registrations, block entities, drops and model resources support old saves. Their production and normal placement are disabled. Preserve passive legacy equipment data when editing serialization. Preserve the names of registered types when reorganizing Java packages.

## Resources and build

- src/main/resources/assets contains client assets and translations. Namespace overlays deliberately replace selected dependency assets.
- src/main/resources/data contains recipes, tags, loot and other server data. A recipe gated by a false NeoForge condition can intentionally suppress a dependency recipe with the same ID.
- gradle/rocket-models.gradle generates pod meshes and folded stack models. The generators read source assets and RocketMounts geometry constants and write only to build/generated. processResources depends on both generators.
- art_reference and visual_asset_audit hold working references. dev contains opt-in assembly checks, compatibility probes and asset utilities. docs contains design history as well as current release reports.

Build with `./gradlew.bat build`. Use `./gradlew.bat runClient -PintegrationProfile=base` for the mandatory runtime or `-PintegrationProfile=full` for the full integration set. Intermediate profiles are radars and arcon. Add `-PrunDirectory=<copy>` to select a runtime directory. For a client copy containing an existing save under saves, `-PquickPlayWorld=<folder>` loads it. The dedicated-server task is runServer. Compile-only optional JARs may still be required to compile the source when testing a minimal runtime.

The default Gradle test task has no unit-test source. dev/check-integrations.ps1 runs opt-in server checks against an existing world and checks the in-game completion marker. A Gradle exit code alone does not prove a server audit passed. Check the report for the state of individual suites.

## Extending the project

Register content in its owning registry, provide matching data and assets, then add its catalog presentation. Put client integrations behind client lifecycle discovery. Keep optional dependency types out of common signatures. When changing persistence, test a populated item, an empty slot, a legacy save and a client tracking the entity after it already exists. When changing a generator, compare packaged assets and exercise resource loading in the client.
