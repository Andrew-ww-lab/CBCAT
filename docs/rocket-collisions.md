# Rocket collision mechanics

Rocket hull HP defaults to 10, 20 and 40 for small, medium and large rockets.
CBC tracks the projectile mass used in collisions separately from hull HP.

AP rockets have been removed. Their registry IDs remain for old saves. Legacy AP
rocket stacks load as empty and the server discards their projectile entities on
world entry. HEAT rockets and AP autocannon rounds remain available.

## Damage and fuzes

- Incoming damage spends hull HP. At zero HP an explosive rocket detonates once and is
  removed.
- A normal solid-block or entity impact permanently disables the engine and guidance.
  CBC decides penetration, ricochet, shatter and removal. The original impact fuze
  callback still runs on explosive rockets.
- Timed fuzes retain their original detonation logic. Impact fuzes use CBC's
  detonation chance and durability.
- Engine failure is synchronized to clients and saved. Loading durability data from
  before mechanics version 2 preserves the fraction of hull HP remaining.

## Crossable blocks

At a speed of at least 0.25 blocks/tick, the following collision blocks are cleared without
drops (water in waterlogged blocks is retained). Each crossed block applies its own cost.
These crossings do not spend CBC projectile mass, trigger an impact fuze or disable an
otherwise intact engine. If a crossing exhausts hull HP, normal hull-failure rules apply.

| Tag in the cbcatfix namespace | Defaults | Hull HP cost | Speed loss |
| --- | --- | ---: | ---: |
| rocket_permeable_foliage | Minecraft leaves | 0 | 2% |
| rocket_permeable_fragile | Glass blocks and panes, including stained/tinted glass | 1 | 8% |
| rocket_permeable_soft | Wool, wool carpets, hay | 2 | 12% |

The tags can be overridden/extended by a datapack. Block entities and unbreakable blocks
are excluded. Terrain damage restrictions are respected. At lower speed the normal CBC
collision applies. Grass/flowers with no collision shape are already ignored by CBC's
collision ray and carry no additional collision cost.

Speed losses multiply. Two leaf blocks retain 0.98² = 96.04% of speed before subsequent
flight integration. An intact engine can recover speed in flight. CBC uses a fixed sweep
for the current tick. Slowing changes subsequent impact calculations and movement
while the current collision ray keeps its original length.

Wood, logs, stone, metal, armor, ice and all other untagged collision blocks use CBC's
armor properties. CBC calculates the mass cost as follows.

    (max(0, armor hardness - projectile penetration) + 1)
        * armor toughness / normal impact speed

There is no second hardness-based hull-HP deduction for solid armor. CBC's mass loss and
shatter are authoritative, and the carrier engine is disabled on impact.

## Flight after a collision

The game saves flight inertia separately from CBC projectile mass. Penetration
can reduce the remaining CBC mass without changing flight inertia. The engine
cannot restore lost mass. Air resistance after burnout uses the launch mass of
the body, charges and propellant. Fuel use and penetration leave this value
unchanged. Powered rockets retain their orientation during the collision sweep
so steering survives changes in velocity.

## Verification

Run the opt-in integration suite in an isolated world:

    gradlew.bat runRocketTests -ProcketTests --offline --console=plain

Collision tests use HE rockets created from the same items as launcher ammunition.
A separate test checks the removal of legacy AP rockets in all three sizes.
Test classes and the generated empty test structure are excluded from the distributable JAR.
