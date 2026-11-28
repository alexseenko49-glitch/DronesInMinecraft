"""Military texture set (Shahed drone, PVO flak turret, flak shell) for generate.py.

UV layouts are documented in the header of generate.py. Every texture is drawn
with its own seeded rng so the output is deterministic and independent of the
drone textures.
"""
import random

from PIL import Image

# ----------------------------------------------------------------------------
# Palettes
# ----------------------------------------------------------------------------
# Shahed: beige-grey paint
SH_O = (58, 55, 48)
SH_DD = (86, 82, 72)
SH_D = (110, 105, 92)
SH = (136, 130, 115)
SH_L = (156, 150, 134)
SH_XL = (176, 170, 153)
WH_D = (46, 46, 45)       # warhead
WH = (64, 64, 62)
WH_L = (86, 86, 83)
ENG_D = (30, 31, 33)
ENG = (56, 57, 60)
ENG_L = (92, 94, 98)
ENG_XL = (130, 132, 136)
PROP_D = (24, 24, 26)
PROP = (40, 40, 43)
PROP_L = (60, 60, 64)
RED_D = (130, 26, 22)
RED = (184, 40, 32)
LENS = (12, 13, 16)
GLINT = (150, 190, 210)

# PVO: olive drab + gun metal
OL_O = (34, 40, 24)
OL_DD = (50, 58, 35)
OL_D = (66, 76, 45)
OL = (84, 96, 57)
OL_L = (102, 115, 70)
OL_XL = (122, 134, 86)
GM_D = (30, 32, 34)
GM = (50, 53, 56)
GM_L = (74, 78, 82)
GM_XL = (104, 108, 112)
HOLE = (8, 8, 9)
STENCIL = (176, 178, 164)
DISH_D = (120, 124, 116)
DISH = (150, 154, 144)
DISH_L = (178, 182, 172)

# Shell: glowing tracer
SHL_W = (255, 252, 222)
SHL_Y = (255, 226, 96)
SHL_O = (255, 168, 40)
SHL_B = (222, 160, 52)
SHL_BD = (176, 112, 30)

_rng = random.Random(0)


def seed(s):
    global _rng
    _rng = random.Random(s)


def put(img, x, y, c, noise=0):
    if noise:
        d = _rng.randint(-noise, noise)
        c = tuple(max(0, min(255, v + d)) for v in c[:3])
    img.putpixel((x, y), (c[0], c[1], c[2], 255))


def pc(img, x, y, c):
    """Put a colour spec: None (skip), (r, g, b) or ((r, g, b), noise)."""
    if c is None:
        return
    if isinstance(c[0], tuple):
        put(img, x, y, c[0], c[1])
    else:
        put(img, x, y, c)


def rect(img, x, y, w, h, c, noise=0):
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            put(img, xx, yy, c, noise)


