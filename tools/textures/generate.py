#!/usr/bin/env python3
"""
Texture / item-model generator for "Drones in Minecraft" (mod id: dronesinminecraft).

Run from anywhere:  python3 tools/textures/generate.py
Requires Pillow (pip install pillow).

Produces:
  assets/dronesinminecraft/textures/entity/drone.png      (64x32, entity model texture)
  assets/dronesinminecraft/textures/item/drone.png        (16x16, top-down icon / particle)
  assets/dronesinminecraft/textures/item/drone_remote.png (16x16, RC transmitter)
  assets/dronesinminecraft/icon.png                       (128x128 mod icon)
  assets/dronesinminecraft/models/item/drone.json         (3D block-model of the drone)
  assets/dronesinminecraft/models/item/drone_remote.json
  assets/dronesinminecraft/items/drone.json, items/drone_remote.json

ENTITY TEXTURE UV SPEC (textures/entity/drone.png, 64x32)
---------------------------------------------------------
Minecraft cuboid box-UV convention. Cuboid size w(x) h(y) d(z) at offset (u,v):
  top    : (u+d,     v)   size w x d
  bottom : (u+d+w,   v)   size w x d
  side   : (u,       v+d) size d x h
  front  : (u+d,     v+d) size w x h   (north, -Z)
  side   : (u+d+w,   v+d) size d x h
  back   : (u+2d+w,  v+d) size w x h
  footprint 2(d+w) x (d+h).  Model units are pixels (1/16 block).

  part     size (w,h,d)  uv       footprint  notes
  body     6x2x6         (0,0)    24x8       front (north) is the camera side
  camera   2x2x1         (0,8)    6x3        black lens + cyan glint on its front
  arm_x    8x1x1         (0,12)   18x2
  arm_z    1x1x8         (0,16)   18x9
  motor    2x2x2         (28,0)   8x4        4 copies share uv
  blade_a  5x0x1         (28,8)   12x1       top (29,8) 5x1, bottom (34,8) 5x1
  blade_b  1x0x5         (28,10)  12x5       top (33,10) 1x5, bottom (34,10) 1x5
  led red  1x1x1         (44,0)   4x2        whole 4x2 area red
  led grn  1x1x1         (48,0)   4x2        whole 4x2 area green
Everything else is transparent.

Also produces (military set):
  textures/entity/shahed.png     (128x128)  fixed-wing delta kamikaze drone
  textures/entity/pvo.png        (128x64)   air-defence flak turret
  textures/entity/pvo_shell.png  (16x16)    flak shell / tracer projectile
  textures/item/shahed.png, textures/item/pvo.png (16x16 icons)
  models/item/shahed.json, models/item/pvo.json (item/generated)
  items/shahed.json, items/pvo.json

SHAHED UV SPEC (textures/entity/shahed.png, 128x128) - same box-UV convention
  part        size (w,h,d)  uv       footprint  notes
  fuselage    5x5x30        (0,0)    70x35      tan paint; front (north) meets the nose,
                                                back (south) face = engine / prop mount;
                                                darker warhead band + red ring near front
  nose        3x3x4         (0,36)   14x7       dark warhead tip, seeker on its front
  wing_root   34x1x12       (0,44)   92x13      rear, widest slab of the delta
  wing_mid    24x1x8        (0,58)   64x9       in front of wing_root
  wing_front  14x1x6        (0,68)   40x7       front-most, narrowest
                                                (top/bottom faces of the three slabs are
                                                painted as one 34x26 delta: lighter inside
                                                the leading-edge diagonal, darker outside)
  winglet     1x8x8         (72,0)   18x16      2 copies share uv (vertical tip fins)
  prop_hub    2x2x2         (72,18)  8x4
  blade_a     1x10x0        (82,18)  2x10       north (82,18) 1x10, south (83,18) 1x10
  blade_b     10x1x0        (86,18)  20x1       north (86,18) 10x1, south (96,18) 10x1

PVO UV SPEC (textures/entity/pvo.png, 128x64)
  base        22x4x22       (0,0)    88x26      armoured platform, rivets + hatch on top
  turret      14x8x14       (0,26)   56x22      rotating body, mantlet on the front
  barrel      2x2x16        (60,26)  36x18      2 copies share uv; front face = black muzzle
  radar_dish  8x6x1         (96,0)   18x7       dish on the front (north) face
  radar_mast  1x6x1         (96,8)   4x7

PVO_SHELL UV SPEC (textures/entity/pvo_shell.png, 16x16)
  shell       2x2x4         (0,0)    12x6       glowing brass tracer; back face white-hot
Everything outside the listed areas is transparent.
"""
import json
import sys
import os
import random

