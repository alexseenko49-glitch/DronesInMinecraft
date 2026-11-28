"""Aviation / radar texture set for generate.py.

  textures/entity/autonomous_shahed.png (128x128) shahed.png layout, steel-blue palette swap
  textures/entity/palyanyk_2.png        (256x256) propeller attack plane "Palyanyk-2"
  textures/entity/palyanyk_bomb.png     (32x32)   its free-fall bomb
  textures/entity/palianytsia.png       (128x64)  cruise missile / missile-drone "Palianytsia"
  textures/entity/radar_screen.png      (128x64)  floor-standing radar monitor
  textures/block/radar_base.png, radar_dish.png, radar_mast.png (16x16)
  textures/item/{autonomous_shahed,linker_tablet,radar_screen,palyanyk_2,
                 palyanyk_bomb,palianytsia}.png (16x16)
  models/block/radar.json (+ blockstates/radar.json written by generate.py)

Box-UV convention (same as generate.py). Cuboid w(x) h(y) d(z) at (u,v):
  top (u+d,v) w x d, bottom (u+d+w,v) w x d,
  side row at v+d: east (u) d x h, north/front (u+d) w x h, west (u+d+w) d x h,
  south/back (u+2d+w) w x h.  Front of every model = -Z (north).

PALYANYK_2 UV SPEC (256x256)
  fuselage    8x8x96   (0,0)     208x104  camo top/sides, light-blue belly, yellow band
                                         near the tail, exhaust stubs + soot at the front
  nose        6x6x8    (0,104)   28x14    dark engine cowling, front = prop mount
  canopy      6x4x14   (32,104)  40x18    light-blue glass + frame, rear 3 px fairing
  wing        48x2x14  (0,124)   124x16   one slab for both halves; ailerons, dark tips,
                                         nav lights (east tip green, west tip red)
  stabilizer  20x1x8   (0,142)   56x9
  fin         1x12x10  (60,142)  22x22    yellow stripe + tactical number "02"
  prop_hub    2x2x2    (128,124) 8x4
  blade_a     1x14x0   (140,124) 2x14     north (140,124) 1x14, south (141,124) 1x14
  blade_b     14x1x0   (144,124) 28x1     north (144,124) 14x1, south (158,124) 14x1
  wheel       2x3x3    (128,142) 10x6
  gear_strut  1x4x1    (140,142) 4x5

PALYANYK_BOMB UV SPEC (32x32)
  body        3x3x6    (0,0)     18x9
  tail_fins   5x5x1    (0,10)    12x6

PALIANYTSIA UV SPEC (128x64)
  body        4x4x40   (0,0)     88x44
  nose        2x2x4    (0,44)    12x6
  wing        16x1x6   (0,52)    44x7
  fin         1x8x6    (92,0)    14x14
  tail_h      12x1x5   (92,16)   34x6
  nozzle      2x2x2    (92,24)   8x4      back face = orange glow

RADAR_SCREEN UV SPEC (128x64)
  frame       40x32x4  (0,0)     88x36    front (4,4) 40x32: 2 px bezel, screen interior
                                         36x28 at (6,6) (live radar overlay area)
  leg         4x8x4    (92,0)    16x12
  foot        16x2x8   (0,38)    48x10
Everything outside the listed areas is transparent.
"""
import math

from PIL import Image

import military as M
from military import box, paint_along, paint_topdown, put, rect, pc, outline_face, draw_outline


def seed(s):
    M.seed(s)


def rnd():
    return M._rng.random()


# ----------------------------------------------------------------------------
# Deterministic value noise (for camouflage blotches)
# ----------------------------------------------------------------------------
def _h(ix, iy, iz, s):
    n = (ix * 73856093) ^ (iy * 19349663) ^ (iz * 83492791) ^ (s * 2654435761)
    n &= 0xFFFFFFFF
    n = ((n >> 13) ^ n) * 1274126177 & 0xFFFFFFFF
    n = (n >> 16) ^ n
    return (n & 0xFFFF) / 65535.0


def noise3(x, y, z, cell, s):
    fx, fy, fz = x / cell, y / cell, z / cell
    ix, iy, iz = math.floor(fx), math.floor(fy), math.floor(fz)
    tx, ty, tz = fx - ix, fy - iy, fz - iz
    tx, ty, tz = [t * t * (3 - 2 * t) for t in (tx, ty, tz)]
    acc = 0.0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                wgt = (tx if dx else 1 - tx) * (ty if dy else 1 - ty) * (tz if dz else 1 - tz)
                acc += wgt * _h(ix + dx, iy + dy, iz + dz, s)
    return acc


def camo_level(x, y, z, s=7):
    """0 = base khaki, 1 = dark olive blotch, 2 = darkest core."""
    v = 0.7 * noise3(x, y, z, 7.0, s) + 0.3 * noise3(x, y, z, 3.0, s + 1)
    if v > 0.62:
        return 2
    if v > 0.53:
        return 1
    return 0


# ----------------------------------------------------------------------------
# 1. Autonomous Shahed: palette swap of military.make_shahed
# ----------------------------------------------------------------------------
BLUE_SWAP = {
    "SH_O": (34, 44, 60),
    "SH_DD": (56, 70, 90),
    "SH_D": (76, 94, 118),
    "SH": (96, 118, 146),
    "SH_L": (116, 140, 168),
    "SH_XL": (140, 164, 192),
    "WH_D": (36, 40, 46),
    "WH": (52, 57, 64),
    "WH_L": (72, 78, 86),
    "RED_D": (22, 112, 146),
    "RED": (46, 186, 222),
}
CYAN_L = (150, 240, 255)


def _swapped(fn):
    old = {k: getattr(M, k) for k in BLUE_SWAP}
    try:
        for k, v in BLUE_SWAP.items():
            setattr(M, k, v)
        return fn()
    finally:
        for k, v in old.items():
            setattr(M, k, v)


def make_autonomous_shahed():
    img = _swapped(M.make_shahed)
    # the wing underside filler is a literal colour in military.py: recolour it too
    w_, h_ = img.size
    for y in range(h_):
        for x in range(w_):
            r, g, b, al = img.getpixel((x, y))
            d = r - 76
            if al and -2 <= d <= 2 and g - 72 == d and b - 63 == d:
                img.putpixel((x, y), (50 + d, 62 + d, 80 + d, 255))
    # extra sensor kit: dorsal whip antenna + glowing sensor windows (layout unchanged)
    f = box(0, 0, 5, 5, M.FUS_LEN)
    x0, y0, _, _ = f["top"]
    for z in (12, 13, 14):                   # antenna base strip along the spine
        put(img, x0 + 2, y0 + z, BLUE_SWAP["SH_O"])
    put(img, x0 + 2, y0 + 15, (200, 210, 220))   # antenna tip cap
    x0, y0, _, _ = f["bottom"]
    put(img, x0 + 2, y0 + 20, BLUE_SWAP["RED"])  # ventral optical sensor
    put(img, x0 + 2, y0 + 21, CYAN_L)
    n = box(0, 36, 3, 3, 4)
    x0, y0, _, _ = n["north"]
    put(img, x0 + 1, y0 + 1, (20, 70, 96))        # seeker lens tinted blue
    put(img, x0 + 1, y0, CYAN_L)
    return img


def make_item_autonomous_shahed():
    img = _swapped(M.make_item_shahed)
    put(img, 8, 7, BLUE_SWAP["SH_O"])   # antenna on the spine
    put(img, 8, 8, (200, 210, 220))
    put(img, 7, 4, CYAN_L)              # cyan ring highlight
    return img


