# Godcraft Isles

A Fabric mod for **Minecraft Java 26.3**, built in small, independently verifiable stages.

## Stage 1 — Big Islands

- Adds a **Big Islands** world preset to the world-creation screen.
- Uses the supplied `bigislands-0.1.0.jar` as the source of the world-generation data.
- Migrates every resource into the `godcraftisles` namespace.
- Includes Overworld density functions and noise settings, plus vanilla Nether and End dimensions.
- Adds a resource-ID/JSON validator and a GitHub Actions build.

The original density functions bias the Overworld toward ocean, and the noise settings include land-biased spawn targets. The exact 1,000–3,000 block island diameter target, spawn point, and terrain appearance still need an in-game test. The Minecraft 26.3 client is not available in this build environment, so I have not claimed that test passed.

The compact GitHub source keeps the baseline worldgen data in `worldgen-resources.zip`; Gradle expands it to `src/main/resources` before processing resources. The full source archive linked with this project includes the expanded `src/main/resources` tree as well.

## Toolchain verified on 2026-12-30

| Component | Version |
| --- | --- |
| Minecraft Java | 26.3 |
| Java | 25 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.170.0+26.3 |
| Fabric Loom | 1.20.2 |
| Gradle | 9.9.4 |

Minecraft 26.1 and later require Java 25 or newer. The version pins follow the current Fabric 26.3 example configuration and the latest stable versions checked for this build.

## Build

Install JDK 25 and Gradle 9.9.4, then run:

```bash
gradle build
```

The output jar is written to `build/libs/`. The first build extracts the baseline data bundle into `src/main/resources`.

## Install and test

1. Install Fabric Loader for Minecraft 26.3.
2. Put `godcraft-isles-0.1.0.jar` and a matching Fabric API jar in your `mods` folder.
3. Create a **new** world and select **Big Islands**.
4. Explore newly generated terrain. Existing chunks in existing worlds are not retroactively changed.

## Roadmap

1. Big Islands world generation.
2. Spawn wand.
3. Other safe god tools, implemented in batches of ten.
4. Basic human settlement simulation.
5. Faction territories.
6. Abstract, non-graphic faction diplomacy and conflict.

Real-world weapon construction or explosive/weapon simulations are outside this project scope. Any future faction conflict will remain fictional and abstract.

## Current limitations

- Stage 1 is data-driven and does not have a Java entrypoint.
- Resource JSON and namespace references are validated; the game itself has not yet been launched with this mod.
- Island dimensions and spawn placement are targets, not confirmed measurements.
