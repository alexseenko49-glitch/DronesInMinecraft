#!/usr/bin/env python3
"""Radar block + aviation item icons (single entry point).

generate_all(assets_dir) writes, deterministically (art code lives in aviation.py):
  textures/block/radar_{base,dish,mast}.png, models/block/radar.json,
  blockstates/radar.json, items/radar.json,
  textures/item/{autonomous_shahed,linker_tablet,radar_screen,palyanyk_2,palyanyk_bomb,palianytsia}.png
  models/item/<id>.json, items/<id>.json
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import aviation  # noqa: E402

BLOCK_TEX = [t for t in aviation.TEXTURES if t[0].startswith("textures/block/")]
ITEM_TEX = [t for t in aviation.TEXTURES if t[0].startswith("textures/item/")]


def _w(assets, rel, data):
    p = os.path.join(assets, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def generate_all(assets_dir):
    for rel, fn in BLOCK_TEX + ITEM_TEX:
        p = os.path.join(assets_dir, rel)
        os.makedirs(os.path.dirname(p), exist_ok=True)
        fn().save(p)
    for name, parent in aviation.ITEMS:
        _w(assets_dir, "models/item/%s.json" % name,
           {"parent": parent, "textures": {"layer0": "dronesinminecraft:item/%s" % name}})
        _w(assets_dir, "items/%s.json" % name,
           {"model": {"type": "minecraft:model", "model": "dronesinminecraft:item/%s" % name}})
    _w(assets_dir, "models/block/radar.json", aviation.make_radar_model())
    _w(assets_dir, "blockstates/radar.json", aviation.make_radar_blockstate())
    _w(assets_dir, "items/radar.json",
       {"model": {"type": "minecraft:model", "model": "dronesinminecraft:block/radar"}})


def check(assets_dir):
    from PIL import Image
    errs = []

    def ref_ok(ref, kind):
        ns, _, path = ref.partition(":")
        return os.path.exists(os.path.join(assets_dir, kind, path + (".png" if kind == "textures" else ".json")))

    for rel, _ in BLOCK_TEX + ITEM_TEX:
        p = os.path.join(assets_dir, rel)
        if not os.path.exists(p) or Image.open(p).size != (16, 16):
            errs.append("bad png " + rel)
    ids = [n for n, _ in aviation.ITEMS] + ["radar"]
    for i in ids:
        d = json.load(open(os.path.join(assets_dir, "items/%s.json" % i)))
        m = d["model"]["model"]
        if not ref_ok(m, "models"):
            errs.append("missing model " + m)
    for n, _ in aviation.ITEMS:
        d = json.load(open(os.path.join(assets_dir, "models/item/%s.json" % n)))
        for t in d["textures"].values():
            if not ref_ok(t, "textures"):
                errs.append("missing tex " + t)
    d = json.load(open(os.path.join(assets_dir, "models/block/radar.json")))
    for k, t in d["textures"].items():
        if not ref_ok(t, "textures"):
            errs.append("missing tex " + t)
    for e in d["elements"]:
        if min(e["from"]) < 0 or max(e["to"]) > 16:
            errs.append("element out of range")
    bs = json.load(open(os.path.join(assets_dir, "blockstates/radar.json")))
    if len(bs["variants"]) != 4:
        errs.append("blockstate variants")
    return errs


if __name__ == "__main__":
    root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    a = os.path.join(root, "src/main/resources/assets/dronesinminecraft")
    generate_all(a)
    e = check(a)
    print("OK" if not e else "\n".join(e))
    sys.exit(1 if e else 0)