# ----------------------------------------------------------------------------
# 2. Palyanyk-2 attack plane
# ----------------------------------------------------------------------------
KH_O = (52, 54, 40)
KH_DD = (78, 80, 60)
KH_D = (100, 102, 78)
KH = (120, 122, 92)
KH_L = (138, 140, 108)
KH_XL = (158, 160, 126)
CM = (76, 84, 56)        # dark olive camo
CM_D = (60, 68, 44)
LB_D = (118, 142, 162)   # light-blue underside
LB = (146, 172, 192)
LB_L = (170, 194, 212)
GL_D = (72, 120, 158)    # canopy glass
GL = (112, 170, 206)
GL_L = (164, 212, 234)
GL_XL = (222, 244, 252)
FR = (54, 58, 46)        # canopy frame
CW_D = (32, 33, 31)      # engine cowling
CW = (50, 52, 48)
CW_L = (72, 74, 68)
CW_XL = (98, 100, 94)
SOOT = (44, 44, 40)
YEL_D = (186, 146, 28)
YEL = (232, 194, 44)
NUM = (226, 228, 214)
TYRE_D = (18, 18, 20)
TYRE = (32, 32, 35)
HUB = (128, 132, 136)
HUB_L = (168, 172, 176)
NAV_R = (220, 40, 36)
NAV_G = (60, 210, 80)

GLYPH = {
    "0": ["###", "#.#", "#.#", "#.#", "###"],
    "2": ["###", "..#", "###", "#..", "###"],
}


def camo_col(x, y, z, light=False, s=7):
    lv = camo_level(x, y, z, s)
    if lv == 2:
        return (CM_D, 2)
    if lv == 1:
        return (CM, 3)
    return (KH_L if light else KH, 3)


def text(img, x0, y0, s, c):
    for gi, ch in enumerate(s):
        for ry, line in enumerate(GLYPH[ch]):
            for rx, px in enumerate(line):
                if px == "#":
                    put(img, x0 + gi * 4 + rx, y0 + ry, c)


FL = 96          # fuselage length
F_SEAMS = (22, 44, 60, 78)
F_BAND = (14, 15, 16)     # yellow identification band near the tail
F_ANTIGLARE = 84          # z >= this: dark anti-glare panel on top
F_EXH = (86, 88, 90, 92)  # exhaust stubs


