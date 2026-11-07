> 2026-11-07: HIT повністю вилучено з моду: предмети, ракети, рецепти, моделі та реєстрації. Згадки нижче — історія попереднього дизайну, а не поточна функціональність.

Implement the APPROVED ROCKET PAYLOAD UPDATE for the current Sable Rocket / CBCAT Fix project.

Implement the approved design. Do not stop at a proposal or architecture sketch.

Authoritative specification:
docs/rocket-stage-1-decisions-20261028.uk.md

Working branch:
codex/radars-5-ea-compat

The goal is:

REMOVE ALL AP ROCKETS
    +
ADD SMALL SMOKE / MEDIUM HIT / LARGE CLUSTER / LARGE FLAK
    +
REUSE EXISTING SHELL EFFECTS
    +
IMPLEMENT THE APPROVED HIT EFFECT

==================================================
SCOPE AND USER-DECISION RULE
==================================================

This prompt requests implementation of the approved payload design.
The attached guidance-architecture prompt is a STYLE EXAMPLE, not an additional implementation requirement.

Do not expand this task into a guidance rewrite, a new radar system, or the entire long-term rocket roadmap.
Read AGENTS.md and inspect the current working tree first.
Preserve existing user changes. Do not reset, overwrite, or revert unrelated work.
Do not modify dependency JARs.

The gameplay decisions below are ALREADY APPROVED.
Do not ask the user to approve them again.

Resolve routine technical choices using the existing architecture and exact installed APIs.
If a verified API limitation makes the approved behavior impossible, return:

DECISION REQUIRED

Observed:
...

Required behavior:
...

Verified limitation:
...

Options:
A.
B.

Technical recommendation:
...

Gameplay consequence:
...

Continue independent unblocked work.
Do not silently replace physical ship impulses with particles or omit moving-ship burning.

==================================================
PHASE 1 — INSPECT THE ACTUAL PROJECT AND APIs
==================================================

Inspect the exact currently installed CBC, CBCAT, Sable, and optional Radars versions.
Use actual source, dependency sources, or decompiled installed binaries to verify signatures and semantics.
Do not assume APIs from another release.

Trace:

1. rocket item/entity registrations and AP ownership
2. recipes and payload components
3. item -> placed rocket -> launcher slot -> flying projectile serialization
4. fuze-triggered detonation and existing explosion scaling
5. smoke, cluster, and large FLAK source ammunition effects
6. CBC block-damage restrictions and custom explosions
7. Sable coordinate transforms, ship mass, impulse/force application, and block access
8. existing localization, tooltips, JEI/Jade displays, and Ponder registration

Recheck current implementation rather than assuming the design report describes every current code detail.

==================================================
PHASE 2 — APPROVED AMMUNITION LINEUP
==================================================

SMALL SMOKE ROCKET:
- crafted using the heavy-autocannon smoke shell
- inherits that shell's smoke parameters and behavior

MEDIUM HIT ROCKET:
- uses a new HIT thermobaric warhead item instead of a shell
- does NOT require a new autocannon shell
- implements the HIT specification below

LARGE CLUSTER ROCKET:
- accepts any supported existing cluster ammunition
- preserves the chosen ammunition's submunition type and applicable behavior
- emits exactly 8 submunitions normally
- emits exactly 16 with double payload
- double payload requires two matching ammunition types

LARGE FLAK ROCKET:
- crafted using the existing large FLAK shell
- inherits its configured effects and parameters

Keep other existing non-AP rockets.
Do not add the previously discussed HEI rocket or a new HEI/thermobaric autocannon shell.

==================================================
PHASE 3 — REUSE PAYLOAD BEHAVIOR
==================================================

SOURCE AMMUNITION
    -> stored payload identity/data
    -> actual launched rocket
    -> source-equivalent payload effect

Use existing effect entry points or small shared helpers where practical.
Do not create independent copied smoke/FLAK/cluster implementations with diverging balance.
Preserve relevant source ammunition components and configuration.
Do not spawn a replacement shell merely to trigger its tick behavior unless verified necessary and lifecycle-safe.

Inspect available cluster ammunition and explicitly document the supported set.
Use actual registered types/components or a small explicit compatibility mapping.
Do not claim arbitrary unknown future mod ammunition is supported.
Do not accept a recipe input whose payload cannot be reproduced.

==================================================
PHASE 4 — HIT WARHEAD RECIPE
==================================================

Player-facing designation: HIT.
Result: ONE HIT thermobaric warhead.

Shaped recipe:

N N N
N F N
N P N

N = createbigcannons:nitropowder x7
F = create:nozzle x1
P = createbigcannons:gunpowder_pinch x1

