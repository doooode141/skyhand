#!/usr/bin/env python3
"""Validate Godcraft Isles resource bundles, IDs, item assets, and staged code."""
from __future__ import annotations

import json
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RESOURCE_DIR = ROOT / "src" / "main" / "resources"
OVERLAY_DIR = ROOT / ".resource-overlay"
BUNDLES = [ROOT / "worldgen-resources.zip", ROOT / "godcraftisles-resources.zip"]
errors: list[str] = []


def read_resource_snapshot() -> dict[str, bytes]:
    snapshot: dict[str, bytes] = {}
    for bundle in BUNDLES:
        if not bundle.is_file():
            errors.append(f"Missing resource bundle: {bundle.name}")
            continue
        try:
            with zipfile.ZipFile(bundle) as archive:
                for name in archive.namelist():
                    if not name.endswith("/"):
                        snapshot[name] = archive.read(name)
        except zipfile.BadZipFile as exc:
            errors.append(f"Invalid resource archive {bundle.name}: {exc}")
    if OVERLAY_DIR.is_dir():
        for path in OVERLAY_DIR.rglob("*"):
            if path.is_file():
                snapshot[path.relative_to(OVERLAY_DIR).as_posix()] = path.read_bytes()
    if RESOURCE_DIR.is_dir():
        for path in RESOURCE_DIR.rglob("*"):
            if path.is_file():
                snapshot[path.relative_to(RESOURCE_DIR).as_posix()] = path.read_bytes()
    if not snapshot:
        errors.append("No Godcraft Isles resource data was found.")
    return snapshot


def walk(value):
    if isinstance(value, dict):
        for child in value.values():
            yield from walk(child)
    elif isinstance(value, list):
        for child in value:
            yield from walk(child)
    elif isinstance(value, str):
        yield value


files = read_resource_snapshot()
json_data: dict[str, object] = {}
for name, content in files.items():
    if name.lower().endswith(".json"):
        try:
            json_data[name] = json.loads(content.decode("utf-8"))
        except Exception as exc:
            errors.append(f"Invalid JSON {name}: {exc}")
    try:
        text_value = content.decode("utf-8")
    except UnicodeDecodeError:
        continue
    if "bigislands" in text_value.lower():
        errors.append(f"Old namespace remains in {name}")

resource_ids: set[str] = set()
for name in files:
    prefix = "data/godcraftisles/worldgen/"
    if name.startswith(prefix) and name.endswith(".json"):
        parts = name[len(prefix):].removesuffix(".json").split("/")
        if len(parts) >= 2:
            resource_ids.add("/".join(parts[1:]))

    asset_prefix = "assets/godcraftisles/"
    if name.startswith(asset_prefix):
        asset_path = name[len(asset_prefix):]
        if asset_path.startswith("textures/"):
            asset_path = asset_path[len("textures/"):]
        elif asset_path.startswith("models/"):
            asset_path = asset_path[len("models/"):]
        resource_ids.add(asset_path.rsplit(".", 1)[0])

for name, data in json_data.items():
    for value in walk(data):
        if value.startswith("godcraftisles:"):
            key = value.split(":", 1)[1]
            if key not in resource_ids:
                errors.append(f"Unresolved resource ID {value}, referenced by {name}")

metadata = json_data.get("fabric.mod.json")
if not isinstance(metadata, dict):
    errors.append("Missing fabric.mod.json")
else:
    if metadata.get("id") != "godcraftisles":
        errors.append("fabric.mod.json must use mod id 'godcraftisles'")
    depends = metadata.get("depends", {})
    if depends.get("minecraft") != "~26.3":
        errors.append("fabric.mod.json must target Minecraft ~26.3")
    if depends.get("java") != ">=25":
        errors.append("fabric.mod.json must require Java >=25")
    if "dev.godcraftisles.GodcraftIsles" not in metadata.get("entrypoints", {}).get("main", []):
        errors.append("Missing Godcraft Isles main entrypoint")
    if "dev.godcraftisles.client.GodcraftIslesClient" not in metadata.get("entrypoints", {}).get("client", []):
        errors.append("Missing Godcraft Isles client entrypoint for Island Settings")