from PIL import Image, ImageDraw

sys.dont_write_bytecode = True  # keep tools/textures free of __pycache__ (military.py import)

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "dronesinminecraft")

# ----------------------------------------------------------------------------
# Palette (kept small, vanilla-ish)
# ----------------------------------------------------------------------------
OUTLINE = (28, 30, 34)
BODY_D = (52, 56, 62)
BODY = (68, 72, 79)
BODY_L = (82, 87, 94)
PANEL = (98, 103, 111)
PANEL_L = (118, 124, 132)
PANEL_D = (86, 91, 98)
METAL_D = (92, 96, 103)
METAL = (138, 143, 150)
METAL_L = (172, 177, 183)
METAL_XL = (205, 209, 214)
PROP_D = (22, 22, 25)
PROP = (36, 37, 41)
PROP_L = (54, 56, 61)
LENS = (10, 11, 15)
LENS_BLUE = (24, 52, 82)
GLINT = (110, 235, 255)
RED_D = (150, 20, 20)
RED = (225, 38, 38)
RED_L = (255, 120, 105)
GRN_D = (20, 120, 35)
GRN = (50, 210, 70)
GRN_L = (150, 255, 160)

rng = random.Random(1337)


def a(c, alpha=255):
    return (c[0], c[1], c[2], alpha)


def jitter(c, amt=4):
    d = rng.randint(-amt, amt)
    return tuple(max(0, min(255, x + d)) for x in c[:3])


def put(img, x, y, c, noise=0):
    if noise:
        c = jitter(c, noise)
    img.putpixel((x, y), a(c))


def rect(img, x, y, w, h, c, noise=0):
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            put(img, xx, yy, c, noise)


# ----------------------------------------------------------------------------
# Entity texture
# ----------------------------------------------------------------------------
def body_top(img, ox, oy):
    # 6x6: darker rim, lighter inset panel, small status dot near the front
    rect(img, ox, oy, 6, 6, BODY, 3)
    for i in range(6):
        put(img, ox + i, oy, BODY_D)
        put(img, ox + i, oy + 5, BODY_D)
        put(img, ox, oy + i, BODY_D)
        put(img, ox + 5, oy + i, BODY_D)
    rect(img, ox + 1, oy + 1, 4, 4, PANEL, 3)
    put(img, ox + 1, oy + 1, PANEL_L)
    put(img, ox + 2, oy + 1, PANEL_L)
    put(img, ox + 1, oy + 2, PANEL_L)
    put(img, ox + 4, oy + 4, PANEL_D)
    put(img, ox + 3, oy + 4, PANEL_D)
    put(img, ox + 4, oy + 3, PANEL_D)
    # tiny screws in the rim corners
    for (sx, sy) in ((0, 0), (5, 0), (0, 5), (5, 5)):
        put(img, ox + sx, oy + sy, OUTLINE)


def body_bottom(img, ox, oy):
    rect(img, ox, oy, 6, 6, BODY_D, 3)
    for i in range(6):
        put(img, ox + i, oy, OUTLINE)
        put(img, ox + i, oy + 5, OUTLINE)
        put(img, ox, oy + i, OUTLINE)
        put(img, ox + 5, oy + i, OUTLINE)
    # battery pack with a yellow-ish label stripe
    rect(img, ox + 1, oy + 2, 4, 2, BODY, 2)
    put(img, ox + 2, oy + 2, (170, 150, 60))
    put(img, ox + 3, oy + 2, (170, 150, 60))


