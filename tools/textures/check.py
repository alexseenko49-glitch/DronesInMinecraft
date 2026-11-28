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
}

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
}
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