def box(u, v, w, h, d):
    """Face rects (x, y, w, h) of a box-UV cuboid."""
    return {
        "top": (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "east": (u, v + d, d, h),          # front edge = right-most column
        "north": (u + d, v + d, w, h),
        "west": (u + d + w, v + d, d, h),  # front edge = left-most column
        "south": (u + 2 * d + w, v + d, w, h),
    }


def paint_along(img, face, fn, front_right):
    """Side face of length d: fn(z, row) with z = 0 at the rear, d-1 at the front."""
    x0, y0, w, h = face
    for col in range(w):
        z = col if front_right else w - 1 - col
        for row in range(h):
            pc(img, x0 + col, y0 + row, fn(z, row))


def paint_topdown(img, face, fn):
    """Top/bottom face: fn(x, z) with z = 0 at the rear row, d-1 at the front row."""
    x0, y0, w, d = face
    for z in range(d):
        for x in range(w):
            pc(img, x0 + x, y0 + z, fn(x, z))


def outline_face(img, face, c):
    x0, y0, w, h = face
    for x in range(w):
        put(img, x0 + x, y0, c)
        put(img, x0 + x, y0 + h - 1, c)
    for y in range(h):
        put(img, x0, y0 + y, c)
        put(img, x0 + w - 1, y0 + y, c)


# ----------------------------------------------------------------------------
# Shahed
# ----------------------------------------------------------------------------
FUS_LEN = 30
SEAMS = (5, 13, 21)          # z rows of panel seams (from rear)
RING = 23                    # red ring
WARHEAD = 24                 # z >= this is the darker warhead section
ENGINE = 4                   # z <= this is the engine bay


def fus_long(z, across, edge, base):
    """Shared colouring for long fuselage faces. across: 0..4, edge: bool."""
    if z >= WARHEAD:
        c = WH_L if across == 0 else (WH_D if edge else WH)
        if z == FUS_LEN - 1:
            c = WH_D
        return (c, 2)
    if z == RING:
        return RED if not edge else RED_D
    if z in SEAMS:
        return SH_DD
    if z <= ENGINE:
        c = SH_D if not edge else SH_DD
        return (c, 2)
    return (base if not edge else SH_D, 3)


def shahed_fuselage(img):
    f = box(0, 0, 5, 5, FUS_LEN)

    def top(x, z):
        edge = x in (0, 4)
        base = SH_L if x == 2 else SH
        c = fus_long(z, 0 if x == 2 else 1, edge, base)
        if z <= ENGINE and z not in SEAMS and x in (1, 2, 3) and z in (1, 3):
            return ENG_D          # engine cooling slits
        if z == 10 and x == 2:
            return ENG            # GPS antenna bump
        if z == 17 and x == 2:
            return SH_XL
        return c

    def bottom(x, z):
        edge = x in (0, 4)
        c = fus_long(z, 1, edge, SH_D)
        if z == 8 and x == 2:
            return SH_O           # pitot / drain
        if isinstance(c, tuple) and isinstance(c[0], tuple) and z < WARHEAD and z > ENGINE:
            return (SH_D if not edge else SH_DD, 3)
        return c

    paint_topdown(img, f["top"], top)
    paint_topdown(img, f["bottom"], bottom)

    def side_fn(front_right):
        def fn(z, row):
            edge = row == 4
            if row == 0:
                base = SH_L
            elif row == 4:
                base = SH_D
            else:
                base = SH
            c = fus_long(z, 0 if row == 0 else 1, edge, base)
            if z <= ENGINE and z not in SEAMS and row == 2 and z in (1, 2, 3):
                return ENG_D      # side intake grille
            return c
        return fn

    paint_along(img, f["east"], side_fn(True), True)
    paint_along(img, f["west"], side_fn(False), False)

    # serial number "27" (3x3 glyphs) on both sides, rows 1..3, z 14..20
    glyphs = (["##.", ".#.", ".##"], ["###", "..#", ".#."])
    for key in ("east", "west"):
        x0, y0, w, h = f[key]
        start = x0 + 14 if key == "east" else x0 + w - 21
        for gi, g in enumerate(glyphs):
            for ry, line in enumerate(g):
                for rx, ch in enumerate(line):
                    if ch == "#":
                        put(img, start + gi * 4 + rx, y0 + 1 + ry, SH_O)

    # front face 5x5 (nose sits on the centre 3x3)
    x0, y0, _, _ = f["north"]
    rect(img, x0, y0, 5, 5, WH_D, 2)
    rect(img, x0 + 1, y0 + 1, 3, 3, WH, 2)
    for (cx, cy) in ((0, 0), (4, 0), (0, 4), (4, 4)):
        put(img, x0 + cx, y0 + cy, SH_O)
    # back face 5x5: engine / prop mount
    x0, y0, _, _ = f["south"]
    rect(img, x0, y0, 5, 5, ENG, 2)
    outline_face(img, f["south"], SH_DD)
    put(img, x0 + 1, y0 + 1, ENG_L)
    put(img, x0 + 2, y0 + 1, ENG_L)
    put(img, x0 + 1, y0 + 2, ENG_L)
    put(img, x0 + 2, y0 + 2, ENG_D)
    put(img, x0 + 3, y0 + 3, ENG_D)
    put(img, x0 + 2, y0 + 3, ENG_D)
    put(img, x0 + 3, y0 + 2, ENG_D)


def shahed_nose(img):
    f = box(0, 36, 3, 3, 4)
    shades = [WH_L, WH, WH, WH_D]  # rear -> front

    def top(x, z):
        c = shades[z]
        if x == 1 and z < 3:
            c = WH_L if z else (104, 104, 100)
        return (c, 2)

    paint_topdown(img, f["top"], top)
    paint_topdown(img, f["bottom"], lambda x, z: (WH_D if z else WH, 2))
    paint_along(img, f["east"], lambda z, r: ([WH_L, WH, WH_D][r] if z < 3 else WH_D), True)
    paint_along(img, f["west"], lambda z, r: ([WH_L, WH, WH_D][r] if z < 3 else WH_D), False)
    x0, y0, _, _ = f["north"]
    rect(img, x0, y0, 3, 3, WH_D)
    put(img, x0 + 1, y0 + 1, LENS)
    put(img, x0, y0, WH)
    put(img, x0 + 1, y0, GLINT)       # seeker glint
    put(img, x0 + 2, y0 + 2, (34, 34, 33))
    x0, y0, _, _ = f["south"]
    rect(img, x0, y0, 3, 3, WH, 2)


# Delta wing: the three slabs form a 34 x 26 plan (z = 0 rear .. 25 front),
# centred on x = 17. The leading edge runs from the root tip (x=+-17, rear)
# to the fuselage side (x=+-2.5) at the very front.
WING_SLABS = (  # (name, uv, w, d, z offset from rear of the plan)
    ("root", (0, 44), 34, 12, 0),
    ("mid", (0, 58), 24, 8, 12),
    ("front", (0, 68), 14, 6, 20),
)
PLAN_W, PLAN_D = 34, 26


def le_half_width(zc):
    return 17.0 - 14.5 * zc / PLAN_D


def wing_plan_colour(px, pz, top):
    """Colour of plan pixel (px 0..33, pz 0..25 from the rear)."""
    xc = px + 0.5
    zc = pz + 0.5
    dist = abs(xc - 17.0)
    hw = le_half_width(zc)
    inside = dist <= hw
    if not inside:
        # beyond the swept leading edge: unpainted darker filler
        if dist - hw < 1.0:
            return SH_O if top else SH_DD
        return (SH_DD if top else (76, 72, 63), 2)
    if hw - dist < 1.0:
        return SH_XL if top else SH_D            # leading edge highlight
    base = SH if top else SH_D
    lo = SH_D if top else SH_DD
    if dist < 2.5:
        return (base, 2)                          # under the fuselage
    # elevons: rear 3 rows, outboard of the fuselage, split in two
    if pz <= 2:
        if pz == 2:
            return lo                             # hinge line
        if abs(dist - 9.5) < 0.6:
            return lo                             # gap between inner / outer elevon
        return (SH_L if top and pz == 0 else base, 3)
    # spar line parallel to the leading edge, 4 px inboard
    if abs((hw - dist) - 4.5) < 0.5 and pz > 3:
        return lo
    # wing-fold / tank panel seams
    if pz in (8, 16) and dist > 3:
        return lo
    # root fairing next to the fuselage
    if dist < 3.5:
        return (lo, 2)
    return (base, 3)


def shahed_wings(img):
    for name, (u, v), w, d, zoff in WING_SLABS:
        f = box(u, v, w, 1, d)
        xoff = (PLAN_W - w) // 2
        for top_face, key in ((True, "top"), (False, "bottom")):
            x0, y0, _, _ = f[key]
            for z in range(d):
                for x in range(w):
                    pc(img, x0 + x, y0 + z, wing_plan_colour(x + xoff, z + zoff, top_face))
        # 1px tall edges
        x0, y0, _, _ = f["north"]
        for x in range(w):
            dist = abs(x + xoff + 0.5 - 17.0)
            put(img, x0 + x, y0, SH_L if dist <= le_half_width(zoff + d - 0.5) else SH_D, 2)
        x0, y0, _, _ = f["south"]
        rect(img, x0, y0, w, 1, SH_DD, 2)
        for key in ("east", "west"):
            x0, y0, dd, _ = f[key]
            rect(img, x0, y0, dd, 1, SH_D, 2)


def shahed_winglet(img):
    f = box(72, 0, 1, 8, 8)

    def fin(z, row):
        # z: 0 rear .. 7 front ; row 0 top .. 7 bottom.
        # swept leading edge: from bottom-front up to the top-rear
        limit = (7 - row) * 0.55             # fin front boundary measured from front
        fz = 7 - z                            # distance from the front edge
        if fz + 0.5 < limit:
            return (SH_DD, 2)                 # filler ahead of the sweep
        if fz + 0.5 - limit < 1.0:
            return SH_XL if row else SH_L     # leading edge
        if row == 0 or row == 7:
            return SH_D
        if z == 0:
            return SH_D                       # trailing edge
        if z in (2,) and 1 <= row <= 6:
            return SH_D                       # rudder hinge
        return (SH, 3)

    paint_along(img, f["east"], fin, True)
    paint_along(img, f["west"], fin, False)
    for key in ("top", "bottom"):
        paint_topdown(img, f[key], lambda x, z: SH_D)
    x0, y0, _, h = f["north"]
    for r in range(8):
        put(img, x0, y0 + r, SH_L if r > 3 else SH_D)
    x0, y0, _, h = f["south"]
    rect(img, x0, y0, 1, 8, SH_DD)


def shahed_prop(img):
    f = box(72, 18, 2, 2, 2)
    paint_topdown(img, f["top"], lambda x, z: ENG_L if (x + z) % 2 == 0 else ENG)
    paint_topdown(img, f["bottom"], lambda x, z: ENG_D)
    for key in ("east", "west"):
        x0, y0, _, _ = f[key]
        rect(img, x0, y0, 2, 2, ENG)
        put(img, x0, y0, ENG_L)
    x0, y0, _, _ = f["north"]
    rect(img, x0, y0, 2, 2, ENG_D)
    x0, y0, _, _ = f["south"]          # spinner cap facing backwards
    put(img, x0, y0, ENG_XL)
    put(img, x0 + 1, y0, ENG_L)
    put(img, x0, y0 + 1, ENG_L)
    put(img, x0 + 1, y0 + 1, ENG)
    # blades: dark composite, lighter tips, darker root near the hub
    for i in range(10):
        edge = i in (0, 9)
        near_hub = i in (4, 5)
        c = PROP_L if edge else (PROP_D if near_hub else PROP)
        put(img, 82, 18 + i, c)                       # blade_a north
        put(img, 83, 18 + i, PROP_D if not edge else PROP)  # blade_a south
        put(img, 86 + i, 18, c)                       # blade_b north
        put(img, 96 + i, 18, PROP_D if not edge else PROP)  # blade_b south
    for (x, y) in ((82, 18), (82, 27), (86, 18), (95, 18)):
        put(img, x, y, (120, 120, 116))               # worn tips


def make_shahed():
    seed(136)
    img = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    shahed_fuselage(img)
    shahed_nose(img)
    shahed_wings(img)
    shahed_winglet(img)
    shahed_prop(img)
    return img


# ----------------------------------------------------------------------------
# PVO turret
# ----------------------------------------------------------------------------
def pvo_base(img):
    f = box(0, 0, 22, 4, 22)

    def top(x, z):
        border = x in (0, 21) or z in (0, 21)
        if border:
            return OL_DD
        if x in (1, 20) or z in (1, 20):
            if (x + z) % 4 == 0:
                return OL_O           # rivet
            return (OL_L if (x == 1 or z == 1) else OL_D, 2)
        # tread-plate (diamond pattern) on the exposed walkway ring
        if 4 <= x <= 17 and 4 <= z <= 17:
            if x in (4, 17) or z in (4, 17):
                return OL_D           # turret ring
            return (OL, 2)
        if (x * 3 + z * 2) % 5 == 0:
            return OL_L
        return (OL, 3)

    paint_topdown(img, f["top"], top)
    # access hatch (rear right) and tie-down lugs
    x0, y0, _, _ = f["top"]
    for (hx, hz) in ((15, 1),):
        rect(img, x0 + hx, y0 + hz, 5, 3, OL_D)
        rect(img, x0 + hx + 1, y0 + hz, 3, 2, OL_L, 2)
        put(img, x0 + hx + 2, y0 + hz + 1, GM)
    for (lx, lz) in ((1, 10), (20, 10), (10, 20), (11, 20)):
        put(img, x0 + lx, y0 + lz, GM_L)
    paint_topdown(img, f["bottom"], lambda x, z: (OL_DD, 3) if (x + z) % 5 else OL_O)

    def side(z, row):
        if row == 0:
            return OL_L if z % 4 else OL_XL
        if row == 3:
            return OL_O
        if z % 5 == 2 and row == 1:
            return OL_DD              # rivet
        return (OL_D if row == 2 else OL, 3)

    for key in ("east", "west"):
        paint_along(img, f[key], side, key == "east")
    for key in ("north", "south"):
        x0, y0, w, h = f[key]
        for x in range(w):
            for r in range(4):
                pc(img, x0 + x, y0 + r, side(x, r))
    # tow hooks on the front skirt
    x0, y0, _, _ = f["north"]
    for hx in (3, 18):
        put(img, x0 + hx, y0 + 1, GM_L)
        put(img, x0 + hx, y0 + 2, GM_D)


def pvo_turret(img):
    f = box(0, 26, 14, 8, 14)

    def top(x, z):
        if x in (0, 13) or z in (0, 13):
            return OL_D
        if x in (1, 12) or z in (1, 12):
            return OL_L if (x == 1 or z == 12) else OL
        # commander cupola rear-left: ring 4x4
        if 2 <= x <= 5 and 2 <= z <= 5:
            if x in (2, 5) or z in (2, 5):
                if (x, z) in ((2, 2), (5, 2), (2, 5), (5, 5)):
                    return (OL, 2)
                return OL_DD
            return OL_L if (x, z) == (3, 4) else OL_D
        # engine deck vents at the rear-right
        if 8 <= x <= 11 and 2 <= z <= 5:
            return GM_D if z % 2 == 0 else OL_DD
        # mantlet bulge at the front
        if z >= 10 and 3 <= x <= 10:
            return OL_L if z == 10 else (OL, 2)
        return (OL, 3)

    paint_topdown(img, f["top"], top)
    paint_topdown(img, f["bottom"], lambda x, z: (OL_DD, 3))

    def side(z, row):
        if row == 0:
            return OL_XL if z not in (0, 13) else OL_L
        if row == 7:
            return OL_O
        if row == 1:
            return OL_L
        if row == 6:
            return OL_D
        if z in (0, 13):
            return OL_D
        # stowage box with rivets on the side (rear half)
        if 2 <= z <= 6 and 2 <= row <= 5:
            if row == 2 or row == 5 or z in (2, 6):
                return OL_DD
            return (OL_D, 2)
        return (OL, 3)

    paint_along(img, f["east"], side, True)
    paint_along(img, f["west"], side, False)
    # tactical number "12" on each side, front half
    for key in ("east", "west"):
        x0, y0, w, h = f[key]
        sx = x0 + 8 if key == "east" else x0 + 2
        one = [(1, 0), (0, 1), (1, 1), (1, 2), (1, 3)]
        two = [(0, 0), (1, 0), (2, 0), (2, 1), (1, 2), (0, 3), (1, 3), (2, 3)]
        for (dx, dy) in one:
            put(img, sx + dx - 1, y0 + 2 + dy, STENCIL)
        for (dx, dy) in two:
            put(img, sx + 2 + dx, y0 + 2 + dy, STENCIL)

    # front: mantlet plate with barrel ports at x 2..3 and 10..11 (rows 3..4)
    x0, y0, w, h = f["north"]
    for x in range(14):
        for r in range(8):
            pc(img, x0 + x, y0 + r, side(0 if x in (0, 13) else 7, r))
    rect(img, x0 + 1, y0 + 2, 12, 4, OL_D, 2)
    for x in range(1, 13):
        put(img, x0 + x, y0 + 2, OL_L)
        put(img, x0 + x, y0 + 5, OL_DD)
    for bx in (2, 10):
        rect(img, x0 + bx - 1, y0 + 2, 4, 4, GM)
        rect(img, x0 + bx, y0 + 3, 2, 2, GM_D)
        put(img, x0 + bx - 1, y0 + 2, GM_L)
    # sight / periscope window in the middle
    rect(img, x0 + 6, y0 + 3, 2, 1, LENS)
    put(img, x0 + 6, y0 + 3, GLINT)
    # back: hull with exhaust grille
    x0, y0, w, h = f["south"]
    for x in range(14):
        for r in range(8):
            pc(img, x0 + x, y0 + r, side(0 if x in (0, 13) else 7, r))
    for x in range(4, 10):
        for r in (3, 5):
            put(img, x0 + x, y0 + r, GM_D)
        put(img, x0 + x, y0 + 4, OL_DD)


def pvo_barrel(img):
    f = box(60, 26, 2, 2, 16)
    # long faces: z 0 rear .. 15 front. muzzle brake z 13..15, jacket z 0..4
    def long_fn(across):
        def fn(z, a):
            light = (a == 0)
            if z >= 13:
                if z == 14:
                    return HOLE if not light else GM_D   # brake slot
                return GM_L if light else GM
            if z <= 4:
                if z % 2 == 0:
                    return GM_D                          # cooling jacket rings
                return GM_XL if light else GM_L
            if z == 5:
                return GM_D
            return (GM_L if light else GM, 2)
        return fn

    paint_topdown(img, f["top"], lambda x, z: long_fn(0)(z, 0 if x == 0 else 1))
    paint_topdown(img, f["bottom"], lambda x, z: long_fn(0)(z, 1) if z != 14 else GM_D)
    paint_along(img, f["east"], lambda z, r: long_fn(0)(z, r), True)
    paint_along(img, f["west"], lambda z, r: long_fn(0)(z, r), False)
    x0, y0, _, _ = f["north"]
    rect(img, x0, y0, 2, 2, HOLE)
    put(img, x0, y0, GM_D)          # rim catches a little light
    x0, y0, _, _ = f["south"]
    rect(img, x0, y0, 2, 2, GM_D)
    put(img, x0, y0, GM)


def pvo_radar(img):
    f = box(96, 0, 8, 6, 1)
    x0, y0, _, _ = f["north"]
    # concave dish: light rim, darker towards the centre, feed horn in the middle
    for x in range(8):
        for y in range(6):
            dx = abs(x - 3.5)
            dy = abs(y - 2.5)
            r = max(dx / 4.0, dy / 3.0)
            if r > 0.85:
                c = DISH_D
            elif r > 0.55:
                c = DISH_L
            elif r > 0.3:
                c = DISH
            else:
                c = DISH_D
            put(img, x0 + x, y0 + y, c, 2)
    for (cx, cy) in ((0, 0), (7, 0), (0, 5), (7, 5)):
        put(img, x0 + cx, y0 + cy, OL_D)
    put(img, x0 + 3, y0 + 2, GM_D)
    put(img, x0 + 4, y0 + 3, GM_D)
    put(img, x0 + 4, y0 + 2, GM)
    put(img, x0 + 3, y0 + 3, GM_L)
    # back: olive with cross brace
    x0, y0, _, _ = f["south"]
    rect(img, x0, y0, 8, 6, OL, 3)
    outline_face(img, f["south"], OL_D)
    for x in range(1, 7):
        put(img, x0 + x, y0 + 2, OL_DD)
    for y in range(1, 5):
        put(img, x0 + 3, y0 + y, OL_DD)
        put(img, x0 + 4, y0 + y, OL_DD)
    for key in ("top", "east", "west"):
        x0, y0, w, h = f[key]
        rect(img, x0, y0, w, h, DISH_D)
    x0, y0, w, h = f["bottom"]
    rect(img, x0, y0, w, h, OL_D)
    # mast
    m = box(96, 8, 1, 6, 1)
    for key in ("east", "north", "west", "south"):
        x0, y0, w, h = m[key]
        for r in range(6):
            put(img, x0, y0 + r, GM_L if key in ("north", "east") and r % 3 else GM)
        put(img, x0, y0 + 5, GM_D)
    put(img, *m["top"][:2], GM_L)
    put(img, *m["bottom"][:2], GM_D)


def make_pvo():
    seed(57)
    img = Image.new("RGBA", (128, 64), (0, 0, 0, 0))
    pvo_base(img)
    pvo_turret(img)
    pvo_barrel(img)
    pvo_radar(img)
    return img


# ----------------------------------------------------------------------------
# Flak shell
# ----------------------------------------------------------------------------
def make_shell():
    seed(30)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    f = box(0, 0, 2, 2, 4)
    along = [SHL_W, SHL_Y, SHL_O, SHL_B]   # rear (tracer, white-hot) -> front (brass tip)
    along_d = [SHL_Y, SHL_O, SHL_B, SHL_BD]
    paint_topdown(img, f["top"], lambda x, z: along[z] if x == 0 else along_d[z] if z == 3 else along[z])
    paint_topdown(img, f["bottom"], lambda x, z: along_d[z])
    paint_along(img, f["east"], lambda z, r: along[z] if r == 0 else along_d[z], True)
    paint_along(img, f["west"], lambda z, r: along[z] if r == 0 else along_d[z], False)
    x0, y0, _, _ = f["north"]
    put(img, x0, y0, SHL_O)
    put(img, x0 + 1, y0, SHL_B)
    put(img, x0, y0 + 1, SHL_B)
    put(img, x0 + 1, y0 + 1, SHL_BD)
    x0, y0, _, _ = f["south"]
    rect(img, x0, y0, 2, 2, SHL_W)
    put(img, x0 + 1, y0 + 1, SHL_Y)
    return img


# ----------------------------------------------------------------------------
# Item icons 16x16
# ----------------------------------------------------------------------------
def draw_outline(img, colour):
    """Add a 1px outline around every opaque pixel (4-neighbourhood)."""
    w, h = img.size
    src = img.copy()
    for y in range(h):
        for x in range(w):
            if src.getpixel((x, y))[3]:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < w and 0 <= ny < h and src.getpixel((nx, ny))[3]:
                    put(img, x, y, colour)
                    break


def make_item_shahed():
    seed(1361)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    # top-down, nose up. Straight swept leading edge from just behind the nose
    # (y=3) out to the tips (y=11); straight trailing edge at y=12
    for y in range(4, 13):
        hw = min(7.0, 0.9 + (y - 4) * 0.8)
        for x in range(16):
            dist = abs(x + 0.5 - 8.0)
            if dist > hw:
                continue
            edge = hw - dist < 1.0 and y < 12
            c = SH_XL if edge else SH
            if y == 12:
                c = SH_D
            elif y == 9 and 2 < dist < hw - 1:
                c = SH_D        # spar / panel line
            put(img, x, y, c, 0 if edge else 3)
    # fuselage x 7..8 from the nose (y=1) to the engine (y=13)
    for y in range(1, 14):
        for x in (7, 8):
            c = SH_L if x == 7 else SH
            if y <= 3:
                c = WH_L if x == 7 else WH
            if y == 4:
                c = RED
            if y >= 12:
                c = ENG_L if x == 7 else ENG
            put(img, x, y, c, 2)
    put(img, 7, 0, WH)
    put(img, 8, 0, WH_D)
    # winglets at the tips, poking out behind the trailing edge
    for x in (1, 14):
        for y in (10, 11, 12):
            put(img, x, y, SH_DD if y < 12 else SH_D)
        put(img, x, 13, SH_DD)
    # pusher prop behind the engine
    for x in range(5, 11):
        put(img, x, 14, PROP if x not in (7, 8) else ENG_L)
    draw_outline(img, SH_O)
    return img


def make_item_pvo():
    seed(571)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    # base platform (3/4 view): top strip + front skirt
    for x in range(1, 15):
        put(img, x, 11, OL_L, 3)
        put(img, x, 12, OL, 3)
        put(img, x, 13, OL_D, 2)
        put(img, x, 14, OL_DD, 2)
    for x in range(2, 15, 3):
        put(img, x, 13, OL_DD)
    # turret body
    for y in range(6, 11):
        for x in range(4, 12):
            c = OL if y > 6 else OL_XL
            if y == 7:
                c = OL_L
            if x == 11 or y == 10:
                c = OL_D
            put(img, x, y, c, 3)
    # side shading (right face of the turret)
    for y in range(7, 11):
        put(img, 12, y, OL_DD)
    put(img, 12, 6, OL_D)
    # mantlet and twin barrels going up-right
    for x, y in ((9, 7), (10, 7), (9, 8), (10, 8)):
        put(img, x, y, GM)
    for i in range(5):
        for bx, by in ((10 + i, 6 - i), (11 + i, 7 - i)):
            if 0 <= bx < 16 and 0 <= by < 16:
                put(img, bx, by, GM_L if i < 4 else GM_D)
    for bx, by in ((10, 5), (11, 4), (12, 3), (13, 2), (14, 1)):
        put(img, bx, by, GM_XL if (bx + by) % 2 else GM_L)
    put(img, 14, 2, GM_D)
    put(img, 15, 2, HOLE)
    put(img, 15, 1, HOLE)
    # radar mast + dish at the rear left
    for y in range(3, 7):
        put(img, 5, y, GM)
    for (x, y) in ((3, 1), (4, 1), (5, 1), (6, 1), (2, 2), (3, 2), (6, 2), (7, 2), (3, 3), (6, 3)):
        put(img, x, y, DISH_L if y == 1 else DISH)
    put(img, 4, 2, DISH_D)
    put(img, 5, 2, DISH_D)
    put(img, 4, 3, DISH)
    put(img, 5, 3, GM_D)
    # stencil number on the turret side
    put(img, 6, 8, STENCIL)
    put(img, 6, 9, STENCIL)
    draw_outline(img, OL_O)
    return img


TEXTURES = (
    ("textures/entity/shahed.png", make_shahed),
    ("textures/entity/pvo.png", make_pvo),
    ("textures/entity/pvo_shell.png", make_shell),
    ("textures/item/shahed.png", make_item_shahed),
    ("textures/item/pvo.png", make_item_pvo),
)