def body_side(img, ox, oy, w, kind):
    # 2 px tall: light top edge row, darker lower row
    for x in range(w):
        put(img, ox + x, oy, BODY_L, 3)
        put(img, ox + x, oy + 1, BODY_D, 3)
    put(img, ox, oy, BODY)
    put(img, ox + w - 1, oy, BODY)
    put(img, ox, oy + 1, OUTLINE)
    put(img, ox + w - 1, oy + 1, OUTLINE)
    if kind == "front":
        # camera socket in the middle
        put(img, ox + 2, oy + 1, OUTLINE)
        put(img, ox + 3, oy + 1, OUTLINE)
    elif kind == "back":
        # vent slits
        put(img, ox + 1, oy + 1, OUTLINE)
        put(img, ox + 3, oy + 1, OUTLINE)
        put(img, ox + 4, oy, (40, 120, 60))  # little charging indicator
    else:
        put(img, ox + 2, oy + 1, BODY)
        put(img, ox + 3, oy + 1, BODY)


def camera(img, u, v):
    # top (1,8) 2x1, bottom (3,8) 2x1
    rect(img, u + 1, v, 2, 1, BODY_L)
    rect(img, u + 3, v, 2, 1, OUTLINE)
    # side (0,9) 1x2, front (1,9) 2x2, side (3,9) 1x2, back (4,9) 2x2
    rect(img, u, v + 1, 1, 2, BODY_D)
    rect(img, u + 3, v + 1, 1, 2, BODY_D)
    rect(img, u + 4, v + 1, 2, 2, BODY)
    put(img, u + 1, v + 1, GLINT)
    put(img, u + 2, v + 1, LENS)
    put(img, u + 1, v + 2, LENS)
    put(img, u + 2, v + 2, LENS_BLUE)


def carbon(img, x, y, w, h, light=False):
    for yy in range(h):
        for xx in range(w):
            c = BODY_D if ((xx + yy) % 2 == 0) else (46, 49, 55)
            if light:
                c = BODY if ((xx + yy) % 2 == 0) else BODY_D
            put(img, x + xx, y + yy, c, 2)


def arms(img):
    # arm_x: (0,12), w8 h1 d1
    u, v = 0, 12
    carbon(img, u + 1, v, 8, 1, light=True)      # top
    carbon(img, u + 9, v, 8, 1)                  # bottom
    put(img, u, v + 1, OUTLINE)                  # end cap
    carbon(img, u + 1, v + 1, 8, 1)              # front
    put(img, u + 9, v + 1, OUTLINE)              # end cap
    carbon(img, u + 10, v + 1, 8, 1)             # back
    # arm_z: (0,16), w1 h1 d8
    u, v = 0, 16
    carbon(img, u + 8, v, 1, 8, light=True)      # top
    carbon(img, u + 9, v, 1, 8)                  # bottom
    carbon(img, u, v + 8, 8, 1)                  # side
    put(img, u + 8, v + 8, OUTLINE)              # front end cap
    carbon(img, u + 9, v + 8, 8, 1)              # side
    put(img, u + 17, v + 8, OUTLINE)             # back end cap


def motor(img, u, v):
    # top (30,0): hub with shaft
    put(img, u + 2, v, METAL_L)
    put(img, u + 3, v, METAL)
    put(img, u + 2, v + 1, METAL)
    put(img, u + 3, v + 1, METAL_D)
    # bottom (32,0)
    rect(img, u + 4, v, 2, 2, METAL_D)
    # four sides: bright bell on top row, dark coil band below
    for i in range(4):
        x = u + i * 2
        put(img, x, v + 2, METAL_XL if i % 2 == 0 else METAL_L)
        put(img, x + 1, v + 2, METAL_L if i % 2 == 0 else METAL)
        put(img, x, v + 3, METAL_D)
        put(img, x + 1, v + 3, (64, 52, 40))   # copper-ish coil glimpse


def blades(img):
    # blade_a: top (29,8) 5x1, bottom (34,8) 5x1
    row = [PROP_L, PROP, PROP_D, PROP, PROP_L]
    for i, c in enumerate(row):
        put(img, 29 + i, 8, c)
        put(img, 34 + i, 8, PROP_D if c != PROP_L else PROP)
    put(img, 31, 8, METAL_D)  # hub
    # blade_b: top (33,10) 1x5, bottom (34,10) 1x5
    for i, c in enumerate(row):
        put(img, 33, 10 + i, c)
        put(img, 34, 10 + i, PROP_D if c != PROP_L else PROP)
    put(img, 33, 12, METAL_D)


