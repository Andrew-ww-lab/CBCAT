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
| mixin | Targets and injection points for dependency classes. cbcatfix.mixins.json separates client entries. CbcatFixMixinPlugin gates optional targets by mod presence. RadarLauncherTimingMixin uses optional injection points for the launch checks in Radars 5.1. |

## State, storage and compatibility

The authoritative stored round is an ItemStack. Native CBC components hold its projectile and fuze. RocketComponents supplies the module socket, individual controller address and propellant count. The server handles mutations. Each pod or pile stores its individual rounds. Moving a round must preserve the entire stack, including components belonging to another mod. The read-only list returned by RocketBlockEntity.getRockets is a live view. Its elements are mutable Minecraft stacks, so callers that take ownership should request a copy.

Entity persistence uses Minecraft NBT. RocketFlightState reads the common durability versions and mass fallback for both CBCAT base classes. The mixins supply their own class defaults. Keep old NBT keys and the order of spawn-buffer fields stable. The server owns entity state. Item component stream codecs, block-entity updates, additional spawn data and synced entity data serve different lifetimes.

RocketLoadout computes the mass of the body, charges and propellant at launch. RocketFlightState reconstructs this mass from the saved tier and counts on reload. For older rounds with only a burn duration, drag assumes one fuel unit and the saved duration still controls the motor. Version 1.2.0.81 appends the loadout mass as a float to the spawn data. Update clients and servers together.

RocketBallistics supplies the same post-burnout drag to CBC and RadarRocketModel. The fraction of velocity lost per tick is `0.225 × body factor / launch mass` at normal air density. The small, medium and large factors are 0.95, 1 and 1.05. A medium rocket with one charge and one fuel unit retains its previous drag of 0.015. All sizes use a base vertical acceleration of −0.04 blocks per tick squared. The server gravity multiplier and CBC dimension settings still apply.

Sable assembly moves a storage snapshot through LauncherTransfer. The source is cleared on successful receipt. The optional path is loaded only for installations with Sable. The Radars mount adapter registers during common setup when Radars is present.

RadarLauncherCompat exposes the next armed slot as a ballistic shot. RadarRocketModel snapshots the motor, airframe and dimension settings on the server thread. Worker simulations reuse the powered motion from RocketBallistics and switch to gravity and air drag at burnout. Radars controls prediction, turret movement and permission to fire. RadarLauncherTimingMixin supplies the accelerating flight time for turn scheduling and checks the current launcher orientation before firing.

In Artillery Mode, the immediate launch check compares the physical elevation after any Sable world transform with the current solution's pitch. This keeps a launcher from firing along a low path while the mount is rising toward a high arc. The 0.15° tolerance matches the physical pitch cap used by Radars for big cannons. Radars still chooses the arc and checks the actual path for target contact, obstacles and safe zones.

A module stores a controller address. During powered flight after launcher clearance, the server reads the bound controller's selected contact through RadarNetworkApi. The module drives the shared RocketSteering controller. A missing contact, unavailable dimension or unloaded controller suspends steering.

Radiologistics 1.1.4 supplies the optional node factory, editor and evaluation engine. RadioNodeFactoryMixin and RadioNodeEditorMixin are gated by the mod plugin. ModuleNodeScreen edits a draft. RadioMenu validates its owning hand and initial item, channel, graph topology and local node types before storing module_graph. RocketFlightState holds one ModuleGraph per active projectile. Persist age and memory, then rebuild the evaluation cache after loading. RadioLink samples the bound transmitter and publishes a per-computer snapshot after the entity ticks. RadioTelemetry serves the editor copy at a lower rate. Client previews never drive server evaluation. ModuleProgram remains available for pre-existing script items.

Rocket Rack ends (PART zero) own the slots, anchor and redstone latch. Positive PART values are repeatable extensions, including PART two in older worlds. FACING follows the surface and MOUNT records the side of the base. FREE preserves legacy unanchored racks. Each extension can mount on its own support or attach to the preceding aligned piece. An extension without an end has no inventory or redstone connection. RocketRackMount transforms collision shapes and slot centres. Manual loading, the preview and manual extraction measure the hit against eligible centres. Automatic firing retains its independent cursor. The rack generator reads slot counts from RocketRackBlock. Older large racks retain their original rocket in slot zero, with slot one empty. Only the original single-slot save format can request automatic extensions during migration.

The projectile starts at the rendered slot centre. RocketFlightState tracks travel relative to the carrier across the full assembled length. Only the launching projectile can pass through its own rack sections. The same entity continues in free flight when its rear clears the last section. Spawn packets and saves retain the rack path and remaining distance. The renderer uses the rack support to align the model until the rear clears the rail. The preview, loaded rocket and sliding projectile select one of four rack models from the live occupancy of the two adjacent slots, including aligned parallel ends. The support-facing fin stays folded. Side fins open independently on empty sides. The rear faces of the casing and fins sit slightly forward of the nozzle to avoid depth conflicts. After clearance the renderer switches to the full item model.

RocketRackSignal traverses loaded sections on neighbour changes. Side contact joins racks of the same size and direction. Axial connections stop at another end. All ends latch before a shot. The first end in BlockPos order persists the group's NextRack cursor, independent of the input position. Each end also saves its own NextSlot. Cancelled entity joins return the reserved stack. No rack requires cannon assembly.

Legacy rail registrations, block entities, drops and model resources support old saves. Their production and normal placement are disabled. Preserve passive legacy equipment data when editing serialization. Preserve the names of registered types when reorganizing Java packages.

## Resources and build

- src/main/resources/assets contains client assets and translations. Namespace overlays deliberately replace selected dependency assets.
- src/main/resources/data contains recipes, tags, loot and other server data. A recipe gated by a false NeoForge condition can intentionally suppress a dependency recipe with the same ID.
- gradle/rocket-models.gradle generates pod and rack meshes, four fin configurations for racks, and folded stack models. The generators read source assets and RocketMounts geometry constants and write only to build/generated. processResources depends on both generators.
- art_reference and visual_asset_audit hold working references. dev contains opt-in assembly checks, compatibility probes and asset utilities. docs contains design history as well as current release reports.

Build with `./gradlew.bat build`. Use `./gradlew.bat runClient -PintegrationProfile=base` for the mandatory runtime or `-PintegrationProfile=full` for the full integration set. Intermediate profiles are radars and arcon. Add `-PrunDirectory=<copy>` to select a runtime directory. For a client copy containing an existing save under saves, `-PquickPlayWorld=<folder>` loads it. The dedicated-server task is runServer. Compile-only optional JARs may still be required to compile the source when testing a minimal runtime.

The default Gradle test task has no unit-test source. dev/check-integrations.ps1 runs opt-in server checks against an existing world and checks the in-game completion marker. A Gradle exit code alone does not prove a server audit passed. Check the report for the state of individual suites.

## Extending the project

Register content in its owning registry, provide matching data and assets, then add its catalog presentation. Put client integrations behind client lifecycle discovery. Keep optional dependency types out of common signatures. When changing persistence, test a populated item, an empty slot, a legacy save and a client tracking the entity after it already exists. When changing a generator, compare packaged assets and exercise resource loading in the client.
