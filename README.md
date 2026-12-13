# Create Big Cannons: Advanced Rocket Technologies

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

## Ammunition

Smoke rockets lay down cover. Flak is available for all three rocket sizes and for the heavy autocannon. Large cluster rockets take one of four prepared cluster shells. The rocket's inventory name shows which shell you used, and the individual fuze settings stay with the payload.

![Four cluster shell variants displayed on copper plinths](docs/gallery/cluster-shells.png)

## Optional controls

Fit a removable Rocket Control Module to choose an external controller. With **Create: Radars**, bind it to a Network Controller to use the selected contact. With **Create: Radiologistics**, right-click the module in the air to tune its radio receiver (channels 0–255). You can also use a module or a rocket containing one on the Main Computer to open the receiver. On the computer, trigger an Antenna Output on the same channel with one of four messages: `up`, `down`, `right`, or `left`. Each command turns relative to the rocket as seen from behind it. Reopen the receiver to check reception at your position. Tuning a module replaces its previous controller binding.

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
