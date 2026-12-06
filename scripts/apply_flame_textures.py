#!/usr/bin/env python3
"""Apply the MythicPets flame visual palette to every pet evolution model."""
import json
from pathlib import Path

ROOT = Path("resource-pack/assets/mythicpets/models/item")
PALETTES = {
    "basic": ("minecraft:block/fire_0", "minecraft:block/magma"),
    "fire_dragon": ("minecraft:block/fire_0", "minecraft:block/magma"),
    "frost_wolf": ("minecraft:block/soul_fire_0", "minecraft:block/blue_ice"),
    "phoenix": ("minecraft:block/fire_0", "minecraft:block/gold_block"),
    "stone_golem": ("minecraft:block/fire_0", "minecraft:block/magma"),
    "shadow_panther": ("minecraft:block/soul_fire_0", "minecraft:block/crying_obsidian"),
    "thunder_dragon": ("minecraft:block/fire_0", "minecraft:block/amethyst_block"),
    "celestial": ("minecraft:block/soul_fire_0", "minecraft:block/glowstone"),
    "void_beast": ("minecraft:block/soul_fire_0", "minecraft:block/crying_obsidian"),
}

for model_path in ROOT.glob("*.json"):
    pet = model_path.stem.split("_stage_")[0]
    palette = PALETTES.get(pet)
    if palette is None:
        continue
    data = json.loads(model_path.read_text(encoding="utf-8"))
    textures = data.setdefault("textures", {})
    textures["0"], textures["1"] = palette
    textures["particle"] = palette[0]
    model_path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")

print("Applied flame-themed palettes to all Basic and MythicPets evolution models.")
