# Godcraft Isles

A Fabric mod for **Minecraft Java 26.3**, built in small, independently verifiable stages.

## Stage 1 — Big Islands

The Big Islands preset is registered using the supplied world-generation resources. It creates an ocean-focused world using custom density functions and retains the vanilla Nether and End.

- Migrates every resource into the godcraftisles namespace.
- Includes Overworld density functions and noise settings, plus vanilla Nether and End dimensions.
- Adds a resource-ID/JSON validator and a GitHub Actions build.

The original density functions bias the Overworld toward ocean, and the noise settings include land-biased spawn targets. The exact 1,000–3,000 block island diameter target, spawn point, and terrain appearance still need an in-game test. The Minecraft 26.3 client is not available in this build environment, so I have not claimed that test passed.

## Stage 2 — Spawn Wand

The Spawn Wand is the first god tool. It is available in its own **Godcraft Isles: Spawn Tools** creative tab. Hold a mob spawn egg in your offhand, hold the wand in your main hand, then right-click a block. The wand uses the offhand egg as the entity selector and performs entity creation on the server. It is restricted to Creative mode and does not consume the selector egg.

It is designed for both singleplayer and dedicated servers because the interaction runs on the logical server. It currently spawns one selected mob at the clicked block; crowd, herd, army, boss and town spawning are separate future tools.

The compact GitHub source stores the original island world-generation payload in worldgen-resources.zip and the current mod metadata, language file, and Spawn Wand assets in godcraftisles-resources.zip. Gradle expands both archives into src/main/resources in that order, so the current metadata overlays the original baseline. The full source archive includes the expanded resources too.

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

    gradle build

The output jar is written to build/libs/. Each build extracts the versioned resource bundles into src/main/resources, replacing stale extracted resources from previous versions.

## Install and test

1. Install Fabric Loader for Minecraft 26.3.
2. Put godcraft-isles-0.2.0.jar and a matching Fabric API jar in your mods folder.
3. Create a **new** world and select **Big Islands**.
4. Explore newly generated terrain. Existing chunks in existing worlds are not retroactively changed.

## Roadmap

1. Big Islands world generation.
2. Spawn wand.
3. Other permitted god tools, implemented in batches of ten.
4. Basic human settlement simulation.
5. Faction territories.
6. Abstract, non-graphic faction diplomacy and conflict.

Real-world weapon construction or explosive/weapon simulations are outside this project scope. Any future faction conflict will remain fictional and abstract.

## Current limitations

- The Spawn Wand has source code and resources, but still needs a successful Gradle build and an in-game test on Minecraft 26.3.
- Resource JSON and namespace references are validated; the game itself has not yet been launched with this mod.
- Island dimensions and spawn placement are targets, not confirmed measurements.
