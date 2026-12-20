# Create Big Cannons: Advanced Rocket Technologies

<img align="right" src="src/main/resources/art-logo.png" alt="ART" width="88" height="88">

Build a rocket workshop with Create. Assemble rockets in Mechanical Crafters, stack them beside the line, and let a Mechanical Arm load individual tubes in a rocket pod. Advanced Rocket Technologies is an add-on for **Create Big Cannons: Advanced Technologies (CBCAT)** on **Minecraft 1.21.1 / NeoForge**.

![Small, medium and large rocket pods on the workshop floor](docs/gallery/rocket-pods.png)

## From the workshop to the launcher

Start with a small steel pod and a matching rocket. The placement preview shows which tube will receive the rocket. Select a rocket pile as the Mechanical Arm’s pickup point and the breech as its deposit point. The arm takes the last rocket placed on the pile and can load the pod while it is assembled. Each tube keeps the rocket you put into it, including its fuze and installed control module.

| Rocket size | Rockets in a ground stack | Available payloads |
| --- | ---: | --- |
| Small | 16 | HE, HEI, Flak, Smoke |
| Medium | 9 | HE, HEF, HEAT, Flak |
| Large | 4 | HE, HEAT, Flak, Cluster |

![Full small, medium and large rocket stacks arranged side by side](docs/gallery/rocket-stacks.png)

The three sizes share a solid propellant. Use a Mechanical Mixer and a Mechanical Press to make it, then choose how much fuel and payload to put in each rocket. The small, medium and large recipes have room for **4, 6 and 8 units** respectively. JEI shows working examples, and the in-game Ponder scenes demonstrate loading and ammunition.

After burnout, heavier rockets lose less speed to air resistance. At the same launch mass, a larger body adds a small drag penalty. All three sizes use the same gravity.

### Redstone rocket racks

Place a **Rocket Rack End** or **Rocket Rack Extension** on a floor, wall or ceiling in either order. Look along the surface to choose the direction, or sneak to reverse it. The brass marks point forward. Pieces connect when their size, direction and mounting side match. No Cannon Mount is required.

Hold a matching extension and aim at the end or any connected section to preview the next piece at the tip. Right-click to add it. Move closer if the tip is out of reach. Sneak to bypass the preview and place manually.

| Rack | Capacity | Minimum extensions | Minimum total length | Clear blocks beyond the last section |
| --- | ---: | ---: | ---: | ---: |
| Small | 5 | 0 | 1 | 1 |
| Medium | 3 | 1 | 2 | 2 |
| Large | 2 | 2 | 3 | 3 |

You can add more extensions without increasing capacity. Right-click any connected section with a rocket to fill the free slot nearest your cursor. Right-click the body with an empty hand to retrieve the nearest loaded rocket. A Mechanical Arm can load any section of a complete rack. After a cut, sections with their own support stay in place. A rack shortened below its minimum drops its contents.

On a rack, in a pod or in a ground stack, hold a CBC fuze and right-click inside the **yellow zone at the nose**. To fit a Rocket Control Module, right-click inside the **green zone immediately behind it** with the module in hand. The green zone extends from 3 to 9 model pixels behind the tip on all three rocket sizes. The two zones share a boundary. Turn on CBC’s fuze placement hints to see the outlines.

Right-click either zone with an empty hand to remove its component. A Create wrench also removes the module in the green zone. To retrieve the whole rocket with both components and their settings intact, right-click the rear of the body with an empty hand.

The rocket accelerates from its loaded position along the entire rack, including extra sections. The fin facing the rail stays folded until the tail clears the last section. Each side fin folds only toward an occupied neighboring slot. Removing or launching a rocket opens the fins facing its vacated slot. The placement preview uses the same rules. The rocket keeps its speed when it leaves the rack. A control module can steer it from that point on.

Touching parallel racks of the same size facing the same direction share one redstone input. Side contact through extensions counts, even if the ends are offset. Each rising edge launches **one rocket across the group**. The racks take turns in a stable order, skipping empty, incomplete and obstructed racks. Turn off every input before the next pulse. Each rack keeps its own inventory and slot order.

## Ammunition

Smoke rockets lay down cover. Flak is available for all three rocket sizes and for the heavy autocannon. Large cluster rockets accept one to three matching HE, HEF, FLAK or Smoke cluster shells. Each adds eight submunitions, for a total of **8, 16 or 24**. Each submunition keeps its own fuze settings. The rocket's inventory name shows the payload type.

![Four cluster shell variants displayed on copper plinths](docs/gallery/cluster-shells.png)

## Optional controls

### Create: Radars

With automatic aiming enabled, a Cannon Mount leads moving contacts using the next rocket’s acceleration, fuel and payload. Launcher spread still applies. This works with or without a Rocket Control Module.

