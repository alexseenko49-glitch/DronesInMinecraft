#!/usr/bin/env python3
"""Validate generated assets: JSON parses, referenced textures exist, PNG sizes are right.
Optional: --preview DIR writes 8x nearest-neighbour magnified copies of every PNG."""
import glob
import json
import os
import sys

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
ASSETS_ROOT = os.path.join(ROOT, "src", "main", "resources", "assets")
NS = "dronesinminecraft"
ASSETS = os.path.join(ASSETS_ROOT, NS)

errors = []


def tex_path(ref):
    ns, path = ref.split(":", 1) if ":" in ref else ("minecraft", ref)
    return os.path.join(ASSETS_ROOT, ns, "textures", path + ".png")


def model_path(ref):
    ns, path = ref.split(":", 1) if ":" in ref else ("minecraft", ref)
    return os.path.join(ASSETS_ROOT, ns, "models", path + ".json")


for p in sorted(glob.glob(os.path.join(ASSETS, "models", "**", "*.json"), recursive=True)):
    with open(p, encoding="utf-8") as f:
        m = json.load(f)
    texs = m.get("textures", {})
    for k, ref in texs.items():
        if ref.startswith("#"):
            continue
        if ref.startswith(NS + ":") and not os.path.isfile(tex_path(ref)):
            errors.append("%s: texture %s=%s missing" % (p, k, ref))
    for e in m.get("elements", []):
        for d, face in e.get("faces", {}).items():
            t = face.get("texture", "")
            if t.startswith("#") and t[1:] not in texs:
                errors.append("%s: element %s face %s uses undefined %s" % (p, e.get("name"), d, t))
            for c in face.get("uv", []):
                if not 0 <= c <= 16:
                    errors.append("%s: uv out of range in %s" % (p, e.get("name")))
        for c in e["from"] + e["to"]:
            if not -16 <= c <= 32:
                errors.append("%s: element %s out of bounds" % (p, e.get("name")))
    print("ok model", os.path.relpath(p, ROOT))

for p in sorted(glob.glob(os.path.join(ASSETS, "blockstates", "*.json"))):
    with open(p, encoding="utf-8") as f:
        d = json.load(f)
    for key, var in d.get("variants", {}).items():
        for m in (var if isinstance(var, list) else [var]):
            ref = m["model"]
            if ref.startswith(NS + ":") and not os.path.isfile(model_path(ref)):
                errors.append("%s: variant %s model %s missing" % (p, key, ref))
    print("ok state", os.path.relpath(p, ROOT))

for p in sorted(glob.glob(os.path.join(ASSETS, "models", "**", "*.json"), recursive=True)):
    with open(p, encoding="utf-8") as f:
        par = json.load(f).get("parent", "")
    if par.startswith(NS + ":") and not os.path.isfile(model_path(par)):
        errors.append("%s: parent %s missing" % (p, par))

for p in sorted(glob.glob(os.path.join(ASSETS, "items", "*.json"))):
    with open(p, encoding="utf-8") as f:
        d = json.load(f)
    ref = d["model"]["model"]
    if ref.startswith(NS + ":") and not os.path.isfile(model_path(ref)):
        errors.append("%s: model %s missing" % (p, ref))
    print("ok item ", os.path.relpath(p, ROOT))

expect = {
    "textures/entity/drone.png": (64, 32),
    "textures/item/drone.png": (16, 16),
    "textures/item/drone_remote.png": (16, 16),
    "icon.png": (128, 128),
    "textures/entity/shahed.png": (128, 128),
    "textures/entity/pvo.png": (128, 64),
    "textures/entity/pvo_shell.png": (16, 16),
    "textures/item/shahed.png": (16, 16),
    "textures/item/pvo.png": (16, 16),
    "textures/entity/autonomous_shahed.png": (128, 128),
    "textures/entity/palyanyk_2.png": (256, 256),
    "textures/entity/palyanyk_bomb.png": (32, 32),
    "textures/entity/palianytsia.png": (128, 64),
    "textures/entity/radar_screen.png": (128, 64),
    "textures/block/radar_base.png": (16, 16),
    "textures/block/radar_mast.png": (16, 16),
    "textures/block/radar_dish.png": (16, 16),
}
for _n in ("autonomous_shahed", "linker_tablet", "radar_screen", "palyanyk_2",
           "palyanyk_bomb", "palianytsia"):
    expect["textures/item/%s.png" % _n] = (16, 16)
for _n in ("autonomous_shahed", "linker_tablet", "radar_screen", "palyanyk_2",
           "palyanyk_bomb", "palianytsia", "radar"):
    if not os.path.isfile(os.path.join(ASSETS, "items", _n + ".json")):
        errors.append("missing items/%s.json" % _n)
if not os.path.isfile(os.path.join(ASSETS, "blockstates", "radar.json")):
    errors.append("missing blockstates/radar.json")

# box-UV areas that must be fully opaque (everything else should be transparent)
def box_area(u, v, w, h, d):
    rects = [(u + d, v, 2 * w, d), (u, v + d, 2 * (d + w), h)]
    return rects

