# Local development dependencies

JARs are intentionally ignored and are not redistributed by this repository.
Obtain the exact versions listed in [dependencies.json](dependencies.json) from
their publishers and place them here. SHA-512 hashes identify the audited inputs.
Early-access Radars/Kaboom artifacts require access through their publisher;
public releases with different version schemes are not drop-in replacements.

Create, CBC, CBCAT and RPL are mandatory local inputs. Sable, Radars and JEI are
also required to compile their optional adapters; this does not make them runtime
requirements for players. Aeronautics 1.3.2 supplies Simulated and Offroad;
Arcon is selected only by the arcon/full profiles. The historical Kaboom entry
is retained for provenance but is not loaded or required by any profile.
Create Radiologistics 1.1.4 is a user-supplied optional test dependency selected
only by the full profile; it is not bundled or required by CBCAT Fix metadata.
Registrate's local JAR supplies the declared coordinate through flatDir.
Other library coordinates are resolved through the repositories in build.gradle.

Compilation and the radars/full development profiles use the same user-supplied
`create_radar-5.1.3-nightly-1.21.1.jar`. Its mod metadata reports 5.1.3-1.21.1.

The old Sable 2.0.5 JAR may remain as a local backup, but the build selects only
2.0.6 via sable_version. No wildcard imports all JARs from this directory.