In **Artillery Mode** on Radars 5.1.3, automatic rocket fire waits for the launcher to reach the elevation selected by Radars within 0.15°. If Radars cannot find a suitable high arc, it may still select a low trajectory.

For independent in-flight guidance, bind the module to a Network Controller. Once the rocket clears the launcher, it follows that controller’s selected contact while the motor runs. Fixed redstone racks keep their placed direction and can also launch module-equipped rockets.

### Create: Radiologistics 1.1.4

Right-click a **Rocket Control Module** in the air and choose **Edit node graph**, **Up then down**, **Radio commands** or **Hybrid**. Save in the Radiologistics editor to return to the draft. Save again in the module menu to configure one item. Cancelling the menu leaves the held stack unchanged. Use the editor’s Export and Import buttons to reuse a complete graph. Import replaces the module draft and supports Undo.

Each rocket evaluates its own graph during powered flight after clearing the launcher. The **Up then down** example selects up while `age < 20` and down afterwards. These are turns relative to the rocket. Two launches ten ticks apart change direction ten ticks apart. The **Radio commands** example follows the last direction from the paired computer on the selected channel. **Hybrid** gives a direction button priority while held and resumes the age-based program when released.

| Onboard node | Ports |
| --- | --- |
| Rocket ART | `id`, `age` starting at zero, world `x`, `y`, `z`, rotation `pitch`, `yaw` in degrees, `speed` in blocks per tick, previous `memory` |
| Radio ART | `connected` for a reachable computer, `channel`, received `command` and numeric `value` |
| Directions ART | `none`, `up`, `down`, `right`, `left` correspond to 0–4 |
| ART Output | `command` for this tick, optional `memory` for next tick, optional numeric `out` for the computer |

Combine these ports with the editor’s constants, math, comparisons and If nodes. Use exactly one ART Output, up to 64 nodes and 128 connections. For a counter, connect Rocket ART → memory to Add, supply 1 on the other input and connect the result to ART Output → memory. Memory and age survive world saves.

#### Pairing and telemetry

1. Attach an antenna to a **Main Computer**. Right-click the computer with the module or a rocket containing it, choose a channel from 0 to 255 and save. This replaces any radar binding.
2. In the computer’s Signals section, add **ART Commands** and **Send Signal**. Connect the three matching ports `channel`, `message` and `event`. Use a separate condition on `event` for pulses. Supply the same channel and connect controller buttons to the direction inputs. Simultaneous directions take priority in the order up, down, right, left. When idle the node sends `value` or `none`.
3. Add **ART Telemetry** to read `count`, `valid`, `id`, `channel`, `age`, `x`, `y`, `z`, `pitch`, `yaw`, `speed` and `out`. Index starts at zero. Leave channel blank for all channels. Each computer receives up to 32 rows sorted by entity ID. Check `valid` and `id` because the row index can change. The server publishes after each tick. Nearby editors refresh previews every five ticks.

A paired module exchanges data in the same dimension within antenna range. Jamming or losing the link clears live input and telemetry. The onboard graph continues. A channel carries one current value, so use distinct channels for independent senders. **Direct radio** removes the graph on save and allows unpaired reception.

Existing scripts still run until explicitly replaced. Existing **Memory Module** graphs can keep reading the `art_rockets` list using `count` and keys such as `0_id`, `0_age` and `0_out`. The new telemetry node works with the antenna alone. Without Radiologistics the editor and radio logic are inactive and saved programs stay on their items.

[Українська інструкція зі схемами](docs/RADIOLOGISTICS_UA.md)

## Installation

Install **Create**, **Create Big Cannons**, **CBC: Advanced Technologies**, their required libraries, and this add-on on both the client and server. Use **Minecraft 1.21.1, NeoForge and Java 21**. The development build uses Create 6.0.10, CBC 5.11.7 and CBCAT 0.1.4c. The radar and computer integrations were developed against Create: Radars 5.1.3-nightly and Create: Radiologistics 1.1.4.

**Upgrading from CBCAT Fix?** Replace the old JAR in your mods folder. Advanced Rocket Technologies keeps the same mod ID, `cbcatfix`.

[Recipe catalogue (Ukrainian)](docs/recipes/ROCKET_RECIPES.md) · [Report an issue](https://github.com/Andrew-ww-lab/CBCAT/issues)

<details>
<summary>Building from source</summary>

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

[Developer architecture](docs/ARCHITECTURE.md) · [Integration report](docs/integration-upgrade-20261018.md)

</details>

## Credits and license

Developed by DrLuckily. The original project code is licensed under MIT. CBCAT projectile textures and the launch recording are used with permission. See the [license](LICENSE), [third-party notices](THIRD_PARTY_NOTICES.md) and [asset provenance](docs/module-marking-provenance.md) for details.
