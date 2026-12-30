#!/usr/bin/env python3
"""Validate Godcraft Isles' worldgen JSON and mod resource IDs."""
from __future__ import annotations

import json
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RESOURCE_DIR = ROOT / "src" / "main" / "resources"
BUNDLE = ROOT / "worldgen-resources.zip"
errors: list[str] = []


def read_resource_snapshot() -> dict[str, bytes]:
    if (RESOURCE_DIR / "fabric.mod.json").is_file():
        return {
            path.relative_to(RESOURCE_DIR).as_posix(): path.read_bytes()
            for path in RESOURCE_DIR.rglob("*")
            if path.is_file()
        }
    if not BUNDLE.is_file():
        errors.append("Missing both src/main/resources/fabric.mod.json and worldgen-resources.zip")
        return {}
    with zipfile.ZipFile(BUNDLE) as archive:
        return {
            name: archive.read(name)
            for name in archive.namelist()
            if not name.endswith("/")
        }


files = read_resource_snapshot()
json_data: dict[str, object] = {}
for name, content in files.items():
    if name.lower().endswith(".json"):
        try:
            json_data[name] = json.loads(content.decode("utf-8"))
        except Exception as exc:
            errors.append(f"Invalid JSON {name}: {exc}")
    try:
        text = content.decode("utf-8")
    except UnicodeDecodeError:
        continue
    if "bigislands" in text.lower():
        errors.append(f"Old namespace remains in {name}")


def walk(value):
    if isinstance(value, dict):
        for v in value.values():
            yield from walk(v)
    elif isinstance(value, list):
        for v in value:
            yield from walk(v)
    elif isinstance(value, str):
        yield value


# Resource IDs omit registry directory names. Example:
# data/godcraftisles/worldgen/density_function/overworld/depth.json
# is referenced as godcraftisles:overworld/depth.
resource_ids: set[str] = set()
for name in json_data:
    prefix = "data/godcraftisles/worldgen/"
    if name.startswith(prefix):
        parts = name[len(prefix):].removesuffix(".json").split("/")
        if len(parts) >= 2:
            resource_ids.add("/".join(parts[1:]))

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

tag_name = "data/minecraft/tags/worldgen/world_preset/normal.json"
tag = json_data.get(tag_name)
if not isinstance(tag, dict) or "godcraftisles:big_islands" not in tag.get("values", []):
    errors.append("Big Islands preset is not registered in minecraft:normal")

if errors:
    print("Resource validation FAILED:")
    for error in errors:
        print(f" - {error}")
    raise SystemExit(1)

print(f"Resource validation passed: {len(json_data)} JSON files; namespace migration and IDs verified.")
