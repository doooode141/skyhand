# Godcraft Isles

A Fabric mod for **Minecraft Java 26.3**, developed in small stages.

## Included features

### Stage 1 — Big Islands

The Big Islands preset is registered from the supplied world-generation resources. It uses an ocean-focused Overworld noise setup and retains the vanilla Nether and End. The original 1,000–3,000 block island diameter target and the spawn-on-land goal still require an actual in-game test; they are not claimed as verified.

### Stage 2 — Spawn Wand

Hold a mob spawn egg in your offhand, hold the Spawn Wand in your main hand, then right-click a block. The wand uses the egg to select the mob, performs the spawn on the logical server, and does not consume the egg. Creative mode is required.

### Stage 3 — Ten God Tools

All tools are in the **Godcraft Isles: God Tools** creative tab and require Creative mode.

| Tool | What it does |
| --- | --- |
| Heal Wand | Restores health and clears fire. |
| Nourish Wand | Restores hunger and saturation. |
| Flight Wand | Toggles the ability to fly. |
| Teleport Wand | Teleports you just above the block you click. |
| Clear Skies Wand | Clears rain and thunder. |
| Rain Wand | Starts rain without thunder. |
| Platform Wand | Builds a 5×5 stone-brick platform above the clicked block, filling air only. |
| Light Wand | Places glowstone in an adjacent empty space. |
| Tree Wand | Plants an oak sapling above the clicked block when it can survive there. |
| Water Wand | Places a water source in an adjacent empty space. |

Block placement is performed by the server and checks build interaction permission. Platform placement never overwrites existing blocks. The remaining single-block tools also require an empty target space.

### Stage 4 — Settlement Wand

The Settlement Wand creates up to four small oak huts around the clicked point, leaves existing blocks untouched, places a central bell when its target is free, adds a composter, barrel, lectern, and smithing table as job sites, and attempts to spawn one vanilla villager inside each hut. Villagers use Minecraft's normal AI and can claim these workstations to become farmers, fishers, librarians, and toolsmiths. This is still a starter settlement rather than a custom economy. Use it on reasonably flat land in Creative mode.

### Stage 5 — Persistent Territories

The Territory Wand claims the Overworld chunk containing the clicked block for the current player. Right-clicking the same chunk again releases it. A chunk already held by another player cannot be taken over with this wand. Claims are stored in world SavedData and survive save/reload. Vanilla scoreboard teams act as factions: use Minecraft team commands to create a team and add its members, and all team members share that faction’s territory. Players without a team claim chunks individually. This is the first faction-ownership layer; diplomacy and non-graphic relationships are still on the roadmap.

### Stage 7 — Diplomacy Wand

The Diplomacy Wand works on a chunk claimed by another scoreboard team. A team member can cycle the relationship with that faction through Neutral → Allied → Rival → Neutral. Relationships are shared between the two factions and saved with the world. This is an abstract status system only; it does not trigger combat or damage entities.

## Toolchain pins

| Component | Version |
| --- | --- |
| Minecraft Java | 26.3 |
| Java | 25 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.170.0+26.3 |
| Fabric Loom | 1.20.2 |
| Gradle | 9.9.4 |

## Build

Install JDK 25 and Gradle 9.9.4, then run `gradle build`. The output JAR is written to `build/libs/`. The build task extracts `worldgen-resources.zip` and `godcraftisles-resources.zip`, then copies the tracked `.resource-overlay/` assets into `src/main/resources` before processing resources.

A local resource validator is available:

    python3 scripts/validate_resources.py

## Install and test

1. Install Fabric Loader for Minecraft 26.3.
2. Put `godcraft-isles-0.8.0.jar` and a matching Fabric API JAR in your mods folder.
3. Create a **new** world and select **Big Islands**.
4. Find the **Godcraft Isles: God Tools** creative tab.
5. Test the Spawn Wand with a spawn egg in your offhand. Right-click blocks with the other tools to use them.
6. Try the Settlement Wand on flat land to create huts and spawn villagers.
7. Use the Territory Wand to claim and release Overworld chunks.
8. Create two scoreboard teams with `/team add` and `/team join`, claim chunks for each team, then use the Diplomacy Wand on the other team’s claimed chunk to cycle the relationship.

Existing chunks in existing worlds are not retroactively changed by world-generation settings.

## Roadmap

1. Big Islands world generation.
2. Spawn Wand.
3. Ten god tools.
4. Basic villager settlement (first layer complete; custom population/economy logic remains).
5. Persistent territories with shared scoreboard-team ownership (first layer complete).
6. Faction diplomacy and abstract non-graphic relationships.

## Current limitations

- The resource validator checks JSON syntax, namespaces, world-preset references, item models/textures, item registration names, persistent diplomacy data, and expected source features. It is not a substitute for a successful Gradle build or an in-game test.
- The GitHub Actions build has previously remained queued before starting. No compiled JAR or Minecraft client test is claimed until a build completes and the mod is launched.
- The target island diameter and spawn placement remain unverified in-game.