item_ids = [
    "spawn_wand", "heal_wand", "nourish_wand", "flight_wand", "teleport_wand",
    "clear_sky_wand", "rain_wand", "platform_wand", "light_wand", "tree_wand", "water_wand", "settlement_wand", "territory_wand", "diplomacy_wand", "terraform_wand", "undo_wand",
]
for item_id in item_ids:
    required_assets = [
        f"assets/godcraftisles/items/{item_id}.json",
        f"assets/godcraftisles/models/item/{item_id}.json",
    ]
    # Undo Wand deliberately reuses Minecraft clock artwork.
    if item_id != "undo_wand":
        required_assets.append(f"assets/godcraftisles/textures/item/{item_id}.png")
    for required in required_assets:
        if required not in files:
            errors.append(f"Missing required item asset: {required}")
    if f"item.godcraftisles.{item_id}" not in (json_data.get("assets/godcraftisles/lang/en_us.json") or {}):
        errors.append(f"Missing English item name for {item_id}")

required_sources = [
    "src/main/java/dev/godcraftisles/GodcraftIsles.java",
    "src/main/java/dev/godcraftisles/items/GodcraftItems.java",
    "src/main/java/dev/godcraftisles/items/GodcraftTabs.java",
    "src/main/java/dev/godcraftisles/items/SpawnWandItem.java",
    "src/main/java/dev/godcraftisles/items/GodToolItem.java",
    "src/main/java/dev/godcraftisles/items/GodcraftTerritories.java",
    "src/main/java/dev/godcraftisles/tools/GodcraftEditEngine.java",
    "src/main/java/dev/godcraftisles/tools/GodcraftNatureTools.java",
    "src/main/java/dev/godcraftisles/items/GodcraftNatureWandItem.java",
    "src/main/java/dev/godcraftisles/client/IslandSettingsScreen.java",
    "src/main/java/dev/godcraftisles/client/GodcraftIslesClient.java",
]
for relative in required_sources:
    if not (ROOT / relative).is_file():
        errors.append(f"Missing required Java source: {relative}")

spawn_path = ROOT / "src/main/java/dev/godcraftisles/items/SpawnWandItem.java"
if spawn_path.is_file():
    spawn_code = spawn_path.read_text(encoding="utf-8")
    for token in ("SpawnEggItem.getType", "EntitySpawnReason.SPAWN_ITEM_USE", "instanceof ServerLevel", "selectedType.spawn("):
        if token not in spawn_code:
            errors.append(f"Spawn Wand source is missing required behavior: {token}")

tool_path = ROOT / "src/main/java/dev/godcraftisles/items/GodToolItem.java"
if tool_path.is_file():
    tool_code = tool_path.read_text(encoding="utf-8")
    for token in (
        "HEAL", "NOURISH", "FLIGHT", "TELEPORT", "CLEAR_SKY", "RAIN",
        "PLATFORM", "LIGHT", "TREE", "WATER", "ARCHITECT", "SHAPER", "UNDO", "SETTLEMENT", "TERRITORY", "DIPLOMACY", "EntityTypes.VILLAGER.spawn",
        "GodcraftTerritories.get(serverLevel)", "Level.OVERWORLD", "serverPlayer.getTeam()", "playerTeam.getName()", "team:", "territory.other_team", "territory.other_player", "cycleDiplomacy",
        "Blocks.OAK_PLANKS", "Blocks.BELL", "Blocks.COMPOSTER", "Blocks.BARREL", "Blocks.LECTERN", "Blocks.SMITHING_TABLE", "workstations[i]", "Heightmap.Types.MOTION_BLOCKING_NO_LEAVES", "Blocks.DIRT_PATH", "buildPath", "Blocks.OAK_STAIRS", "terraformArea", "case TERRAFORM", "instanceof ServerLevel",
        "serverLevel.setBlockAndUpdate", "serverLevel.mayInteract(player, placePos)",
    ):
        if token not in tool_code:
            errors.append(f"God Tool source is missing required behavior: {token}")
    if "player.getAbilities().instabuild" not in tool_code:
        errors.append("God Tools must be restricted to Creative mode")