def pl_fuselage(img):
    f = box(0, 0, 8, 8, FL)

    def top(x, z):
        if z in F_BAND:
            return YEL if x not in (0, 7) else YEL_D
        if z <= 1:
            return (KH_D, 2)
        if z in F_SEAMS:
            return KH_DD if 0 < x < 7 else KH_O
        if x in (0, 7):
            c = camo_col(x, 0, z)
            return (KH_D if c[0] == KH else CM_D, 2)
        if z >= F_ANTIGLARE:
            return (CW if x in (1, 6) else CW_L, 2)
        if z == 30 and x == 4:
            return CW_D           # radio antenna base
        if z in (31, 32, 33) and x == 4:
            return KH_DD          # antenna wire
        return camo_col(x, 0, z, light=x in (3, 4))

    def bottom(x, z):
        if z in F_BAND:
            return YEL_D if x in (0, 7) else YEL
        if z in F_SEAMS or z <= 1:
            return LB_D
        if x in (0, 7):
            return (LB_D, 2)
        if 48 <= z <= 56 and 2 <= x <= 5:   # ventral oil cooler scoop
            if z == 56:
                return CW_D
            return CW if x in (2, 5) else CW_L
        if 66 <= z <= 72 and x in (3, 4):   # hardpoint
            return KH_DD
        if z >= 88:
            return (CW, 2)                  # engine bay underside
        return (LB if x not in (1, 6) else LB_D, 2)

    paint_topdown(img, f["top"], top)
    paint_topdown(img, f["bottom"], bottom)

    def side(east):
        def fn(z, row):
            xx = -1 if east else 9
            belly = 6 if (z // 7) % 3 else 5           # wavy camo / belly line
            if z in F_BAND:
                return YEL if row < 7 else YEL_D
            if z >= 84:
                # engine section: dark cowling with exhaust stubs and soot
                if row in (3, 4) and z in F_EXH:
                    return CW_D if row == 4 else (24, 22, 20)
                if row in (3, 4) and z in (85, 87, 89, 91, 93):
                    return SOOT
                if row == 0:
                    return CW_L
                if row == 7:
                    return CW_D
                return (CW, 2)
            if z in F_SEAMS:
                return KH_DD if row < belly else LB_D
            if row in (2, 3, 4, 5) and 70 <= z <= 83:
                # soot streaks trailing from the exhausts
                if row in (3, 4) and rnd() < (z - 66) / 22.0:
                    return (SOOT, 4)
            if row >= belly:
                return (LB_D if row == 7 else LB, 2)
            if row == belly - 1 and z % 3 == 0:
                return KH_D
            if z <= 1:
                return (KH_D, 2)
            if row == 0:
                lv = camo_level(xx, 0, z)
                return (KH_XL if lv == 0 else CM, 2)
            return camo_col(xx, row, z)
        return fn

    paint_along(img, f["east"], side(True), True)
    paint_along(img, f["west"], side(False), False)
    # access step + small "02" on the nose sides
    for key in ("east", "west"):
        x0, y0, w, h = f[key]
        sx = x0 + 72 if key == "east" else x0 + w - 72 - 7
        text(img, sx, y0 + 1, "02", NUM)
        step = x0 + 50 if key == "east" else x0 + w - 51
        put(img, step, y0 + 4, KH_O)

    # front 8x8 (the nose cowling sits on the centre 6x6)
    x0, y0, _, _ = f["north"]
    rect(img, x0, y0, 8, 8, CW_D, 2)
    rect(img, x0 + 1, y0 + 1, 6, 6, CW, 2)
    for i in range(1, 7):
        put(img, x0 + i, y0 + 1, CW_L)
    # back 8x8: tail cone end with a white tail light
    x0, y0, _, _ = f["south"]
    for x in range(8):
        for r in range(8):
            c = camo_col(x, r, -1) if r < 6 else (LB, 2)
            pc(img, x0 + x, y0 + r, c)
    outline_face(img, f["south"], KH_DD)
    rect(img, x0 + 3, y0 + 3, 2, 2, KH_D)
    put(img, x0 + 3, y0 + 3, (240, 240, 232))


def pl_nose(img):
    f = box(0, 104, 6, 6, 8)

    def long_face(z, a, edge):
        # z 0 rear .. 7 front; louvres near the rear, front ring lighter
        if z == 7:
            return CW_L
        if z == 0:
            return CW_D
        if z == 3:
            return CW_D           # cowling panel seam
        if z in (1, 2) and not edge and a % 2 == 1:
            return (20, 20, 20)   # cooling gills
        if edge:
            return (CW_D, 2)
        return (CW_L if a == 0 else CW, 2)

    paint_topdown(img, f["top"], lambda x, z: long_face(z, x, x in (0, 5)))
    paint_topdown(img, f["bottom"], lambda x, z: (CW_D, 2) if z != 6 or x not in (2, 3)
                  else (16, 16, 16))   # carburettor intake
    paint_along(img, f["east"], lambda z, r: long_face(z, r, r in (0, 5)), True)
    paint_along(img, f["west"], lambda z, r: long_face(z, r, r in (0, 5)), False)
    # front: prop mount (spinner back plate + intake slots)
    x0, y0, _, _ = f["north"]
    rect(img, x0, y0, 6, 6, CW, 2)
    outline_face(img, f["north"], CW_D)
    for (cx, cy) in ((0, 0), (5, 0), (0, 5), (5, 5)):
        put(img, x0 + cx, y0 + cy, (20, 20, 20))
    rect(img, x0 + 2, y0 + 2, 2, 2, CW_XL)
    put(img, x0 + 2, y0 + 2, HUB_L)
    put(img, x0 + 3, y0 + 3, CW_L)
    for (cx, cy) in ((1, 2), (1, 3), (4, 2), (4, 3)):
        put(img, x0 + cx, y0 + cy, (16, 16, 16))   # air intake slots
    x0, y0, _, _ = f["south"]
    rect(img, x0, y0, 6, 6, CW_D, 2)


def pl_canopy(img):
    f = box(32, 104, 6, 4, 14)
    FAIR = 3                  # z < FAIR: solid rear fairing
    FRAMES = (5, 9)           # cross frames
    FRONT = 13                # windscreen frame

    def glass(a, b):
        # diagonal glint streaks over a light-blue gradient
        if (a + b) % 7 == 0:
            return GL_XL
        if (a + b) % 7 == 1:
            return GL_L
        return (GL if b > 1 else GL_L, 2)

    def top(x, z):
        if z < FAIR:
            return camo_col(x + 1, -1, 64 + z)
        if z == FAIR or z in FRAMES or z == FRONT or x in (0, 5):
            return FR
        return glass(x, z)

    def side(z, row):
        if z < FAIR:
            return camo_col(0, row, 64 + z)
        if row == 3:
            return FR             # sill
        if z == FAIR or z in FRAMES or z == FRONT or row == 0:
            return FR
        return glass(z, row + 1)

    paint_topdown(img, f["top"], top)
    paint_topdown(img, f["bottom"], lambda x, z: (24, 26, 24))   # cockpit interior
    paint_along(img, f["east"], side, True)
    paint_along(img, f["west"], side, False)
    x0, y0, _, _ = f["north"]           # windscreen
    for x in range(6):
        for r in range(4):
            edge = x in (0, 5) or r in (0, 3)
            put(img, x0 + x, y0 + r, FR if edge else (GL_L if (x + r) % 3 == 0 else GL))
    put(img, x0 + 1, y0 + 1, GL_XL)
    x0, y0, _, _ = f["south"]           # fairing back
    for x in range(6):
        for r in range(4):
            pc(img, x0 + x, y0 + r, camo_col(x, r, 63))
    outline_face(img, f["south"], KH_DD)


def pl_wing(img):
    W, D = 48, 14
    f = box(0, 124, W, 2, D)
    C0, C1 = 20, 27            # centre section under the fuselage

    def panel(x, z, top_face):
        tip = x <= 2 or x >= W - 3
        inner = C0 <= x <= C1
        lo = KH_DD if top_face else LB_D
        if z == D - 1:
            if tip:
                return CM_D if top_face else LB_D
            return KH_XL if top_face else LB_L       # leading edge
        if tip:
            if x in (0, W - 1):
                return KH_O if top_face else LB_D
            return (CM_D if top_face else LB_D, 2)
        if inner:
            if x in (C0, C1):
                return lo
            return (KH_D if top_face else LB_D, 2)
        # control surfaces: hinge at z=3, aileron / flap split at x=11 / 36
        if z == 3:
            return lo
        if z < 3:
            if x in (11, W - 1 - 11):
                return lo
            if z == 0:
                return KH_D if top_face else LB_D
        if z == 9 and x % 2 == 0:
            return lo                                 # spar rivet line
        if x in (8, 15, W - 1 - 8, W - 1 - 15) and 3 < z < D - 1:
            return lo                                 # rib panel lines
        if top_face:
            return camo_col(x - 24, -1, 48 + z, s=9)
        return (LB, 2)

    for top_face, key in ((True, "top"), (False, "bottom")):
        paint_topdown(img, f[key], lambda x, z, t=top_face: panel(x, z, t))
    # fuel filler caps on top, bomb pylons + gun ports on the bottom
    x0, y0, _, _ = f["top"]
    for fx in (13, W - 1 - 13):
        put(img, x0 + fx, y0 + 7, KH_O)
    x0, y0, _, _ = f["bottom"]
    for px in (9, 10, W - 1 - 9, W - 1 - 10):
        for z in range(5, 10):
            put(img, x0 + px, y0 + z, KH_DD if z in (5, 9) else KH_D)
    put(img, x0 + 17, y0 + 11, (240, 236, 200))       # landing light
    # leading edge (north) 48x2: khaki / blue, cannon muzzles
    x0, y0, _, _ = f["north"]
    for x in range(W):
        tip = x <= 2 or x >= W - 3
        put(img, x0 + x, y0, CM_D if tip else KH_L, 2)
        put(img, x0 + x, y0 + 1, LB_D if tip else LB, 2)
    for gx in (16, W - 1 - 16):
        put(img, x0 + gx, y0, (14, 14, 14))
        put(img, x0 + gx, y0 + 1, (14, 14, 14))
    # trailing edge (south)
    x0, y0, _, _ = f["south"]
    for x in range(W):
        put(img, x0 + x, y0, KH_DD, 2)
        put(img, x0 + x, y0 + 1, LB_D, 2)
    # tips: east = right wing (green), west = left wing (red)
    for key, nav, front_right in (("east", NAV_G, True), ("west", NAV_R, False)):
        x0, y0, dd, _ = f[key]
        for c in range(dd):
            put(img, x0 + c, y0, CM_D, 2)
            put(img, x0 + c, y0 + 1, LB_D, 2)
        fc = x0 + dd - 1 if front_right else x0
        put(img, fc, y0, nav)
        put(img, fc + (-1 if front_right else 1), y0, nav)


def pl_stabilizer(img):
    W, D = 20, 8
    f = box(0, 142, W, 1, D)

    def panel(x, z, top_face):
        lo = KH_DD if top_face else LB_D
        tip = x in (0, W - 1)
        if tip:
            return KH_O if top_face else LB_D
        if 8 <= x <= 11:
            return (KH_D if top_face else LB_D, 2)    # under the fuselage / fin
        if z == D - 1:
            return KH_XL if top_face else LB_L
        if z == 2:
            return lo                                 # elevator hinge
        if z < 2 and x in (4, W - 1 - 4):
            return lo                                 # trim tab
        if top_face:
            return camo_col(x - 10, -2, z, s=11)
        return (LB, 2)

    for top_face, key in ((True, "top"), (False, "bottom")):
        paint_topdown(img, f[key], lambda x, z, t=top_face: panel(x, z, t))
    x0, y0, _, _ = f["north"]
    for x in range(W):
        put(img, x0 + x, y0, KH_L if 0 < x < W - 1 else KH_D, 2)
    x0, y0, _, _ = f["south"]
    rect(img, x0, y0, W, 1, KH_DD, 2)
    for key in ("east", "west"):
        x0, y0, dd, _ = f[key]
        rect(img, x0, y0, dd, 1, KH_D, 2)


def pl_fin(img):
    f = box(60, 142, 1, 12, 10)

    def fin(z, row):
        # z 0 rear .. 9 front, row 0 top .. 11 bottom
        if row in (2, 3):
            return YEL if row == 2 else YEL_D if z in (0, 9) else YEL
        if row == 0:
            return KH_D
        if z == 9:
            return KH_L                               # leading edge
        if z == 2:
            return KH_DD                              # rudder hinge
        if z == 0:
            return KH_D
        if row == 11:
            return KH_DD
        return camo_col(0, row, z, s=13)

    paint_along(img, f["east"], fin, True)
    paint_along(img, f["west"], fin, False)
    # tactical number "02" (two 3x5 glyphs) between the stripe and the root
    for key in ("east", "west"):
        x0, y0, w, h = f[key]
        sx = x0 + 3 if key == "east" else x0
        rect(img, sx - (0 if key == "east" else 0), y0 + 5, 7, 5, KH_D)
        text(img, sx, y0 + 5, "02", NUM)
    for key in ("top", "bottom"):
        paint_topdown(img, f[key], lambda x, z: KH_D if z else KH_DD)
    x0, y0, _, _ = f["north"]
    for r in range(12):
        put(img, x0, y0 + r, YEL if r in (2, 3) else KH_L)
    x0, y0, _, _ = f["south"]
    for r in range(12):
        put(img, x0, y0 + r, YEL_D if r in (2, 3) else KH_DD)
    put(img, x0, y0 + 1, (240, 240, 232))             # rudder tail light


def pl_prop(img):
    f = box(128, 124, 2, 2, 2)
    paint_topdown(img, f["top"], lambda x, z: HUB_L if (x + z) % 2 == 0 else HUB)
    paint_topdown(img, f["bottom"], lambda x, z: CW_L)
    for key in ("east", "west"):
        x0, y0, _, _ = f[key]
        rect(img, x0, y0, 2, 2, HUB)
        put(img, x0, y0, HUB_L)
        put(img, x0 + 1, y0 + 1, CW_XL)
    x0, y0, _, _ = f["north"]          # spinner tip
    put(img, x0, y0, (210, 212, 214))
    put(img, x0 + 1, y0, HUB_L)
    put(img, x0, y0 + 1, HUB_L)
    put(img, x0 + 1, y0 + 1, HUB)
    x0, y0, _, _ = f["south"]
    rect(img, x0, y0, 2, 2, CW)
    # blades: black with yellow warning tips
    for i in range(14):
        tip = i in (0, 1, 12, 13)
        root = i in (6, 7)
        c_front = YEL if tip else ((14, 14, 16) if root else (34, 34, 37))
        c_back = YEL_D if tip else (22, 22, 24)
        put(img, 140, 124 + i, c_front)
        put(img, 141, 124 + i, c_back)
        put(img, 144 + i, 124, c_front)
        put(img, 158 + i, 124, c_back)
    for i in (2, 11):                  # worn edge
        put(img, 140, 124 + i, (52, 52, 56))
        put(img, 144 + i, 124, (52, 52, 56))


def pl_wheel(img):
    f = box(128, 142, 2, 3, 3)
    for key in ("top", "bottom"):
        paint_topdown(img, f[key], lambda x, z: TYRE if (z + x) % 2 else TYRE_D)
    for key in ("north", "south"):
        x0, y0, w, h = f[key]
        for x in range(w):
            for r in range(h):
                put(img, x0 + x, y0 + r, TYRE if (r + x) % 2 else TYRE_D)
    for key in ("east", "west"):      # wheel discs
        x0, y0, _, _ = f[key]
        rect(img, x0, y0, 3, 3, TYRE)
        for (cx, cy) in ((0, 0), (2, 0), (0, 2), (2, 2)):
            put(img, x0 + cx, y0 + cy, TYRE_D)
        put(img, x0 + 1, y0 + 1, HUB_L)
        put(img, x0 + 1, y0, (46, 46, 50))
    s = box(140, 142, 1, 4, 1)
    for key in ("east", "north", "west", "south"):
        x0, y0, _, _ = s[key]
        for r in range(4):
            c = HUB_L if r == 1 else (CW_XL if r == 0 else HUB)
            if key in ("west", "south"):
                c = HUB if r != 1 else CW_XL
            put(img, x0, y0 + r, c)
        put(img, x0, y0 + 3, CW_L)
    put(img, *s["top"][:2], HUB)
    put(img, *s["bottom"][:2], CW_L)


def make_palyanyk():
    seed(202)
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    pl_fuselage(img)
    pl_nose(img)
    pl_canopy(img)
    pl_wing(img)
    pl_stabilizer(img)
    pl_fin(img)
    pl_prop(img)
    pl_wheel(img)
    return img


# ----------------------------------------------------------------------------
# 3. Palyanyk bomb
# ----------------------------------------------------------------------------
BM_O = (34, 38, 24)
BM_D = (54, 60, 38)
BM = (72, 80, 50)
BM_L = (92, 102, 64)
BM_XL = (112, 122, 80)


def make_bomb():
    seed(203)
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    f = box(0, 0, 3, 3, 6)

    def long_fn(z, a):
        # z 0 rear .. 5 front; a: 0 lit edge, 1 middle, 2 shaded edge
        if z == 3:
            return YEL if a < 2 else YEL_D       # fuze band
        if z == 5:
            return BM_L if a == 1 else BM        # rounded nose
        if z == 0:
            return BM_D
        return ([BM_XL, BM_L, BM_D][a], 2)

    paint_topdown(img, f["top"], lambda x, z: long_fn(z, [0, 1, 2][x] if x != 1 else 1))
    paint_topdown(img, f["bottom"], lambda x, z: long_fn(z, 2))
    paint_along(img, f["east"], lambda z, r: long_fn(z, r), True)
    paint_along(img, f["west"], lambda z, r: long_fn(z, r), False)
    x0, y0, _, _ = f["north"]                    # nose cap
    rect(img, x0, y0, 3, 3, BM_D)
    put(img, x0 + 1, y0 + 1, BM_XL)
    put(img, x0 + 1, y0, BM_L)
    put(img, x0, y0 + 1, BM_L)
    put(img, x0 + 2, y0 + 1, BM)
    put(img, x0 + 1, y0 + 2, BM)
    put(img, x0 + 2, y0 + 2, BM_O)
    x0, y0, _, _ = f["south"]
    rect(img, x0, y0, 3, 3, BM_D)
    put(img, x0 + 1, y0 + 1, BM_O)
    # tail fins 5x5x1: box-fin seen from front/back = cross of fins inside a ring
    t = box(0, 10, 5, 5, 1)
    for key in ("north", "south"):
        x0, y0, _, _ = t[key]
        for x in range(5):
            for y in range(5):
                ring = x in (0, 4) or y in (0, 4)
                cross = x == 2 or y == 2
                if ring:
                    c = BM_L if (y == 0 or x == 0) else BM_D
                elif cross:
                    c = BM if key == "north" else BM_D
                else:
                    c = BM_O
                put(img, x0 + x, y0 + y, c)
        put(img, x0 + 2, y0 + 2, YEL_D if key == "north" else BM_O)
    for key in ("top", "bottom", "east", "west"):
        x0, y0, w, h = t[key]
        rect(img, x0, y0, w, h, BM_L if key == "top" else BM_D)
    return img


# ----------------------------------------------------------------------------
# 4. Palianytsia missile
# ----------------------------------------------------------------------------
MS_O = (16, 17, 19)
MS_D = (30, 32, 35)
MS = (52, 55, 60)
MS_L = (70, 74, 80)
MS_XL = (96, 100, 106)
WARN_W = (232, 232, 222)
WARN_Y = (236, 196, 40)
GLOW_W = (255, 246, 196)
GLOW_Y = (255, 206, 80)
GLOW_O = (255, 150, 30)
GLOW_R = (214, 84, 20)
HEAT_D = (70, 52, 44)
HEAT = (106, 80, 62)
HEAT_L = (140, 112, 88)


def make_palianytsia():
    seed(204)
    img = Image.new("RGBA", (128, 64), (0, 0, 0, 0))
    L = 40
    f = box(0, 0, 4, 4, L)
    SEAMS = (8, 18, 27)
    BAND_Y, BAND_W = (33, 35), (34,)

    def long_fn(z, a, belly=False):
        # a: 0 lit .. 3 shaded
        if z in BAND_W:
            return WARN_W if a < 3 else (196, 196, 186)
        if z in BAND_Y:
            return WARN_Y if a < 3 else YEL_D
        if z in SEAMS:
            return MS_O
        if z <= 1:
            return HEAT_D if a < 2 else MS_O        # heat-stained tail
        if z == 2:
            return (HEAT_D, 2)
        if z >= 38:
            return MS_D
        return ([MS_L, MS, MS, MS_D][a], 2)

    def top(x, z):
        c = long_fn(z, 0 if x in (1, 2) else 1)
        if z in (12, 13) and x in (1, 2):
            return MS_O                              # dorsal access hatch
        if z == 24 and x == 1:
            return MS_XL                             # GPS patch antenna
        return c

    def bottom(x, z):
        if 4 <= z <= 12 and x in (1, 2):             # ventral jet intake
            if z == 12:
                return MS_XL
            return (8, 8, 9) if z > 5 else MS_O
        return long_fn(z, 3)

    paint_topdown(img, f["top"], top)
    paint_topdown(img, f["bottom"], bottom)

    def side(z, row):
        c = long_fn(z, row)
        if row == 1 and 20 <= z <= 26 and z % 2 == 0 and z not in SEAMS:
            return (120, 122, 118)                   # stencil dashes
        return c

    paint_along(img, f["east"], side, True)
    paint_along(img, f["west"], side, False)
    x0, y0, _, _ = f["north"]
    rect(img, x0, y0, 4, 4, MS_D)
    rect(img, x0 + 1, y0 + 1, 2, 2, MS)
    x0, y0, _, _ = f["south"]                        # engine exhaust end
    rect(img, x0, y0, 4, 4, HEAT_D)
    outline_face(img, f["south"], MS_O)
    rect(img, x0 + 1, y0 + 1, 2, 2, (20, 14, 12))

    # nose 2x2x4: seeker head
    n = box(0, 44, 2, 2, 4)
    shades = [MS, MS, MS_D, MS_O]                    # rear -> front
    paint_topdown(img, n["top"], lambda x, z: MS_L if (x == 0 and z < 3) else shades[z])
    paint_topdown(img, n["bottom"], lambda x, z: shades[z] if z else MS_D)
    paint_along(img, n["east"], lambda z, r: shades[z] if r else (MS_L if z < 3 else MS_D), True)
    paint_along(img, n["west"], lambda z, r: shades[z] if r else (MS_L if z < 3 else MS_D), False)
    x0, y0, _, _ = n["north"]
    put(img, x0, y0, (130, 190, 220))                # seeker glint
    put(img, x0 + 1, y0, (24, 40, 56))
    put(img, x0, y0 + 1, (24, 40, 56))
    put(img, x0 + 1, y0 + 1, (8, 10, 14))
    x0, y0, _, _ = n["south"]
    rect(img, x0, y0, 2, 2, MS)

    def flat(u, v, w, d, hinge, warn_tip=False):
        g = box(u, v, w, 1, d)

        def tf(x, z, top_face):
            if x in (0, w - 1):
                return MS_O if top_face else MS_D
            if warn_tip and x in (1, w - 2):
                return WARN_Y if top_face else YEL_D
            if z == d - 1:
                return MS_XL if top_face else MS
            if z == hinge:
                return MS_O
            if abs(x - (w - 1) / 2.0) < 1.6:
                return MS_D                           # root under the body
            return ((MS_L if top_face else MS_D), 2)

        paint_topdown(img, g["top"], lambda x, z: tf(x, z, True))
        paint_topdown(img, g["bottom"], lambda x, z: tf(x, z, False))
        x0, y0, _, _ = g["north"]
        for x in range(w):
            put(img, x0 + x, y0, MS_XL if 0 < x < w - 1 else MS_D)
        x0, y0, _, _ = g["south"]
        rect(img, x0, y0, w, 1, MS_O)
        for key in ("east", "west"):
            x0, y0, dd, _ = g[key]
            rect(img, x0, y0, dd, 1, MS_D)

    flat(0, 52, 16, 6, 1, warn_tip=True)              # wing
    flat(92, 16, 12, 5, 1)                            # tail_h

    # vertical fin 1x8x6
    fb = box(92, 0, 1, 8, 6)

    def fin(z, row):
        if row == 0:
            return MS_D
        if row == 2:
            return WARN_W                             # white stripe
        if z == 5:
            return MS_XL
        if z == 1:
            return MS_O                               # rudder hinge
        if row == 7:
            return MS_O
        return (MS_L if row < 4 else MS, 2)

    paint_along(img, fb["east"], fin, True)
    paint_along(img, fb["west"], fin, False)
    for key in ("top", "bottom"):
        paint_topdown(img, fb[key], lambda x, z: MS_D)
    x0, y0, _, _ = fb["north"]
    for r in range(8):
        put(img, x0, y0 + r, WARN_W if r == 2 else MS_XL)
    x0, y0, _, _ = fb["south"]
    for r in range(8):
        put(img, x0, y0 + r, MS_O)

    # nozzle 2x2x2: heat-tinted metal, glowing back face
    z_ = box(92, 24, 2, 2, 2)
    paint_topdown(img, z_["top"], lambda x, z: HEAT_L if z else HEAT)
    paint_topdown(img, z_["bottom"], lambda x, z: HEAT_D)
    for key in ("east", "west"):
        paint_along(img, z_[key], lambda z, r: (HEAT_L if r == 0 else HEAT) if z else GLOW_R,
                    key == "east")
    x0, y0, _, _ = z_["north"]
    rect(img, x0, y0, 2, 2, HEAT_D)
    x0, y0, _, _ = z_["south"]
    put(img, x0, y0, GLOW_W)
    put(img, x0 + 1, y0, GLOW_Y)
    put(img, x0, y0 + 1, GLOW_Y)
    put(img, x0 + 1, y0 + 1, GLOW_O)
    return img


# ----------------------------------------------------------------------------
# 5. Radar screen (floor-standing monitor)
# ----------------------------------------------------------------------------
PL_O = (18, 19, 21)
PL_D = (34, 36, 39)
PL = (48, 50, 54)
PL_L = (64, 67, 72)
PL_XL = (86, 90, 96)
SCR_BG = (6, 18, 10)
SCR_GRID = (14, 40, 22)
SCR_DIM = (4, 12, 7)
LED_G = (60, 255, 90)
LED_GD = (20, 120, 40)


def make_radar_screen():
    seed(205)
    img = Image.new("RGBA", (128, 64), (0, 0, 0, 0))
    f = box(0, 0, 40, 32, 4)
    # front: 2 px bezel + 36x28 screen
    x0, y0, w, h = f["north"]
    for x in range(w):
        for y in range(h):
            if x < 2 or y < 2 or x >= w - 2 or y >= h - 2:
                outer = x in (0, w - 1) or y in (0, h - 1)
                c = PL_D if outer else PL
                if not outer and y == 1:
                    c = PL_L
                put(img, x0 + x, y0 + y, c, 0 if outer else 2)
    sx, sy = x0 + 2, y0 + 2
    for x in range(36):
        for y in range(28):
            corner = min(x, 35 - x) + min(y, 27 - y)
            if corner < 2:
                c = SCR_DIM
            elif (x - 1) % 6 == 0 or (y - 1) % 6 == 0:
                c = SCR_GRID
            else:
                c = SCR_BG
            put(img, sx + x, sy + y, c, 1)
    # inner shadow lip at the top/left of the screen
    for x in range(36):
        put(img, sx + x, sy, SCR_DIM)
    for y in range(28):
        put(img, sx, sy + y, SCR_DIM)
    # power LED + brand dots on the lower bezel
    put(img, x0 + w - 4, y0 + h - 2, LED_G)
    put(img, x0 + w - 5, y0 + h - 2, LED_GD)
    for bx in range(18, 22):
        put(img, x0 + bx, y0 + h - 2, PL_XL if bx % 2 == 0 else PL_L)
    # top / bottom 40x4: vents on top
    x0, y0, w, d = f["top"]
    for x in range(w):
        for z in range(d):
            c = (PL_L if z == d - 1 else PL, 2)
            if 6 <= x < 34 and z in (1, 2) and x % 2 == 0:
                c = PL_O
            pc(img, x0 + x, y0 + z, c)
    x0, y0, w, d = f["bottom"]
    rect(img, x0, y0, w, d, PL_D, 2)
    # sides 4x32
    for key in ("east", "west"):
        def sfn(z, r):
            if r in (0, 31):
                return PL_D
            if z == 3:
                return PL_L          # front edge catches light
            if 12 <= r <= 19 and z == 1 and r % 2 == 0:
                return PL_O          # side vents
            return (PL, 2)
        paint_along(img, f[key], sfn, key == "east")
    # back 40x32: vent grille, sticker, cable port
    x0, y0, w, h = f["south"]
    for x in range(w):
        for y in range(h):
            c = (PL_D if x in (0, w - 1) or y in (0, h - 1) else PL, 2)
            if 8 <= x < 32 and 4 <= y < 14 and y % 2 == 0:
                c = PL_O
            pc(img, x0 + x, y0 + y, c)
    rect(img, x0 + 15, y0 + 18, 10, 6, (168, 170, 160))       # label
    for lx in range(16, 24, 2):
        put(img, x0 + lx, y0 + 20, (90, 92, 88))
        put(img, x0 + lx + 1, y0 + 22, (90, 92, 88))
    rect(img, x0 + 18, y0 + 27, 4, 2, PL_O)                    # cable port
    put(img, x0 + 18, y0 + 27, (40, 90, 50))

    # leg 4x8x4 (VESA neck)
    lg = box(92, 0, 4, 8, 4)
    for key in ("top", "bottom"):
        x0, y0, w, h = lg[key]
        rect(img, x0, y0, w, h, PL_D)
    for key in ("east", "north", "west", "south"):
        x0, y0, w, h = lg[key]
        for x in range(w):
            for r in range(8):
                c = PL_L if x == 0 else (PL_D if x == w - 1 else PL)
                if r in (0, 7):
                    c = PL_D
                put(img, x0 + x, y0 + r, c, 2)
    # foot 16x2x8
    ft = box(0, 38, 16, 2, 8)
    x0, y0, w, d = ft["top"]
    for x in range(w):
        for z in range(d):
            edge = x in (0, w - 1) or z in (0, d - 1)
            c = PL_L if edge else PL
            if 6 <= x <= 9 and 2 <= z <= 5:
                c = PL_D             # where the leg stands
            put(img, x0 + x, y0 + z, c, 0 if edge else 2)
    x0, y0, w, d = ft["bottom"]
    rect(img, x0, y0, w, d, PL_O, 2)
    for key in ("east", "north", "west", "south"):
        x0, y0, w, h = ft[key]
        for x in range(w):
            put(img, x0 + x, y0, PL_L, 2)
            put(img, x0 + x, y0 + 1, PL_D, 2)
    return img


# ----------------------------------------------------------------------------
# 6. Radar block textures (16x16)
# ----------------------------------------------------------------------------
def make_radar_base():
    """Olive armoured plate. The model's top face uses uv [1,1,15,15]; the
    3 px tall sides use the rim band uv [1,13,15,16]."""
    seed(206)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            band = min(x, y, 15 - x, 15 - y)
            if band == 0:
                c = M.OL_O
            elif band == 1:
                c = M.OL_L if (x == 1 or y == 1) else M.OL_D
            elif band == 2:
                c = M.OL_DD if (x + y) % 3 == 0 else M.OL_D
            else:
                c = M.OL if (x * 3 + y * 2) % 5 else M.OL_L   # tread plate
            put(img, x, y, c, 3)
    # side band rows 13..15 (seen on the 3 px sides): bright top edge, rivets, dark foot
    for x in range(1, 15):
        put(img, x, 13, M.OL_XL, 2)
        put(img, x, 14, M.OL_O if x % 4 == 2 else M.OL, 2)
        put(img, x, 15, M.OL_DD, 2)
    for (x, y) in ((3, 3), (12, 3), (3, 12), (12, 12)):
        put(img, x, y, M.GM_L)                                  # bolts
        put(img, x + 1, y, M.OL_O)
    return img


def make_radar_mast():
    """Gun-metal: vertical strut + equipment cabinet panels."""
    seed(207)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            c = M.GM
            if x % 4 == 0:
                c = M.GM_L
            elif x % 4 == 3:
                c = M.GM_D
            if y % 8 == 7:
                c = M.GM_D
            put(img, x, y, c, 2)
    # cabinet vent slits + a green status lamp (used on the cabinet's front, uv [0,0,4,3])
    for x in (1, 2):
        put(img, x, 1, M.HOLE)
    put(img, 3, 1, (60, 230, 80))
    return img


def make_radar_dish():
    """Concave dish: radial shading over the 16x16 square. Corners outside the dish
    circle hold the warning lamp (14..15, 0..1) and the feed horn colour (0..1, 14..15)."""
    seed(208)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5) / 7.5
            if r > 1.0:
                c = M.DISH_D
            elif r > 0.82:
                c = M.DISH_L
            elif r > 0.6:
                c = M.DISH
            elif r > 0.35:
                c = (136, 140, 130)
            else:
                c = (122, 126, 118)
            if 0.3 < r < 0.95 and (x == 7 or y == 7):
                c = M.DISH_D            # radial ribs
            put(img, x, y, c, 2)
    for (x, y) in ((14, 0), (15, 0), (14, 1), (15, 1)):
        put(img, x, y, (230, 40, 34))
    put(img, 14, 0, (255, 140, 120))
    for (x, y) in ((0, 14), (1, 14), (0, 15), (1, 15)):
        put(img, x, y, M.GM_D)
    put(img, 0, 14, M.GM_L)
    return img


