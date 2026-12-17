#!/usr/bin/env python3
"""Generate 1.20.1 benchmark mcfunctions or a complete datapack.

Camera: (0, -60, 0), yaw 0 (+Z). Entity wedges place points within
--half-angle of +Z and within --rmax blocks so every entity stays inside a
70-degree FOV and inside client tracking ranges.
"""
import argparse
import json
import math
import os
import sys

PRESETS = {
    "stands": '{NoGravity:1b,Invulnerable:1b,Silent:1b,Tags:["bench"]}',
    "named-stands": (
        '{NoGravity:1b,Invulnerable:1b,Silent:1b,'
        'CustomName:\'{"text":"AS"}\',CustomNameVisible:1b,'
        'Tags:["bench"]}'
    ),
    "cows": '{NoAI:1b,Silent:1b,PersistenceRequired:1b,Tags:["bench"]}',
    "cows-ai": '{Silent:1b,PersistenceRequired:1b,Tags:["bench"]}',
    "items": (
        '{Item:{id:"minecraft:diamond",Count:1b},Age:-32768s,'
        'PickupDelay:32767s,NoGravity:1b,Tags:["bench"]}'
    ),
}
TYPES = ["plains", "desert", "jungle", "savanna", "snow", "swamp", "taiga"]
JOBS = [
    "farmer", "librarian", "cleric", "armorer", "weaponsmith", "toolsmith",
    "butcher", "cartographer", "fisherman", "shepherd", "fletcher",
    "leatherworker", "mason", "nitwit", "unemployed",
]
HOSTILE_MOBS = [
    "minecraft:zombie",
    "minecraft:skeleton",
    "minecraft:creeper",
    "minecraft:spider",
]


def wedge_points(n, rmin, rmax, half_deg):
    half = math.radians(half_deg)
    area = 0.5 * (rmax * rmax - rmin * rmin) * (2 * half)
    spacing = math.sqrt(area / max(n, 1))
    pts, r = [], rmin
    while r <= rmax:
        arc = 2 * half * r
        k = max(1, int(round(arc / spacing)))
        for i in range(k):
            th = -half + (i + 0.5) * (2 * half / k)
            x, z = r * math.sin(th), r * math.cos(th)
            if math.hypot(x, z) <= rmax + 1e-6:
                pts.append((x, z))
        r += spacing
    return pts


def gen_entities(preset, count, rmin, rmax, half_angle, y):
    pts = wedge_points(count, rmin, rmax, half_angle)
    lines = []
    for i, (x, z) in enumerate(pts):
        if preset == "villagers":
            t = TYPES[i % len(TYPES)]
            j = JOBS[i % len(JOBS)]
            nbt = (
                '{NoAI:1b,Silent:1b,PersistenceRequired:1b,'
                'CustomName:\'{"text":"V"}\',CustomNameVisible:1b,'
                f'VillagerData:{{type:"minecraft:{t}",'
                f'profession:"minecraft:{j}",level:3}},Tags:["bench"]}}'
            )
            eid = "minecraft:villager"
        else:
            nbt = PRESETS[preset]
            eid = {
                "stands": "minecraft:armor_stand",
                "named-stands": "minecraft:armor_stand",
                "cows": "minecraft:cow",
                "cows-ai": "minecraft:cow",
                "items": "minecraft:item",
            }[preset]
        lines.append(f"summon {eid} {x:.2f} {y:g} {z:.2f} {nbt}")
    return lines


def gen_chest_sign_wall(z=10, half_width=12, height=20, with_signs=True):
    """Generates a wall of alternating chests and oak wall signs with text."""
    lines = []
    y_start = -60
    for dy in range(height):
        y = y_start + dy
        for x in range(-half_width, half_width + 1):
            lines.append(f"setblock {x} {y} {z} minecraft:chest[facing=north] replace")
            if with_signs and (dy % 2 == 0) and (x % 2 == 0):
                text_nbt = (
                    f'front_text:{{messages:['
                    f'\'{{"text":"Row {dy}"}}\','
                    f'\'{{"text":"Col {x}"}}\','
                    f'\'{{"text":"NULL"}}\','
                    f'\'{{"text":"Bench"}}\''
                    f']}}'
                )
                lines.append(
                    f"setblock {x} {y} {z - 1} minecraft:oak_wall_sign[facing=north]{{{text_nbt}}} replace"
                )
    return lines