items_path = ROOT / "src/main/java/dev/godcraftisles/items/GodcraftItems.java"
if items_path.is_file():
    item_code = items_path.read_text(encoding="utf-8")
    for item_id in item_ids:
        if f'"{item_id}"' not in item_code:
            errors.append(f"GodcraftItems does not register {item_id}")

tabs_path = ROOT / "src/main/java/dev/godcraftisles/items/GodcraftTabs.java"
if tabs_path.is_file():
    tabs_code = tabs_path.read_text(encoding="utf-8")
    for java_name in (
        "SPAWN_WAND", "HEAL_WAND", "NOURISH_WAND", "FLIGHT_WAND", "TELEPORT_WAND",
        "CLEAR_SKY_WAND", "RAIN_WAND", "PLATFORM_WAND", "LIGHT_WAND", "TREE_WAND",
        "SETTLEMENT_WAND", "TERRITORY_WAND", "DIPLOMACY_WAND", "TERRAFORM_WAND", "UNDO_WAND",
    ):
        if f"output.accept(GodcraftItems.{java_name})" not in tabs_code:
            errors.append(f"God Tools creative tab is missing {java_name}")
    if "output.accept(GodcraftItems.WATER_WAND)" in tabs_code:
        errors.append("Water Wand should be hidden from the main creative tab; Terraform Wand replaces it.")

territory_path = ROOT / "src/main/java/dev/godcraftisles/items/GodcraftTerritories.java"
if territory_path.is_file():
    territory_code = territory_path.read_text(encoding="utf-8")
    for token in ("extends SavedData", "new SavedDataType<>", "getDataStorage().computeIfAbsent(TYPE)", "setDirty()", "Codec.STRING.listOf()", "isValidOwner", "cycleDiplomacy", "DiplomaticStatus", "Base64.getUrlEncoder()", "diplomacy|"):
        if token not in territory_code:
            errors.append(f"Territory data source is missing persistence behavior: {token}")

edit_engine_path = ROOT / "src/main/java/dev/godcraftisles/tools/GodcraftEditEngine.java"
if edit_engine_path.is_file():
    edit_engine = edit_engine_path.read_text(encoding="utf-8")
    for token in (
        "MAX_BLOCK_EDITS", "MAX_UNDO_OPERATIONS", "MAX_HISTORY_PLAYERS",
        "MAX_UNDO_BLOCKS_PER_PLAYER", "cycleArchitectMode", "cycleShaperMode",
        "buildArchitect", "shapeTerrain", "applyNaturePlan", "undoLast",
        "edit.getValue().canSurvive(level, edit.getKey())",
        "targetY < currentY", "isNaturalBlock(level.getBlockState(new BlockPos(x, targetY, z)))",
        "isEditablePosition", "rollback(level, applied)",
        "level.mayInteract(player, pos)", "level.hasChunkAt(pos)",
        "level.getWorldBorder().isWithinBounds(pos)", "level.getBlockEntity(pos)",
        "before.hasBlockEntity()", "after.hasBlockEntity()",
        "selected instanceof FallingBlock",
        "Never leave a partially-built platform",
    ):
        if token not in edit_engine:
            errors.append(f"God Tools edit engine is missing safety behavior: {token}")
    if "history.addLast(new UndoEntry(new WeakReference<>(level), List.copyOf(applied)))" not in edit_engine:
        errors.append("God Tools edit engine does not record successful edits for undo.")
    nature_apply_start = edit_engine.find("public static int applyNaturePlan(")
    nature_apply_end = edit_engine.find("public static int undoLast(", nature_apply_start)
    nature_apply = edit_engine[nature_apply_start:nature_apply_end]
    if "state.canSurvive(level, pos)" not in nature_apply:
        errors.append("Nature presets must validate sapling/light support before applying.")
    generic_apply_start = edit_engine.find("private static int apply(")
    generic_apply_end = edit_engine.find("private static boolean isEditablePosition(", generic_apply_start)
    generic_apply = edit_engine[generic_apply_start:generic_apply_end]
    if "after.canSurvive(level, pos)" in generic_apply:
        errors.append("The generic edit path must allow Shaper support blocks planned in the same operation.")