def _r(frm, to, faces, rot=None, name=None):
    e = {"from": list(frm), "to": list(to), "faces": faces}
    if name:
        e = {"name": name, **e}
    if rot:
        e["rotation"] = rot
    return e


def _all(tex, uvs, cull=None):
    out = {}
    for k, uv in uvs.items():
        out[k] = {"uv": uv, "texture": tex}
        if cull and k in cull:
            out[k]["cullface"] = k
    return out


def make_radar_model():
    BASE, MAST, DISH = "#base", "#mast", "#dish"
    els = []
    # base plate 14x3x14
    side = [1, 13, 15, 16]
    els.append(_r([1, 0, 1], [15, 3, 15], {
        "down": {"uv": [1, 1, 15, 15], "texture": BASE, "cullface": "down"},
        "up": {"uv": [1, 1, 15, 15], "texture": BASE},
        "north": {"uv": side, "texture": BASE},
        "south": {"uv": side, "texture": BASE},
        "west": {"uv": side, "texture": BASE},
        "east": {"uv": side, "texture": BASE},
    }, name="base"))
    # equipment cabinet on the rear-right corner of the plate
    els.append(_r([10, 3, 11], [14, 6, 14], _all(MAST, {
        "north": [0, 0, 4, 3], "south": [4, 0, 8, 3], "east": [8, 0, 11, 3],
        "west": [8, 0, 11, 3], "up": [0, 4, 4, 7], "down": [0, 4, 4, 7]}), name="cabinet"))
    # turntable + mast
    els.append(_r([5, 3, 5], [11, 4, 11], _all(MAST, {
        "north": [5, 7, 11, 8], "south": [5, 7, 11, 8], "east": [5, 7, 11, 8],
        "west": [5, 7, 11, 8], "up": [5, 5, 11, 11], "down": [5, 5, 11, 11]}), name="turntable"))
    els.append(_r([7, 4, 8], [9, 10, 10], _all(MAST, {
        "north": [7, 0, 9, 6], "south": [7, 0, 9, 6], "east": [8, 0, 10, 6],
        "west": [8, 0, 10, 6], "up": [7, 8, 9, 10], "down": [7, 8, 9, 10]}), name="mast"))
    # dish group: all share one x-rotation (tilted skywards), facing north (-Z)
    rot = {"angle": 22.5, "axis": "x", "origin": [8, 10, 8.5]}
    back = [5, 9, 11, 15]
    els.append(_r([4, 6, 8], [12, 14, 9], {
        "north": {"uv": [4, 4, 12, 12], "texture": DISH},
        "south": {"uv": back, "texture": MAST},
    }, rot, "dish_centre"))
    for nm, frm, to, uv in (("dish_left", [3, 6, 7], [4, 14, 9], [3, 4, 4, 12]),
                            ("dish_right", [12, 6, 7], [13, 14, 9], [12, 4, 13, 12])):
        els.append(_r(frm, to, {
            "north": {"uv": uv, "texture": DISH},
            "south": {"uv": [4, 0, 5, 8], "texture": MAST},
            "east": {"uv": [6, 4, 8, 12], "texture": DISH},
            "west": {"uv": [6, 4, 8, 12], "texture": DISH},
            "up": {"uv": [0, 6, 1, 8], "texture": DISH},
            "down": {"uv": [0, 6, 1, 8], "texture": DISH},
        }, rot, nm))
    for nm, frm, to, uv in (("dish_top", [3, 14, 7], [13, 15, 9], [3, 3, 13, 4]),
                            ("dish_bottom", [3, 5, 7], [13, 6, 9], [3, 12, 13, 13])):
        els.append(_r(frm, to, {
            "north": {"uv": uv, "texture": DISH},
            "south": {"uv": [3, 8, 13, 9], "texture": MAST},
            "up": {"uv": [3, 6, 13, 8], "texture": DISH},
            "down": {"uv": [3, 6, 13, 8], "texture": DISH},
            "east": {"uv": [6, 1, 8, 2], "texture": DISH},
            "west": {"uv": [6, 1, 8, 2], "texture": DISH},
        }, rot, nm))
    # back hub joining the dish to the mast
    els.append(_r([6.5, 8.5, 9], [9.5, 11.5, 10], _all(MAST, {
        "north": [6, 0, 9, 3], "south": [6, 0, 9, 3], "east": [6, 0, 7, 3],
        "west": [6, 0, 7, 3], "up": [6, 0, 9, 1], "down": [6, 0, 9, 1]}), rot, "dish_hub"))
    # feed horn rod + receiver in front of the dish
    els.append(_r([7.5, 9.5, 4], [8.5, 10.5, 8], _all(DISH, {
        "north": [0, 14, 1, 15], "south": [0, 14, 1, 15], "east": [0, 14, 2, 15],
        "west": [0, 14, 2, 15], "up": [0, 14, 1, 16], "down": [0, 14, 1, 16]}), rot, "feed_rod"))
    els.append(_r([7, 9, 3], [9, 11, 4], _all(DISH, {
        "north": [0, 14, 2, 16], "south": [0, 14, 2, 16], "east": [0, 14, 1, 16],
        "west": [0, 14, 1, 16], "up": [0, 14, 2, 15], "down": [0, 14, 2, 15]}), rot, "feed_horn"))
    # red obstruction lamp on top of the dish rim
    els.append(_r([7.5, 15, 7.5], [8.5, 16, 8.5], _all(DISH, {
        k: [14, 0, 15, 1] for k in ("north", "south", "east", "west", "up", "down")}),
        rot, "lamp"))
    return {
        "credit": "Generated by tools/textures/aviation.py",
        "parent": "minecraft:block/block",
        "ambientocclusion": False,
        "textures": {
            "base": "dronesinminecraft:block/radar_base",
            "mast": "dronesinminecraft:block/radar_mast",
            "dish": "dronesinminecraft:block/radar_dish",
            "particle": "dronesinminecraft:block/radar_base",
        },
        "elements": els,
    }