The HIT warhead occupies the shell position in medium-rocket crafting.
Double payload consumes TWO HIT warheads.
Preserve existing lightweight / double fuel / double payload rules.
Choose a consistent registry ID and asset naming using project conventions.

==================================================
PHASE 5 — HIT DETONATION LIFECYCLE
==================================================

SUPPORTED FUZE TRIGGERS
    -> one CBC explosion
    -> immediate thermal damage and outward impulse
    -> visible accelerated block burnout
    -> fade and complete cleanup

At detonation:
- perform ONE CBC explosion
- perform ONE additional thermal strike
- perform ONE intended outward impulse

From tick 0 through the active phase:
- show burning blocks, smoke, and particles
- process accelerated burnout and neighboring ignition within the permitted area

At elapsed tick 30:
- stop accelerated burnout and new fire propagation

By elapsed tick 50:
- extinguish all remaining fire CREATED BY THIS HIT EFFECT
- leave no ordinary continuing wildfire caused by HIT

30 ticks = 1.5 seconds; 50 ticks = 2.5 seconds TOTAL from detonation at 20 TPS.
Do not interpret 2.5 seconds as an additional delay after the first 1.5 seconds.

The thermal strike is immediate, not repeated damage every tick.
Entities must not remain burning because of HIT.
Use particles for the short visible entity flash without introducing lingering fire damage.
Do not extinguish unrelated preexisting entity fire as a side effect.

Oxygen exhaustion is only a gameplay explanation.
Do not implement atmospheric oxygen simulation.

==================================================
PHASE 6 — EXACT HIT STARTING PARAMETERS
==================================================

Parameter                              NORMAL       DOUBLE PAYLOAD
CBC block explosion power              2            3
CBC entity explosion power             4            6
Maximum additional thermal damage      16 HP        24 HP
Intensive burnout radius               10 blocks    15 blocks
Outer thermal/fire/impulse radius       25 blocks    30 blocks
Maximum added entity impulse velocity  2 blocks/tick 2.6 blocks/tick
End of accelerated burnout             tick 30      tick 30
Complete flame extinction              tick 50      tick 50

CBC explosion power is NOT a radius in blocks.
Thermal damage is additional to the initial CBC explosion.
Apply protection/resistance through the appropriate damage semantics.
Fire Resistance protects against thermal damage, not the explosion or impulse.

Thermal damage and impulse are strongest near the center and smoothly fall to zero at the outer boundary.
Choose and document a simple monotonic falloff.
Do not apply the existing generic double-payload multiplier AGAIN on top of this table.

These are approved initial tuning values, not claims of experimentally finalized balance.
Centralize them using the project's existing configuration/default conventions.

==================================================
PHASE 7 — VISIBLE ACCELERATED BURNOUT
==================================================

INNER AREA:
- accessible flammable blocks visibly ignite and rapidly burn out
- include logs, planks, and flammable blocks from other mods
- stagger visible burnout rather than deleting the whole volume at once

OUTER AREA:
- ignition can spread from neighboring burning blocks
- reduce spread strength/probability toward the outer boundary
- keep propagation inside the effect's spatial and temporal limits

Use actual Minecraft/NeoForge/mod-provided flammability behavior.
Do not hardcode only vanilla wood or assume a name containing "wood" means flammable.
Burned-out blocks produce NO item drops.

Use controlled effect-owned burning state or equivalent lifecycle-safe logic.
Do not rely on unrestricted vanilla fire ticks and hope they stop after 50 ticks.
Prevent HIT-created fire from escaping ownership through ordinary neighbor spread.
Preserve fire that existed before HIT.
Handle overlapping HIT effects without one effect deleting another's active state incorrectly.

==================================================
PHASE 8 — COVER, WATER, AND DAMAGE RESTRICTIONS
==================================================

Resolve exposure after the initial explosion so destroyed cover no longer protects.
Surviving barriers shield thermal damage and weaken/block impulse as appropriate.
Nonflammable walls stop accelerated fire propagation.
Use bounded exposure checks; partial cover can reduce the effect.
For this version, heat does not navigate around corridor corners.

Water blocks thermal propagation and burnout.
An underwater detonation retains the CBC explosion behavior but has no thermal afterburn.

Respect CBC block-damage restrictions for BOTH explosion and burnout.
When block damage is disabled, HIT must not destroy blocks through its custom burning path.
Preserve applicable world protection behavior rather than directly bypassing it.

==================================================
PHASE 9 — ENTITY AND SABLE SHIP IMPULSE
==================================================