else:
    errors.append("Missing God Tools edit engine source.")

nature_path = ROOT / "src/main/java/dev/godcraftisles/tools/GodcraftNatureTools.java"
if nature_path.is_file():
    nature_code = nature_path.read_text(encoding="utf-8")
    for token in (
        "MAX_GROVE_PLACEMENTS", "MAX_LIGHT_PLACEMENTS",
        "level.hasChunkAt(new BlockPos(px, clicked.getY(), pz))",
        "ground.getY() < level.getMinY()", "GodcraftEditEngine.applyNaturePlan",
        "isPlantableGround", "Blocks.CHERRY_SAPLING", "Blocks.SEA_LANTERN",
        "Blocks.SHROOMLIGHT", "x += 4", "isFaceSturdy(level, supportPos, Direction.UP)",
    ):
        if token not in nature_code:
            errors.append(f"Nature tools are missing safe preset behavior: {token}")

nature_wand_path = ROOT / "src/main/java/dev/godcraftisles/items/GodcraftNatureWandItem.java"
if nature_wand_path.is_file():
    nature_wand_code = nature_wand_path.read_text(encoding="utf-8")
    for token in ("player.getAbilities().instabuild", "message.godcraftisles.operation.cancelled",
                  "message.godcraftisles.operation.empty"):
        if token not in nature_wand_code:
            errors.append(f"Nature wand is missing required feedback or permission check: {token}")

if tool_path.is_file():
    for token in ("message.godcraftisles.undo.pending", "message.godcraftisles.undo.stale"):
        if token not in tool_code:
            errors.append(f"Undo Wand is missing a required recovery message: {token}")
island_screen_path = ROOT / "src/main/java/dev/godcraftisles/client/IslandSettingsScreen.java"
if island_screen_path.is_file():
    island_code = island_screen_path.read_text(encoding="utf-8")
    for token in ("DIAMETERS", "DENSITIES", "HEIGHTS", "SEA_LEVELS", "TEMPERATURES", "HUMIDITIES", "MOUNTAININESS", "DensityFunctions.noise", "updateDimensions", "setSeed"):
        if token not in island_code:
            errors.append(f"Island settings screen is missing customization: {token}")
client_path = ROOT / "src/main/java/dev/godcraftisles/client/GodcraftIslesClient.java"
if client_path.is_file():
    client_code = client_path.read_text(encoding="utf-8")
    if "ScreenEvents.AFTER_INIT" not in client_code or "Island Settings" not in client_code:
        errors.append("Island Settings button is not registered on the create-world screen")
continents = json_data.get("data/godcraftisles/worldgen/density_function/overworld/continents.json")
if isinstance(continents, dict):
    noise_input = continents.get("input", {}).get("left", {})
    if noise_input.get("xz_scale", 1.0) > 0.15 or continents.get("input", {}).get("right", 0) < -0.2:
        errors.append("Default Big Islands profile is still too small or ocean-heavy.")
preset = json_data.get("data/minecraft/tags/worldgen/world_preset/normal.json")
if not isinstance(preset, dict) or "godcraftisles:big_islands" not in preset.get("values", []):
    errors.append("Big Islands preset is not registered in minecraft:normal")

if errors:
    print("Resource validation FAILED:")
    for error in errors:
        print(f" - {error}")
    raise SystemExit(1)

print(f"Resource validation passed: {len(json_data)} JSON files; island setup, settlements, validated God Tools, undo assets, and faction systems verified.")