def led(img, u, v, base, light, dark):
    rect(img, u, v, 4, 2, base)
    put(img, u + 1, v, light)       # top glows brightest
    put(img, u + 2, v, dark)        # bottom
    put(img, u + 1, v + 1, light)   # front


def make_entity():
    img = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    body_top(img, 6, 0)
    body_bottom(img, 12, 0)
    body_side(img, 0, 6, 6, "side")
    body_side(img, 6, 6, 6, "front")
    body_side(img, 12, 6, 6, "side")
    body_side(img, 18, 6, 6, "back")
    camera(img, 0, 8)
    arms(img)
    motor(img, 28, 0)
    blades(img)
    led(img, 44, 0, RED, RED_L, RED_D)
    led(img, 48, 0, GRN, GRN_L, GRN_D)
    return img


# ----------------------------------------------------------------------------
# Item textures (16x16)
# ----------------------------------------------------------------------------
def draw_px(img, pts, c, noise=0):
    for (x, y) in pts:
        put(img, x, y, c, noise)


def make_item_drone():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    # rotors: 5x5 rounded "spinning" discs (dark rim, blurred grey interior,
    # a darker blade streak) in the four corners, metal hub in the middle
    centres = ((2, 2), (13, 2), (2, 13), (13, 13))
    for (cx, cy) in centres:
        for dy in range(-2, 3):
            for dx in range(-2, 3):
                if abs(dx) + abs(dy) > 3:
                    continue
                rim = abs(dx) == 2 or abs(dy) == 2
                put(img, cx + dx, cy + dy, PROP_D if rim else PROP_L, 0 if rim else 3)
        for k in (-1, 1):
            put(img, cx + k, cy, PROP)
        put(img, cx, cy, METAL_L)
    # short arms joining each rotor to a body corner
    for (cx, cy) in centres:
        sx = 1 if cx < 8 else -1
        sy = 1 if cy < 8 else -1
        put(img, cx + sx, cy + sy, METAL_D)
        put(img, cx + 2 * sx, cy + 2 * sy, BODY_D)
    # body 6x6 at (5..10) with outline
    rect(img, 5, 5, 6, 6, BODY, 3)
    for i in range(5, 11):
        put(img, i, 4, OUTLINE)
        put(img, i, 11, OUTLINE)
        put(img, 4, i, OUTLINE)
        put(img, 11, i, OUTLINE)
    rect(img, 6, 6, 4, 4, PANEL, 3)
    put(img, 6, 6, PANEL_L)
    put(img, 7, 6, PANEL_L)
    put(img, 6, 7, PANEL_L)
    put(img, 9, 9, PANEL_D)
    put(img, 8, 9, PANEL_D)
    # camera at the front (top of icon)
    put(img, 7, 3, LENS)
    put(img, 8, 3, LENS)
    put(img, 7, 4, GLINT)
    put(img, 8, 4, LENS_BLUE)
    put(img, 6, 3, OUTLINE)
    put(img, 9, 3, OUTLINE)
    # nav LEDs: red front-left, green front-right
    put(img, 5, 5, RED)
    put(img, 10, 5, GRN)
    put(img, 5, 10, RED_D)
    put(img, 10, 10, GRN_D)
    return img