Ordinary entities:
- receive a single outward impulse
- strongest near the center, zero at the outer boundary
- account for exposure and applicable knockback resistance
- synchronize motion through the correct server-authoritative path
- handle the exact-center case without NaN or arbitrary excessive vertical launch

Avoid accidentally stacking a full CBC knockback with another full HIT knockback.
Inspect CBC behavior and implement one deliberate total impulse policy.

Sable ships:
- receive a REAL physics impulse, not a visual substitute
- account for ship mass
- lighter ships move more than heavier ships for the same impulse
- off-center application can produce angular motion
- use the verified Sable coordinate system, units, thread, and physics lifecycle

Determine ship impulse tuning after inspecting the real API.
Do not use entity velocity units as ship-force units.
Do not apply the full ship impulse once per affected block.
Deduplicate ship application and keep world/local coordinates correct.

==================================================
PHASE 10 — MOVING-SHIP BURNING
==================================================

The thermal region stays at the WORLD detonation position.
Already ignited ship blocks continue their burnout while moving with the ship.

Track the ship identity and local block coordinates required for correct burnout and cleanup.
Do not confuse ship storage coordinates with world coordinates.
Do not ignite newly exposed blocks outside the original world-space region.
Handle ship movement, removal, disassembly, and invalid references safely.

==================================================
PHASE 11 — REMOVE ALL AP ROCKETS
==================================================

Remove AP rocket gameplay content for ALL sizes and variants:
- items and placed rocket blocks
- recipes and creative entries
- projectile spawning and launcher compatibility
- AP-only rocket effects/configuration
- obsolete tooltips/assets/localization and integration registration

Inspect upstream-owned AP registrations separately from project-owned entries.
Do not edit dependency JARs.
Use supported registration/migration hooks or the smallest necessary compatibility layer.

Legacy AP items, placed rockets, launcher ammunition, and flying AP projectiles disappear.
NO replacement item.
NO compensation.
NO conversion into HIT, smoke, cluster, or FLAK.

The disappearance policy is already approved; do not request it again.
Ensure missing registry data does not make old worlds unloadable.
If a hidden compatibility tombstone is technically needed for cleanup, it must not restore usable AP content.
Do not remove unrelated AP cannon or autocannon ammunition.

==================================================
PHASE 12 — SERIALIZATION AND EXISTING ROCKET SYSTEMS
==================================================

Preserve payload type and relevant components through:

crafted item
    -> placed rocket
    -> launcher storage
    -> actual firing slot
    -> flying projectile
    -> detonation

Do not lose the selected cluster ammunition identity during reload, crafting, or launch.
Reject mixed cluster types for double payload.

Preserve current fuze, seeker, guidance, EW, clearance, inherited carrier velocity,
fuel, lightweight, and launcher behavior except where payload replacement requires a direct adjustment.
Do not redesign adaptive flight physics in this task.
Keep new payloads compatible with the existing flight model and leave clean extension points.
Keep optional dependency classloading safe.

==================================================
PHASE 13 — PERFORMANCE AND LIFECYCLE
==================================================

The outer radius reaches 30 blocks.
Do not perform unrestricted volume scans and large numbers of raycasts every tick.
Use bounded candidate discovery, deduplication, and explicit per-tick work budgets.
Bound aggregate work when several HIT effects overlap.
Do not force-load chunks.

Ensure delayed work never causes burnout after the approved active phase.
Ensure cleanup completes without leaving orphaned HIT fire.
Handle save/reload during the effect using persistence or a verified cleanup strategy.
Handle dimension unload, destroyed sources, unloaded chunks, and server stop.
Effect execution must not depend on the projectile remaining alive after detonation.
Keep client visuals separate from authoritative damage and block changes.

==================================================
PHASE 14 — DESCRIPTIONS AND PONDER
==================================================

Update Ukrainian and English names/descriptions for changed content.
Use HIT consistently.
Reuse authoritative parameter calculations in numerical tooltips.
Distinguish explosion power, effect radius, motor duration, and total flight time.

Update affected recipe displays, creative entries, documentation, and existing Ponder references.
Provide appropriate Ponder guidance for the new payloads and HIT behavior within the project's existing scene system.
Do not claim unrelated future guidance/physics features are implemented.

==================================================
IMPLEMENTATION ORDER
==================================================

1. inspect working tree, content lifecycle, and exact APIs
2. map source payload effects and supported cluster ammunition
3. implement payload identity preservation and shared effect reuse
4. add HIT warhead item, recipe, and rocket content
5. add smoke, cluster, and FLAK rocket replacements
6. implement HIT explosion, thermal strike, and entity impulse
7. implement verified Sable ship impulse
8. implement bounded visible burnout, spread, and cleanup
9. integrate moving-ship burning and persistence
10. remove AP gameplay content and implement legacy disappearance
11. update descriptions, recipes, and affected Ponder content
12. build and run focused meaningful checks
13. validate startup, gameplay, old saves, and performance where available
14. report completed work and any verified limitations

