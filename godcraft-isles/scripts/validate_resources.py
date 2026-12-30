#!/usr/bin/env python3
"""Validate Godcraft Isles' bundled resources, IDs, and required Stage 2 code."""
from __future__ import annotations

import json
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RESOURCE_DIR = ROOT / "src" / "main" / "resources"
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
                snapshot.update({
                    name: archive.read(name)
                    for name in archive.namelist()
                    if not name.endswith("/")
                })
        except zipfile.BadZipFile as exc:
            errors.append(f"Invalid resource archive {bundle.name}: {exc}")
    if RESOURCE_DIR.is_dir():
        snapshot.update({
            path.relative_to(RESOURCE_DIR).as_posix(): path.read_bytes()
            for path in RESOURCE_DIR.rglob("*")
            if path.is_file()
        })
    if not snapshot:
        errors.append("No Godcraft Isles resource data was found.")
    return snapshot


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


def walk(value):
    if isinstance(value, dict):
        for child in value.values():
            yield from walk(child)
    elif isinstance(value, list):
        for child in value:
            yield from walk(child)
    elif isinstance(value, str):
        yield value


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
    if metadata.get("depends", {}).get("minecraft") != "~26.3":
        errors.append("fabric.mod.json must target Minecraft ~26.3")
    if metadata.get("depends", {}).get("java") != ">=25":
        errors.append("fabric.mod.json must require Java >=25")
    if "dev.godcraftisles.GodcraftIsles" not in metadata.get("entrypoints", {}).get("main", []):
        errors.append("Missing Godcraft Isles main entrypoint")

required_resources = [
    "assets/godcraftisles/items/spawn_wand.json",
    "assets/godcraftisles/models/item/spawn_wand.json",
    "assets/godcraftisles/textures/item/spawn_wand.png",
    "assets/godcraftisles/lang/en_us.json",
]
for required in required_resources:
    if required not in files:
        errors.append(f"Missing required resource: {required}")

required_sources = [
    "src/main/java/dev/godcraftisles/GodcraftIsles.java",
    "src/main/java/dev/godcraftisles/items/GodcraftItems.java",
    "src/main/java/dev/godcraftisles/items/GodcraftTabs.java",
    "src/main/java/dev/godcraftisles/items/SpawnWandItem.java",
]
for relative in required_sources:
    if not (ROOT / relative).is_file():
        errors.append(f"Missing required Java source: {relative}")

spawn_wand_source = ROOT / "src/main/java/dev/godcraftisles/items/SpawnWandItem.java"
if spawn_wand_source.is_file():
    wand_code = spawn_wand_source.read_text(encoding="utf-8")
    for required_token in (
        "SpawnEggItem.getType",
        "EntitySpawnReason.SPAWN_ITEM_USE",
        "instanceof ServerLevel",
        "selectedType.spawn(",
    ):
        if required_token not in wand_code:
            errors.append(f"Spawn Wand source is missing required behavior: {required_token}")

tag_name = "data/minecraft/tags/worldgen/world_preset/normal.json"
tag = json_data.get(tag_name)
if not isinstance(tag, dict) or "godcraftisles:big_islands" not in tag.get("values", []):
    errors.append("Big Islands preset is not registered in minecraft:normal")

if errors:
    print("Resource validation FAILED:")
    for error in errors:
        print(f" - {error}")
    raise SystemExit(1)

print(f"Resource validation passed: {len(json_data)} JSON files; namespace migration, item assets, and IDs verified.")