def make_item_remote():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    IRON = (160, 164, 168)
    IRON_L = (200, 203, 206)
    IRON_D = (112, 116, 121)
    STONE = (125, 125, 125)
    STONE_L = (150, 150, 150)
    STONE_D = (90, 90, 90)
    # antenna: from body top-right going up-right
    ant = [(12, 6), (12, 5), (13, 4), (13, 3), (13, 2)]
    for (x, y) in ant:
        put(img, x, y, OUTLINE)
    put(img, 13, 1, (60, 62, 68))
    put(img, 14, 1, OUTLINE)
    put(img, 13, 0, OUTLINE)
    put(img, 12, 0, (90, 92, 98))
    # body: x 1..14, y 6..14 (rounded corners)
    x0, y0, x1, y1 = 1, 6, 14, 14
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            corner = (x in (x0, x1)) and (y in (y0, y1))
            if corner:
                continue
            edge = x in (x0, x1) or y in (y0, y1)
            if edge:
                put(img, x, y, OUTLINE)
            else:
                c = IRON
                if y == y0 + 1 or x == x0 + 1:
                    c = IRON_L
                elif y == y1 - 1 or x == x1 - 1:
                    c = IRON_D
                put(img, x, y, c, 3)
    # grip bottom bump (handles)
    for x in (2, 3, 12, 13):
        put(img, x, 15, OUTLINE)
    put(img, 3, 14, IRON_D)
    put(img, 12, 14, IRON_D)
    put(img, 2, 14, OUTLINE)
    put(img, 13, 14, OUTLINE)
    # joysticks: 3x3 dark wells with stick heads
    for cx in (4, 11):
        cy = 10
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                put(img, cx + dx, cy + dy, (50, 52, 57))
        put(img, cx - 1, cy - 1, (38, 40, 44))
        put(img, cx, cy, (24, 24, 28))
        put(img, cx, cy - 1, (90, 92, 98))     # stick head highlight
        put(img, cx, cy - 2, (70, 72, 78))     # stick top poking up
    # centre stone button (2x2)
    for (bx, by) in ((6, 11), (6, 12), (9, 11), (9, 12), (7, 13), (8, 13)):
        put(img, bx, by, (58, 60, 64))
    put(img, 7, 11, STONE_L)
    put(img, 8, 11, STONE)
    put(img, 7, 12, STONE)
    put(img, 8, 12, STONE_D)
    # small screen / label strip
    put(img, 7, 8, (40, 70, 80))
    put(img, 8, 8, (60, 140, 150))
    # tiny red LED top-left
    put(img, 3, 7, RED)
    return img


# ----------------------------------------------------------------------------
# Mod icon 128x128 (drawn at 32x32, upscaled x4)
# ----------------------------------------------------------------------------
def make_icon():
    S = 32
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    # rounded sky tile background
    for y in range(S):
        t = y / (S - 1)
        sky = (int(96 + 60 * t), int(150 + 50 * t), int(225 + 15 * t))
        for x in range(S):
            corner = min(x, S - 1 - x) + min(y, S - 1 - y)
            if corner < 3:
                continue
            put(img, x, y, sky, 2)
    # grass strip at the bottom
    for y in range(26, S):
        for x in range(S):
            if img.getpixel((x, y))[3] == 0:
                continue
            c = (92, 160, 60) if y < 28 else (122, 86, 58)
            if y == 26:
                c = (110, 180, 70)
            put(img, x, y, c, 6)
    # outline of tile
    for x in range(S):
        for y in range(S):
            if img.getpixel((x, y))[3] == 0:
                continue
            for (dx, dy) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if not (0 <= nx < S and 0 <= ny < S) or img.getpixel((nx, ny))[3] == 0:
                    put(img, x, y, (30, 40, 60))
                    break
    # drone shadow on grass
    for x in range(10, 22):
        put(img, x, 27, (60, 110, 40))
    # drone (front 3/4 view), centred around (16, 13)
    cx, cy = 16, 13
    # arms
    for x in range(7, 25):
        put(img, x, cy + 1, BODY_D)
        put(img, x, cy + 2, OUTLINE)
    # motors (2 wide x 3 tall) at both ends + back pair (smaller, darker)
    for mx in (6, 24):
        rect(img, mx, cy - 2, 2, 4, METAL)
        put(img, mx, cy - 2, METAL_XL)
        put(img, mx + 1, cy - 2, METAL_L)
        put(img, mx, cy + 1, METAL_D)
        put(img, mx + 1, cy + 1, METAL_D)
    for mx in (9, 21):
        rect(img, mx, cy - 3, 2, 2, METAL_D)
        put(img, mx, cy - 3, METAL)
    # propellers (blurred discs, semi-transparent dark)
    def prop(px, py, half):
        for x in range(px - half, px + half + 2):
            c = PROP if abs(x - px - 0.5) < half * 0.6 else PROP_L
            put(img, x, py, c)
        put(img, px, py, METAL_L)
        put(img, px + 1, py, METAL_L)
    prop(6, cy - 3, 4)
    prop(24, cy - 3, 4)
    prop(9, cy - 4, 3)
    prop(21, cy - 4, 3)
    # body (8 wide, 5 tall front + top panel)
    bx0, bx1 = 11, 20
    for x in range(bx0, bx1 + 1):
        put(img, x, cy - 2, OUTLINE)
        put(img, x, cy + 4, OUTLINE)
    for y in range(cy - 2, cy + 5):
        put(img, bx0, y, OUTLINE)
        put(img, bx1, y, OUTLINE)
    rect(img, bx0 + 1, cy - 1, bx1 - bx0 - 1, 2, PANEL, 3)       # top panel
    rect(img, bx0 + 1, cy - 1, 3, 1, PANEL_L)
    rect(img, bx0 + 1, cy + 1, bx1 - bx0 - 1, 3, BODY, 3)        # front face
    rect(img, bx0 + 1, cy + 3, bx1 - bx0 - 1, 1, BODY_D, 2)
    # camera lens (3x3 with ring) hanging below front
    rect(img, 14, cy + 2, 4, 4, OUTLINE)
    rect(img, 15, cy + 3, 2, 2, LENS)
    put(img, 15, cy + 3, GLINT)
    put(img, 16, cy + 4, LENS_BLUE)
    # nav LEDs
    put(img, bx0 + 1, cy + 1, RED)
    put(img, bx1 - 1, cy + 1, GRN)
    put(img, 6, cy + 2, RED_L)
    put(img, 25, cy + 2, GRN_L)
    return img.resize((128, 128), Image.NEAREST)


