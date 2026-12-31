# Godcraft Isles

A Fabric mod for **Minecraft Java 26.3**. Godcraft Isles combines large island worlds, server-safe creative tools, settlements, and player-created factions.

## Big Islands world setup

Create a **new** world, choose **Big Islands**, then open the **Island Settings** button on the Create World screen before starting the world.

The settings panel lets you customize:

| Setting | Options |
| --- | --- |
| Island diameter target | 1,000 to 7,000 blocks |
| Island density | Very sparse, sparse, balanced, many islands, island chains |
| Terrain height | Low, rolling, high, mountainous, extreme |
| Sea level | 44, 52, 60, 63, 68, 74, 82 |
| Temperature | Very cold, cool, temperate, warm, hot |
| Humidity | Very dry, dry, normal, humid, tropical |
| Mountain relief | Soft hills, rolling peaks, rugged, high mountains, alpine |
| World seed | Uses Minecraft's actual world seed field |

The island diameter value is a **generator scale target**, not a promise that every island will measure exactly that many blocks from coast to coast. The profile changes continentalness noise to make larger landmasses possible; the chosen seed still affects their exact shape and placement. Nether and End settings remain vanilla.

## World-building tools

All fifteen tools are in the **Godcraft Isles: God Tools** creative tab and require Creative mode.

| Tool | What it does |
| --- | --- |
| Spawn Wand | Put a spawn egg in your offhand, then click a safe location to spawn that mob. |
| Heal Wand | Restores health and clears fire. |
| Nourish Wand | Restores hunger and saturation. |
| Flight Wand | Toggles the ability to fly. |
| Teleport Wand | Teleports you just above the block you click. |
| Clear Skies Wand | Clears rain and thunder. |
| Rain Wand | Starts rain without thunder. |
| Architect Wand | Builds a platform, bridge, or wall. Sneak-right-click cycles shapes. Put a normal building block in your offhand to use it as the main material; edges use polished andesite. Existing blocks are never overwritten. |
| Light Wand | Sneak-right-click cycles Lantern, Sea Lantern, Shroomlight, and Glowstone presets. Right-click places up to nine fixtures in a spaced 3×3 pattern on valid surfaces. |
| Grove Wand | Sneak-right-click cycles Oak, Birch, Spruce, Jungle, and Cherry presets. Right-click plants up to 25 saplings in a five-by-five pattern with four-block spacing on valid natural ground. |
| Shaper Wand | Sneak-right-click cycles Smooth, Flatten, Raise, and Lower. Normal right-click reshapes nearby natural terrain by up to three blocks per use. Player-built blocks and block entities are protected. |
| Undo Wand | Reverses the latest successful Architect, Shaper, Grove, or Light operation when edited blocks have not since been changed. |

The old Water Wand item remains registered for compatibility, but is no longer included in the main creative tab.

## God Tools implementation notes

The old Platform Wand item ID is retained, but its displayed name and behavior are now **Architect Wand**. Its default mode builds a 9×9 platform. Sneak-right-click cycles **Platform → Bridge → Wall**. A regular block in the offhand becomes the main building material; polished andesite is used for borders. If any target position is obstructed or in an unloaded chunk, the entire structure is cancelled before it places blocks.

The old Terraform Wand item ID is retained as **Shaper Wand**. Sneak-right-click cycles **Smooth → Flatten → Raise → Lower**. Each use works on a small radius and limits terrain changes to three blocks vertically. Only recognized natural terrain is modified.

The **Undo Wand** reverses the latest successful Architect, Shaper, Grove, or Light operation. It keeps up to four recent operations, with a 4,096-block history cap per player and a bounded number of tracked players. Changed blocks are never overwritten. Unloaded or temporarily protected positions remain queued so you can retry Undo after returning to the area. History is held in server memory and is cleared when the server or world session ends; it is not a permanent world backup.

### Shared edit safety

Architect, Shaper, Grove, and Light use a shared server-side edit pipeline:

1. Calculate the complete block-change plan before modifying the world.
2. Enforce a maximum of 4,096 block edits per operation.
3. Check Creative mode at the tool entry point, and check interaction permission at every affected position.
4. Refuse unloaded chunks, positions outside the world border or build height, block entities, and non-natural/player-built blocks.
5. Validate the complete plan before applying the first edit.
6. Record original block states for Undo. Re-check each target immediately before writing, and roll back successfully applied targets if a later write fails. Rollback never overwrites a position that has since changed to an unexpected state.

These tools run on the logical server. Sneak-use mode selections and undo history are held in server memory and reset when the server or game process shuts down. The first version has no visual preview screen yet; action-bar messages report the active mode and result.

## Settlement Wand

The Settlement Wand reads the actual terrain surface before building. It creates up to four timber-and-stone houses with shallow foundations, corner logs, windows, stepped roofs, porches, job-site workstations, and villagers. Three-block-wide paths connect the homes to a central paved square and bell, with a small farm beside the village.

Houses on steep, obstructed, or protected plots are skipped rather than floated above the terrain. Villagers use vanilla Minecraft AI and can claim workstations to take professions. This is a starter settlement system, not yet a custom economy or detailed town simulation. Use it on reasonably open land in Creative mode.

## Territories and diplomacy

The Territory Wand claims the Overworld chunk containing the clicked block. Right-clicking the same chunk again releases it. Claims are stored in world SavedData and survive save/reload.

Vanilla scoreboard teams act as factions: create teams and add players with Minecraft's team commands, and all team members share their faction's territory. Players without a team claim chunks individually. A claim owned by another player or team cannot be taken over with the Territory Wand.

The Diplomacy Wand works on a chunk claimed by another scoreboard team. A team member can cycle the relationship with that faction through **Neutral → Allied → Rival → Neutral**. Relationships are shared between factions and saved with the world. This is an abstract status system only; it does not trigger combat or damage entities.

## Toolchain

| Component | Version |
| --- | --- |
| Minecraft Java | 26.3 |
| Java | 25 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.170.0+26.3 |
| Fabric Loom | 1.20.2 |
| Gradle | 9.9.4 |

## Build

Install JDK 25 and Gradle 9.9.4, then run **gradle build** from the project directory. The JAR is written to build/libs. The build extracts the two worldgen resource archives, then copies the tracked resource overlay into src/main/resources before processing resources.

A resource validator is available at scripts/validate_resources.py.

## Install and test

1. Install Fabric Loader for Minecraft 26.3.
2. Put **godcraft-isles-0.12.0.jar** and a matching Fabric API JAR in your mods folder.
3. Create a **new** world and select **Big Islands**.
4. Open **Island Settings**, adjust the island profile and seed, then apply the settings.
5. Find the **Godcraft Isles: God Tools** creative tab.
6. Try Architect, Shaper, Grove, Light, and Undo to build and edit an island.
7. Use the Settlement Wand on reasonably open terrain.
8. Use the Territory Wand and Diplomacy Wand with scoreboard teams to test the faction systems.

World-generation changes do not retroactively change already-generated chunks in existing worlds.

## Current limitations

- The resource validator and GitHub build check source patterns, resources, and Java compilation. They do not replace a Minecraft client play-test.
- Undo history is session-local and resets when the server or world session ends. Unloaded or protected positions may require a second Undo attempt after returning to that area.
- Architect and Shaper have no on-screen preview yet.
- The island scale options are relative generation targets; exact coast-to-coast measurements and spawn-on-land behavior still need in-game verification.
- Villagers use vanilla AI. A custom economy, population growth, and more advanced faction behavior are still future work.