PAINTED = {
    "textures/entity/shahed.png": (
        box_area(0, 0, 5, 5, 30) + box_area(0, 36, 3, 3, 4) + box_area(0, 44, 34, 1, 12)
        + box_area(0, 58, 24, 1, 8) + box_area(0, 68, 14, 1, 6) + box_area(72, 0, 1, 8, 8)
        + box_area(72, 18, 2, 2, 2) + [(82, 18, 2, 10), (86, 18, 20, 1)]),
    "textures/entity/pvo.png": (
        box_area(0, 0, 22, 4, 22) + box_area(0, 26, 14, 8, 14) + box_area(60, 26, 2, 2, 16)
        + box_area(96, 0, 8, 6, 1) + box_area(96, 8, 1, 6, 1)),
    "textures/entity/pvo_shell.png": box_area(0, 0, 2, 2, 4),
    "textures/entity/palyanyk_2.png": (
        box_area(0, 0, 8, 8, 96) + box_area(0, 104, 6, 6, 8) + box_area(32, 104, 6, 4, 14)
        + box_area(0, 124, 48, 2, 14) + box_area(0, 142, 20, 1, 8) + box_area(60, 142, 1, 12, 10)
        + box_area(128, 124, 2, 2, 2) + [(140, 124, 2, 14), (144, 124, 28, 1)]
        + box_area(128, 142, 2, 3, 3) + box_area(140, 142, 1, 4, 1)),
    "textures/entity/palyanyk_bomb.png": box_area(0, 0, 3, 3, 6) + box_area(0, 10, 5, 5, 1),
    "textures/entity/palianytsia.png": (
        box_area(0, 0, 4, 4, 40) + box_area(0, 44, 2, 2, 4) + box_area(0, 52, 16, 1, 6)
        + box_area(92, 0, 1, 8, 6) + box_area(92, 16, 12, 1, 5) + box_area(92, 24, 2, 2, 2)),
    "textures/entity/radar_screen.png": (
        box_area(0, 0, 40, 32, 4) + box_area(92, 0, 4, 8, 4) + box_area(0, 38, 16, 2, 8)),
}
PAINTED["textures/entity/autonomous_shahed.png"] = PAINTED["textures/entity/shahed.png"]
for rel, size in expect.items():
    p = os.path.join(ASSETS, rel)
    if not os.path.isfile(p):
        errors.append("missing " + rel)
        continue
    im = Image.open(p)
    if im.size != size:
        errors.append("%s is %s, expected %s" % (rel, im.size, size))
    print("ok png  ", rel, im.size, im.mode)
    if rel in PAINTED:
        im = im.convert("RGBA")
        mask = set()
        for (x0, y0, w, h) in PAINTED[rel]:
            for y in range(y0, y0 + h):
                for x in range(x0, x0 + w):
                    mask.add((x, y))
        holes = sum(1 for p in mask if im.getpixel(p)[3] != 255)
        stray = sum(1 for y in range(im.size[1]) for x in range(im.size[0])
                    if (x, y) not in mask and im.getpixel((x, y))[3] != 0)
        if holes or stray:
            errors.append("%s: %d unpainted uv pixels, %d stray pixels" % (rel, holes, stray))

if "--preview" in sys.argv:
    out = sys.argv[sys.argv.index("--preview") + 1]
    os.makedirs(out, exist_ok=True)
    for rel in expect:
        im = Image.open(os.path.join(ASSETS, rel)).convert("RGBA")
        scale = 8 if im.size[0] <= 64 else 4
        big = im.resize((im.size[0] * scale, im.size[1] * scale), Image.NEAREST)
        # checkerboard behind transparency
        bg = Image.new("RGBA", big.size, (255, 255, 255, 255))
        for y in range(0, big.size[1], scale):
            for x in range(0, big.size[0], scale):
                if ((x // scale) + (y // scale)) % 2:
                    bg.paste((200, 200, 200, 255), (x, y, x + scale, y + scale))
        bg.alpha_composite(big)
        name = rel.replace("/", "_")
        bg.save(os.path.join(out, name))
        print("preview", os.path.join(out, name))
    # top-down composite of the shahed (wing slab tops + fuselage top + winglet tops), nose up
    sh = Image.open(os.path.join(ASSETS, "textures/entity/shahed.png")).convert("RGBA")
    comp = Image.new("RGBA", (40, 40), (90, 140, 200, 255))
    def blit(src_rect, dx, dy):
        x0, y0, w, h = src_rect
        comp.alpha_composite(sh.crop((x0, y0, x0 + w, y0 + h)).transpose(Image.FLIP_TOP_BOTTOM), (dx, dy))
    # plan: z=0 rear .. 25 front; flipped so the front is up. wing rear edge at y=30
    blit((12, 44, 34, 12), 3, 30 - 12)        # root   (z 0..11)
    blit((8, 58, 24, 8), 8, 30 - 20)          # mid    (z 12..19)
    blit((6, 68, 14, 6), 13, 30 - 26)         # front  (z 20..25)
    blit((30, 0, 5, 30), 17, 30 - 26)         # fuselage top, rear 4 px behind the wing
    blit((4, 36, 3, 4), 18, 0)                # nose top
    blit((80, 0, 1, 8), 2, 30 - 8)            # winglets
    blit((80, 0, 1, 8), 37, 30 - 8)
    comp = comp.resize((comp.size[0] * 8, comp.size[1] * 8), Image.NEAREST)
    comp.save(os.path.join(out, "shahed_topdown.png"))
    print("preview", os.path.join(out, "shahed_topdown.png"))

if errors:
    print("\n".join("ERROR: " + e for e in errors))
    sys.exit(1)
print("all checks passed")