# ----------------------------------------------------------------------------
# Item model JSON
# ----------------------------------------------------------------------------
TW, TH = 64, 32


def uvr(x, y, w, h, flip_v=False, flip_u=False):
    """Texel rect -> block-model uv (0..16 space, normalized by texture size)."""
    u1, v1, u2, v2 = x * 16 / TW, y * 16 / TH, (x + w) * 16 / TW, (y + h) * 16 / TH
    if flip_u:
        u1, u2 = u2, u1
    if flip_v:
        v1, v2 = v2, v1
    return [round(u1, 4), round(v1, 4), round(u2, 4), round(v2, 4)]


def box_faces(u, v, w, h, d, faces=None):
    f = {
        "up": {"uv": uvr(u + d, v, w, d, flip_v=True), "texture": "#drone"},
        "down": {"uv": uvr(u + d + w, v, w, d), "texture": "#drone"},
        "north": {"uv": uvr(u + d, v + d, w, h), "texture": "#drone"},
        "east": {"uv": uvr(u, v + d, d, h), "texture": "#drone"},
        "south": {"uv": uvr(u + 2 * d + w, v + d, w, h), "texture": "#drone"},
        "west": {"uv": uvr(u + d + w, v + d, d, h), "texture": "#drone"},
    }
    if faces:
        f = {k: f[k] for k in faces}
    return f


# Model-space geometry in pixels, drone centre at origin, y up, -Z = front.
OFF = (8.0, 6.0, 8.0)  # shift into 0..16 block space


def el(name, frm, to, faces):
    return {
        "name": name,
        "from": [round(frm[i] + OFF[i], 4) for i in range(3)],
        "to": [round(to[i] + OFF[i], 4) for i in range(3)],
        "faces": faces,
    }


