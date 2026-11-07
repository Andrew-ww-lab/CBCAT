# Payload runtime checks

Run only against a disposable COPY of an existing world. These checks change
blocks, spawn projectiles/entities and, with Sable, assemble a small ship.
They stop the server normally after checking the effect lifetime.

```powershell
$env:JAVA_HOME='C:/Program Files/Java/jdk-22'
./gradlew.bat runServer -I dev/payload-checks/init.gradle -PintegrationProfile=base -PrunDirectory=build/payload-validation-server --offline --no-daemon --console=plain
./gradlew.bat runServer -I dev/payload-checks/init.gradle -PintegrationProfile=radars -PrunDirectory=build/payload-validation-server --offline --no-daemon --console=plain
```

Use an existing copied server directory with its EULA/configuration. The init
script adds diagnostic sources only to this invocation and fails if the log
does not contain a successful result. Do not use it for release packaging.

Checks cover creative tabs, AP cleanup, rocket factories and storage, recipes,
cluster payload/fuze preservation, release speed/cone and projectile lifetime.

The optional client check opens the title screen, renders a model comparison
screen, saves `screenshots/payload-models.png` under the chosen run directory,
then exits automatically. It does not validate Ponder or explosions in gameplay.

```powershell
./gradlew.bat runClient -I dev/payload-checks/init.gradle -PintegrationProfile=radars -PrunDirectory=build/payload-validation-client --offline --no-daemon --console=plain
```