def make_radar_blockstate():
    ys = {"north": 0, "east": 90, "south": 180, "west": 270}
    v = {}
    for k, y in ys.items():
        m = {"model": "dronesinminecraft:block/radar"}
        if y:
            m["y"] = y
        v["facing=%s" % k] = m
    return {"variants": v}


# ----------------------------------------------------------------------------
# 7. Item icons
# ----------------------------------------------------------------------------
def _seg_dist(px, py, ax, ay, bx, by):
    dx, dy = bx - ax, by - ay
    t = max(0.0, min(1.0, ((px - ax) * dx + (py - ay) * dy) / float(dx * dx + dy * dy)))
    return math.hypot(px - (ax + t * dx), py - (ay + t * dy)), t


def make_item_palyanyk():
    seed(2021)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    # top-down, nose up: wing y 5..7, tailplane y 12..13, fuselage x 7..8
    for x in range(0, 16):
        for y in (5, 6, 7):
            tip = x in (0, 15)
            c = KH_XL if y == 5 else (KH if y == 6 else KH_D)
            if tip:
                c = CM_D
            if y == 6 and x in (3, 4, 11, 12):
                c = CM                               # camo blotches
            put(img, x, y, c, 2)
    for x in range(4, 12):
        for y in (12, 13):
            put(img, x, y, KH_L if y == 12 else KH_D, 2)
    for y in range(2, 15):
        for x in (7, 8):
            c = KH_L if x == 7 else KH
            if y in (9, 10) and x == 8:
                c = CM
            if y <= 3:
                c = CW_L if x == 7 else CW
            if y == 11:
                c = YEL
            put(img, x, y, c, 2)
    put(img, 7, 4, GL_L)                              # canopy
    put(img, 8, 4, GL)
    put(img, 7, 5, GL)
    put(img, 8, 5, GL_D)
    put(img, 0, 6, NAV_R)
    put(img, 15, 6, NAV_G)
    # spinner + blurred prop
    put(img, 7, 1, HUB_L)
    put(img, 8, 1, HUB)
    for x in range(4, 12):
        if x not in (7, 8):
            put(img, x, 1, (40, 40, 44) if x not in (4, 11) else YEL)
    draw_outline(img, KH_O)
    return img