def make_drone_model():
    els = []
    els.append(el("body", (-3, 0, -3), (3, 2, 3), box_faces(0, 0, 6, 2, 6)))
    els.append(el("camera", (-1, -0.5, -4), (1, 1.5, -3), box_faces(0, 8, 2, 2, 1)))
    els.append(el("arm_x", (-4, 0.5, -0.5), (4, 1.5, 0.5), box_faces(0, 12, 8, 1, 1)))
    els.append(el("arm_z", (-0.5, 0.5, -4), (0.5, 1.5, 4), box_faces(0, 16, 1, 1, 8)))
    motors = [(-4.5, 0), (4.5, 0), (0, -4.5), (0, 4.5)]
    for i, (mx, mz) in enumerate(motors):
        els.append(el("motor%d" % i, (mx - 1, 1.5, mz - 1), (mx + 1, 3.5, mz + 1),
                      box_faces(28, 0, 2, 2, 2)))
    for i, (mx, mz) in enumerate(motors):
        y = 3.6
        els.append(el("blade_a%d" % i, (mx - 2.5, y, mz - 0.5), (mx + 2.5, y, mz + 0.5),
                      box_faces(28, 8, 5, 0, 1, faces=("up", "down"))))
        els.append(el("blade_b%d" % i, (mx - 0.5, y, mz - 2.5), (mx + 0.5, y, mz + 2.5),
                      box_faces(28, 10, 1, 0, 5, faces=("up", "down"))))
    # nav LEDs on the body's top corners: red = left (-X), green = right (+X)
    leds = [(-3, -3, 44), (2, -3, 48), (-3, 2, 44), (2, 2, 48)]
    for i, (lx, lz, lu) in enumerate(leds):
        els.append(el("led%d" % i, (lx, 2, lz), (lx + 1, 3, lz + 1), box_faces(lu, 0, 1, 1, 1)))

    return {
        "credit": "Generated by tools/textures/generate.py",
        "texture_size": [TW, TH],
        "textures": {
            "drone": "dronesinminecraft:entity/drone",
            "particle": "dronesinminecraft:item/drone",
        },
        "elements": els,
        "gui_light": "side",
        "display": {
            "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
            "fixed": {"rotation": [-90, 0, 0], "translation": [0, 0, -2], "scale": [0.9, 0.9, 0.9]},
            "head": {"rotation": [0, 180, 0], "translation": [0, 6, 0], "scale": [0.8, 0.8, 0.8]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0],
                                      "scale": [0.45, 0.45, 0.45]},
            "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0],
                                     "scale": [0.45, 0.45, 0.45]},
            "firstperson_righthand": {"rotation": [0, 135, 0], "translation": [0, 2, 0],
                                      "scale": [0.5, 0.5, 0.5]},
            "firstperson_lefthand": {"rotation": [0, 135, 0], "translation": [0, 2, 0],
                                     "scale": [0.5, 0.5, 0.5]},
        },
    }


def write_json(rel, obj):
    p = os.path.join(ASSETS, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")
    print("wrote", os.path.relpath(p, ROOT))


def save_png(rel, img):
    p = os.path.join(ASSETS, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    img.save(p, optimize=True)
    print("wrote", os.path.relpath(p, ROOT))


def main():
    save_png("textures/entity/drone.png", make_entity())
    save_png("textures/item/drone.png", make_item_drone())
    save_png("textures/item/drone_remote.png", make_item_remote())
    save_png("icon.png", make_icon())
    # military set: each texture gets its own seeded rng so the drone outputs
    # above (which share the global rng stream) stay byte-identical
    import military
    for rel, fn in military.TEXTURES:
        save_png(rel, fn())
    for name in ("shahed", "pvo"):
        write_json("models/item/%s.json" % name, {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": "dronesinminecraft:item/%s" % name},
        })
        write_json("items/%s.json" % name,
                   {"model": {"type": "minecraft:model", "model": "dronesinminecraft:item/%s" % name}})
    write_json("models/item/drone.json", make_drone_model())
    write_json("models/item/drone_remote.json", {
        "parent": "minecraft:item/handheld",
        "textures": {"layer0": "dronesinminecraft:item/drone_remote"},
    })
    write_json("items/drone.json", {"model": {"type": "minecraft:model", "model": "dronesinminecraft:item/drone"}})
    write_json("items/drone_remote.json",
               {"model": {"type": "minecraft:model", "model": "dronesinminecraft:item/drone_remote"}})
    # aviation set: entity textures (own seeded rngs; UV specs in aviation.py)
    import aviation
    for rel, fn in aviation.TEXTURES:
        if rel.startswith("textures/entity/"):
            save_png(rel, fn())
    # radar block + aviation item icons/models: single source in aviation_items.py
    import aviation_items
    aviation_items.generate_all(ASSETS)
    print("wrote radar block + aviation item assets (aviation_items.generate_all)")


if __name__ == "__main__":
    main()
