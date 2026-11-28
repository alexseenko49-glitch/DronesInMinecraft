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

if errors:
    print("\n".join("ERROR: " + e for e in errors))
    sys.exit(1)
print("all checks passed")