def make_item_bomb():
    seed(2031)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    # diagonal: tail top-left, nose bottom-right
    ax, ay, bx, by = 5.5, 5.5, 11.0, 11.0
    for y in range(16):
        for x in range(16):
            d, t = _seg_dist(x + 0.5, y + 0.5, ax, ay, bx, by)
            rad = 2.6 if t < 0.85 else 2.6 - (t - 0.85) * 6
            if t == 0.0:
                rad = 1.6
            if d > rad:
                continue
            side = (x - y)                          # +: upper-right edge (lit)
            c = BM
            if side > 1:
                c = BM_L
            elif side < -1:
                c = BM_D
            if 0.55 < t < 0.68:
                c = YEL if side >= -1 else YEL_D    # band
            put(img, x, y, c, 2)
    put(img, 9, 8, BM_XL)
    put(img, 10, 9, BM_XL)
    # tail fins
    for (x, y) in ((2, 2), (3, 2), (4, 2), (2, 3), (2, 4), (3, 3)):
        put(img, x, y, BM_D)
    for (x, y) in ((5, 2), (2, 5), (6, 3), (3, 6)):
        put(img, x, y, BM)
    put(img, 4, 4, BM_D)
    draw_outline(img, BM_O)
    return img


def make_item_palianytsia():
    seed(2041)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    # diagonal: nozzle bottom-left, nose top-right
    for i in range(3, 14):
        x, y = i, 15 - i
        put(img, x, y - 1, MS_L, 2)                  # upper-left lit edge
        put(img, x, y, MS, 2)
        if i in (10, 11):
            put(img, x, y - 1, WARN_Y)
            put(img, x, y, WARN_W if i == 11 else WARN_Y)
    put(img, 14, 0, MS_D)
    put(img, 14, 1, (130, 190, 220))                # seeker tip
    put(img, 13, 1, MS_D)
    # wings around the middle (i = 7..8): swept, perpendicular to the body
    for (x, y) in ((5, 6), (6, 6), (6, 5), (9, 9), (9, 10), (10, 10), (4, 7), (10, 11)):
        put(img, x, y, MS_D)
    put(img, 5, 7, MS)
    put(img, 9, 11, MS)
    put(img, 4, 6, WARN_Y)
    put(img, 11, 11, WARN_Y)
    # tail fins
    for (x, y) in ((2, 10), (3, 10), (5, 13), (5, 12)):
        put(img, x, y, MS_D)
    # nozzle glow
    put(img, 2, 13, GLOW_O)
    put(img, 2, 12, GLOW_Y)
    put(img, 1, 13, GLOW_Y)
    put(img, 1, 14, GLOW_R)
    put(img, 0, 15, (240, 120, 30))
    draw_outline(img, MS_O)
    # keep the flame tip un-outlined
    for (x, y) in ((0, 14), (1, 15)):
        if img.getpixel((x, y))[3]:
            img.putpixel((x, y), (0, 0, 0, 0))
    return img


