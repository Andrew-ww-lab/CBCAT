# CBCAT Fix 1.2.0.33 refactoring report

27 November 2026 · Minecraft 1.21.1 · NeoForge · `codex/radars-5-ea-compat`

## A–C. Summary, starting point and final structure

This release separates ammunition catalog presentation from mod initialization, shares persistent-state readers between two upstream entity classes, reduces repeated geometry allocation, and updates JEI integration. The baseline was the existing development tree with uncommitted source and resource changes. The artifact comparison uses the local 1.2.0.32 JAR. The dependency versions and gameplay configuration were held constant.

The [architecture guide](ARCHITECTURE.md) maps registration, crafting, storage, rendering, configuration, network state, integration gates, build inputs and development utilities to their owners. Gradle model generation now lives in a dedicated script. NeoForge registration and lifecycle discovery remain the entry points.

## D–J. Code ownership, duplication and upstream APIs

| Area | Result |
|---|---|
| D. Removed code | Removed an unused private tier field and unused imports. Legacy registrations and reflective entry points still have runtime consumers. |
| E. Consolidated responsibilities | The two upstream entity hierarchies share stored-state decoding through RocketFlightState. Each mixin supplies its class-specific defaults. |
| F. Reorganized classes | AmmunitionCatalog owns creative entries and their rocket mappings. RadarFuzes replaces the misleading SableGuidanceCompat name and sits alongside other compatibility code. |
| G. Consolidated methods | Shared durability and motor-mass readers, shared block-tier lookup, and a single stored tier-index decoder with the historical clamping behavior. |
| H. Removed duplication | Root blocks, extension blocks and interaction lookup share tier resolution. The pile renderer reads the independent-placement mode once per pile. |
| I. Native APIs | The JEI plugin uses ISubtypeInterpreter and preserves existing subtype identity strings. Three client listeners use NeoForge event-bus inference. Crafting continues to use the Create and CBC stack components. |
| J. Mixins | All 94 declarations remain. A development client read the compiled target declarations, asked the production plugin which to enable, and loaded 141 enabled target references. The plugin skipped two older Radars targets. Several mixins target the same class. Loading a target validates transformation, while conditional hooks also depend on the interaction exercised. |

## K–P. Runtime, networking and compatibility

| Area | Result |
|---|---|
| K. CPU | Precompiled the legacy small-pod identifier pattern, reused the registry lookup and cached immutable geometry bases for the finite set of directions. The benchmark below covers the geometry change. |
| L. Memory | Reused direction bases and their vectors. Client impact feedback now reuses its world reference while the world is the same. |
| M. Rendering | Hoisted repeated pile and particle settings reads. Both client profiles loaded an existing world. Exhaustive visual comparison of every model was outside the runtime sample. |
| N. Network | Reviewed stack stream codecs, block-entity synchronization and entity spawn state. The existing wire layout and update ownership were retained. Network traffic was not benchmarked. |
| O. Serialization | Both upstream entity types use the same historical-field decoding. Registry IDs, NBT keys and stack component IDs retain their prior meanings. |
| P. Optional integration | Base and integrated server runtimes exercised the classloading boundaries. A full client exercised JEI discovery and mixin selection. Sable assembly and return preserved the module-equipped round in the integrated server checks. |

## Q–U. Resources, build and saves

| Area | Result |
|---|---|
| Q. Resources | Parsed 685 resource JSON files with duplicate-key checking. Compared all 820 packaged assets/data entries, including directory entries, to 1.2.0.32 by name and contents. They match. The Ukrainian catalog has three extra keys for upstream or historical names. |
| R. Configuration | Existing server defaults and config identities remain in place. Profiles select optional runtime dependencies independently of gameplay settings. |
| S. Build | Extracted model generation to gradle/rocket-models.gradle. The existing task names, inputs, outputs and processResources dependencies are preserved. Packaging checks found no audit classes. Local build, runtime and profiler products stay outside the release JAR. |
| T. Documentation | Updated README, added the developer architecture guide and documented storage ownership, legacy handling, client/server boundaries and the real-world validation entry points. |
| U. Saves | Used copies of existing saves. The client loaded the overworld in both profiles. Server checks included storage round-trips. Historical IDs and old readers remain available. |

## V. Regression results

| Check | Observed result |
|---|---|
| Production build | Gradle compiled, processed resources and built the JAR. The default test task reports NO-SOURCE. |
| Dedicated server | Base, Radars, Arcon and full profiles each completed 71 recipe cases. The first base-only diagnostic harness referenced Sable during discovery. An isolated base harness completed the suite with the minimal runtime. |
| Content and assembly | The actual server emitted both success markers, 259 content assertions and 3,277 assembly assertions. The development checks now exercise the active recipe layouts, filled cartridges, configured inputs and retired AP behavior. Production recipes were not changed to satisfy old expectations. |
| Development client | Base and full clients loaded an existing normal overworld. Full client confirmed JEI lists for rails and pods and both Mixer and Press recipe cards. |
| Packaged output | 1,173,895 bytes. Resource comparison and absence of test harness classes verified on the final artifact. |

Local evidence is under `build/refactor33/`. The main logs are `minimal.log`, `radars-server.log`, `arcon-server.log`, `full-server.log`, `base-client.log`, `mixin-client.log`, `assembly-families.log`, `compiler.log` and `warm.log`.

## W. Before and after

| Metric | Baseline | Final |
|---|---:|---:|
| Production Java files | 216 | 217 |
| Compiled classes, including nested | 262 | 266 |
| Classfile methods, including generated methods | 1,581 | 1,603 |
| Physical Java source lines | 13,335 | 13,400 |
| Declared mixins | 94 | 94 |
| Source resource files | 716 | 716 |
| JAR bytes | 1,169,389 | 1,173,895 |
| Warm Gradle build | 1 s | 1 s |
| Compiler diagnostics | Baseline compile up to date, count unavailable | Forced compile emitted a general deprecation note, zero explicit warning lines |
| Default Gradle tests | NO-SOURCE | NO-SOURCE |
| Development assembly checks | Stale expectations failed on active recipe layouts | Content and assembly suites passed |
| Geometry allocation, bytes per lookup | 144 | 0 |
| Geometry lookup, median ns | 68.93 | 36.95 |

The added catalog boundary, records and compiler-generated members account for a modest increase in size. The geometry measurement used the old and new implementations in the same server JVM, verified equal values for six directions, warmed both implementations, alternated samples of 200,000 calls and used the JVM thread allocation counter. The result applies to the lookup itself.

## X–Z. Remaining debt, decisions and limits

Existing diagnostics include missing upstream CBCAT model references and 24 JEI empty-stack warnings in both the comparison client log and the final client log. Some optional dependency mixins report absent classes. These require separate upstream or integration investigation before removing assets or suppressing messages.

No migration, dependency contract change or gameplay decision was required for this release. The review did not reactivate frozen systems. Whole-client FPS, whole-server tick time, network throughput, every optional-mod combination and every historical save format were not measured. The reported runtime checks cover the listed profiles and interactions.