def gen_mob_farm(count=500, z_center=14, box_half=5, height=4, ai=False):
    """Generates a dense hostile mob farm inside a stone-framed box (front open)."""
    lines = [
        f"fill {-box_half - 1} -60 {z_center - box_half - 1} {box_half + 1} {-60 + height} {z_center + box_half + 1} minecraft:stone hollow",
        # Open front face facing camera (-Z) so all mobs are visible.
        f"fill {-box_half} -59 {z_center - box_half - 1} {box_half} {-60 + height - 1} {z_center - box_half - 1} minecraft:air",
    ]
    base_nbt = 'Silent:1b,PersistenceRequired:1b,Tags:["bench"]'
    if not ai:
        base_nbt = "NoAI:1b," + base_nbt
    cols = max(1, int(round(math.sqrt(count))))
    span = box_half * 2 - 0.8
    for i in range(count):
        gx = i % cols
        gz = (i // cols) % cols
        gy = i // (cols * cols)
        x = -box_half + 0.4 + (gx + 0.5) * (span / cols)
        z = (z_center - box_half + 0.4) + (gz + 0.5) * (span / cols)
        y = -59.0 + (gy % max(1, height - 1)) * 0.2
        mob = HOSTILE_MOBS[i % len(HOSTILE_MOBS)]
        lines.append(f"summon {mob} {x:.2f} {y:.2f} {z:.2f} {{{base_nbt}}}")
    return lines


def write_fn(fn_dir, name, lines):
    path = os.path.join(fn_dir, f"{name}.mcfunction")
    with open(path, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")
    print(f"  wrote {name}.mcfunction ({len(lines)} lines)", file=sys.stderr)


def build_datapack(out_dir):
    fn_dir = os.path.join(out_dir, "data", "bench", "functions")
    os.makedirs(fn_dir, exist_ok=True)

    pack_meta = {
        "pack": {
            "pack_format": 15,
            "description": "NULL Engine benchmark scenes (1.20.1)",
        }
    }
    with open(os.path.join(out_dir, "pack.mcmeta"), "w", encoding="utf-8") as f:
        json.dump(pack_meta, f, indent=2)
        f.write("\n")

    write_fn(fn_dir, "clear", ["kill @e[tag=bench]"])
    write_fn(fn_dir, "reset_blocks", [
        "fill -30 -60 20 30 -40 21 minecraft:air",
        "fill -12 -60 9 12 -21 10 minecraft:air",
        "fill -12 -60 49 12 -21 50 minecraft:air",
        "fill -6 -60 8 6 -54 20 minecraft:air",
    ])
    write_fn(fn_dir, "wall", ["fill -30 -60 20 30 -40 21 minecraft:stone"])
    write_fn(fn_dir, "chests", ["fill -12 -60 10 12 -21 10 minecraft:chest"])
    write_fn(fn_dir, "chests_far", ["fill -12 -60 50 12 -21 50 minecraft:chest"])
    write_fn(fn_dir, "chests_signs_wall", gen_chest_sign_wall(z=10, half_width=12, height=20, with_signs=True))
    write_fn(fn_dir, "mob_farm", gen_mob_farm(count=500, ai=False))
    write_fn(fn_dir, "mob_farm_ai", gen_mob_farm(count=500, ai=True))

    write_fn(fn_dir, "stands_1k", gen_entities("stands", 1000, 3, 93, 33, -60))
    write_fn(fn_dir, "stands_5k", gen_entities("stands", 5000, 3, 93, 33, -60))
    write_fn(fn_dir, "stands_11k", gen_entities("stands", 11025, 3, 93, 33, -60))
    write_fn(fn_dir, "stands_11k_far", gen_entities("stands", 11025, 100, 145, 33, -60))
    write_fn(fn_dir, "cows_1k", gen_entities("cows", 1000, 5, 65, 33, -60))
    write_fn(fn_dir, "occlusion_2k", gen_entities("stands", 2000, 28, 90, 33, -60))
    write_fn(fn_dir, "shadows_2k", gen_entities("stands", 2000, 40, 90, 33, -60))
    write_fn(fn_dir, "items_5k", gen_entities("items", 5000, 60, 95, 33, -59.5))

    write_fn(fn_dir, "lobby_villagers", gen_entities("villagers", 200, 5, 45, 33, -60))
    write_fn(fn_dir, "lobby_stands", gen_entities("named-stands", 200, 4, 50, 33, -60))
    write_fn(fn_dir, "lobby_items", gen_entities("items", 500, 3, 35, 33, -59.5))

    print(f"Datapack written to {out_dir}", file=sys.stderr)


def main():
    ap = argparse.ArgumentParser(description="Generate 1.20.1 NULL Engine benchmark scenes.")
    ap.add_argument("--build-datapack", metavar="DIR",
                    help="Build the complete 1.20.1 datapack into DIR.")
    ap.add_argument("--preset",
                    choices=sorted(PRESETS) + ["villagers", "chest_sign_wall", "mob_farm"])
    ap.add_argument("--count", type=int, default=1000)
    ap.add_argument("--rmin", type=float, default=3.0)
    ap.add_argument("--rmax", type=float, default=93.0)
    ap.add_argument("--half-angle", type=float, default=33.0)
    ap.add_argument("--y", type=float, default=-60.0)
    a = ap.parse_args()

    if a.build_datapack:
        build_datapack(a.build_datapack)
        return

    if not a.preset:
        ap.error("Specify either --build-datapack DIR or --preset NAME")

    if a.preset == "chest_sign_wall":
        lines = gen_chest_sign_wall()
    elif a.preset == "mob_farm":
        lines = gen_mob_farm(count=a.count)
    else:
        lines = gen_entities(a.preset, a.count, a.rmin, a.rmax, a.half_angle, a.y)

    for line in lines:
        print(line)
    print(f"# generated {len(lines)} lines", file=sys.stderr)


if __name__ == "__main__":
    main()
