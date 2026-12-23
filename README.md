# Jetpack

Independent Minecraft Java 1.21.11 / NeoForge 21.11.48 mod project (Java 21).

The repository was bootstrapped from the six user-provided concept sheets and the inventory icon sheet. It registers six tiered jetpacks, shaped recipes, and a per-item Forge Energy capability. A full charge is 6,000 FE; fuel burn time is converted proportionally, with coal's 1,600-tick burn yielding exactly 300 FE (5%).

The equipment slot is drawn beside the chestplate slot in the vanilla inventory. Slot clicks are validated on the server; the jetpack and its FE remain in player persistent data. Right-click a jetpack to open its fueling menu. The fuel stack and burn progress are saved in item data components. The client receives the equipped stack for inventory rendering and the HUD. Double-tap jump toggles survival flight; hold Space to climb and Shift to descend. Flight is capped by tier relative to the last safe ground position.

## Build

Use a Java 21 JDK.

```sh
./gradlew clean build verifyModJarAssets
```

The JAR is generated in `build/libs/`. To launch a development client or dedicated server, run
`./gradlew runClient` or `./gradlew runServer`. For a dedicated server, install NeoForge 21.11.48
and put the JAR in its `mods/` directory and on each connecting client.

The [main branch](https://github.com/PetrickFaria/Jetpack/tree/main) retains the Forge 43.5.0
version for Minecraft 1.19.2. Back up existing worlds before updating Minecraft and the mod loader.