def make_item_radar_screen():
    seed(2051)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    # bezel x 1..14, y 1..11
    for y in range(1, 12):
        for x in range(1, 15):
            put(img, x, y, PL if y > 1 else PL_L, 2)
    for y in range(2, 11):
        for x in range(2, 14):
            put(img, x, y, SCR_BG)
    # radar circle centred (7.5, 6), radius ~3.6
    for y in range(2, 11):
        for x in range(2, 14):
            r = math.hypot(x + 0.5 - 8.0, y + 0.5 - 6.5)
            if 3.0 <= r < 4.1:
                put(img, x, y, (40, 190, 70))
            elif 1.3 <= r < 1.9:
                put(img, x, y, (20, 100, 40))
    for (x, y) in ((8, 6), (9, 5), (10, 4)):           # sweep line
        put(img, x, y, (120, 255, 140))
    put(img, 9, 6, (40, 150, 60))
    put(img, 8, 6, (180, 255, 190))
    put(img, 5, 8, (255, 80, 60))                       # contact blip
    put(img, 13, 10, LED_G)                             # power LED on bezel
    put(img, 13, 11, PL)
    # neck + foot
    for y in (12, 13):
        put(img, 7, y, PL_L)
        put(img, 8, y, PL_D)
    for x in range(4, 12):
        put(img, x, 14, PL_L if x < 8 else PL)
    draw_outline(img, PL_O)
    return img