Do not automatically upgrade Radars or rewrite Traverse as part of this payload task.
The separate technical-baseline stage remains separate unless explicitly included by the user.

==================================================
MANDATORY VALIDATION
==================================================

Verify:

RECIPES:
- exact HIT pattern, ingredients, and one-warhead output
- correct single/double warhead consumption
- new rocket variants follow existing variant rules
- valid cluster inputs preserve their type
- mixed double-cluster inputs are rejected

PAYLOADS:
- smoke and FLAK match their source ammunition
- every supported cluster type works
- cluster counts are exactly 8 and 16
- fuzes trigger each payload through the existing lifecycle

HIT:
- one explosion, one thermal strike, one intended impulse
- correct normal/double values without duplicate scaling
- cover and water behavior
- fire resistance affects only thermal damage as intended
- entities do not acquire lingering HIT fire
- visible burnout and no block drops
- new spread stops at tick 30
- own fire is gone by tick 50
- preexisting fire is preserved
- overlapping effects remain bounded and clean up
- no block damage when forbidden by CBC settings

SABLE:
- mass-dependent translation and off-center rotation
- correct world/local coordinates
- burning blocks move with the ship
- moving/removing/disassembling a ship leaves no stale effect state

LEGACY AP:
- inventory, placed, loaded, and flying AP disappear
- no compensation or conversion
- old world still loads
- unrelated AP cannon ammunition remains intact

ROBUSTNESS:
- save/reload during HIT
- unloaded chunks and dimension lifecycle
- multiple simultaneous detonations
- multiplayer damage/motion/visual synchronization
- dedicated-server and relevant optional-dependency startup

Use focused automated checks for serialization, recipes, counts, timing, and duplicate application.
Use actual runtime validation for physics and visuals when possible.
Do not label compilation, static inspection, or upstream self-tests as gameplay validation.
Use disposable copies for old-save validation; do not destructively test the user's original world.
Do not create a special gameplay test world without user authorization.

==================================================
FINAL REPORT
==================================================

Provide a concise Ukrainian report with:

A. IMPLEMENTED CONTENT
B. SOURCE PAYLOAD REUSE
C. HIT PARAMETERS AND LIFECYCLE
D. ENTITY AND SHIP IMPULSES
E. BURNOUT / WATER / COVER / CLEANUP
F. AP REMOVAL AND OLD-SAVE RESULTS
G. SERIALIZATION AND VARIANTS
H. DESCRIPTIONS AND PONDER
I. VALIDATION ACTUALLY PERFORMED
J. LIMITATIONS OR DECISIONS REQUIRED

List the actual changed files and meaningful validation results.
Separate implemented behavior, verified behavior, and untested behavior.
Do not claim completion while required functionality is stubbed or omitted.

==================================================
CORE RULES
==================================================

- IMPLEMENT THE APPROVED DESIGN; DO NOT INVENT A DIFFERENT PAYLOAD SYSTEM.
- REUSE EXISTING SMOKE / CLUSTER / FLAK EFFECTS.
- HIT IS A WARHEAD ITEM, NOT A NEW AUTOCANNON SHELL.
- ALL AP ROCKETS DISAPPEAR WITHOUT CONVERSION.
- UNRELATED AP AMMUNITION REMAINS.
- CLUSTER COUNTS ARE 8 / 16.
- HIT INNER RADII ARE 10 / 15; OUTER RADII ARE 25 / 30.
- ACTIVE BURNOUT ENDS AT TICK 30; OWN FIRE IS GONE BY TICK 50.
- NO LINGERING HIT FIRE ON ENTITIES OR UNCONTROLLED WILDFIRE.
- SHIPS RECEIVE REAL PHYSICAL IMPULSES.
- RESPECT COVER, WATER, CBC DAMAGE RESTRICTIONS, AND OPTIONAL DEPENDENCIES.
- DO NOT DOUBLE-APPLY PAYLOAD SCALING, DAMAGE, OR IMPULSE.
- KEEP EXISTING GUIDANCE AND FLIGHT BEHAVIOR.
- PRESERVE USER CHANGES AND DO NOT MODIFY DEPENDENCY JARS.
- REPORT VERIFIED LIMITATIONS INSTEAD OF SILENTLY DROPPING REQUIREMENTS.