def make_item_linker_tablet():
    seed(2061)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    CY_BG = (16, 92, 112)
    CY = (50, 200, 230)
    CY_L = (170, 250, 255)
    CY_D = (24, 130, 156)
    # body x 3..12, y 1..14, rounded corners
    for y in range(1, 15):
        for x in range(3, 13):
            if (x in (3, 12)) and (y in (1, 14)):
                continue
            put(img, x, y, PL_D if x != 3 else PL, 1)
    # screen x 4..11, y 2..12
    for y in range(2, 13):
        for x in range(4, 12):
            c = CY_BG if (x + y) % 5 else CY_D
            put(img, x, y, c)
    # chain link: two interlocking rounded links on the diagonal
    link_a = [(5, 9), (5, 10), (6, 8), (7, 8), (8, 9), (6, 11), (7, 11), (8, 10)]
    link_b = [(7, 5), (8, 4), (9, 4), (10, 5), (10, 6), (9, 7), (8, 7), (7, 6)]
    for p in link_a:
        put(img, p[0], p[1], CY)
    for p in link_b:
        put(img, p[0], p[1], CY)
    put(img, 6, 8, CY_L)
    put(img, 8, 4, CY_L)
    put(img, 8, 8, CY_L)                     # link-overlap glint
    put(img, 7, 7, CY_L)
    # home button + camera dot
    put(img, 7, 13, PL_XL)
    put(img, 8, 13, PL_L)
    put(img, 8, 1, PL_O)
    # glow highlight on the bezel edge
    put(img, 12, 3, CY_D)
    draw_outline(img, PL_O)
    return img


TEXTURES = (
    ("textures/entity/autonomous_shahed.png", make_autonomous_shahed),
    ("textures/entity/palyanyk_2.png", make_palyanyk),
    ("textures/entity/palyanyk_bomb.png", make_bomb),
    ("textures/entity/palianytsia.png", make_palianytsia),
    ("textures/entity/radar_screen.png", make_radar_screen),
    ("textures/block/radar_base.png", make_radar_base),
    ("textures/block/radar_mast.png", make_radar_mast),
    ("textures/block/radar_dish.png", make_radar_dish),
    ("textures/item/autonomous_shahed.png", make_item_autonomous_shahed),
    ("textures/item/linker_tablet.png", make_item_linker_tablet),
    ("textures/item/radar_screen.png", make_item_radar_screen),
    ("textures/item/palyanyk_2.png", make_item_palyanyk),
    ("textures/item/palyanyk_bomb.png", make_item_bomb),
    ("textures/item/palianytsia.png", make_item_palianytsia),
)

# item id -> parent model
ITEMS = (
    ("autonomous_shahed", "minecraft:item/generated"),
    ("linker_tablet", "minecraft:item/handheld"),
    ("radar_screen", "minecraft:item/generated"),
    ("palyanyk_2", "minecraft:item/generated"),
    ("palyanyk_bomb", "minecraft:item/generated"),
    ("palianytsia", "minecraft:item/generated"),
)
