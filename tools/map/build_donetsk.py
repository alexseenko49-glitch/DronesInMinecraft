#!/usr/bin/env python3
"""Мини-карта «Донецк 2013» (~200x200 блоков) для ванильного суперплоского мира.

Только ванильные блоки, без предметов/сущностей мода. Здания — пустые коробки
(без квартир и подъездов внутри), чтобы генерация была быстрой.

Использование:
    python3 tools/map/build_donetsk.py OUT_COMMANDS.txt OUT_PREVIEW.png
"""
import math
import random
import sys
from PIL import Image

Y = -60          # первый блок над травой (трава на y=-61)
G = Y - 1        # уровень земли/дорог
X0, X1, Z0, Z1 = -100, 99, -100, 99   # границы карты

cmds = []
top = {}  # (x,z) -> (y, name) для превью

COL = {
    "grass_block": (98, 150, 60), "gray_concrete": (54, 57, 61), "white_concrete": (207, 213, 214),
    "light_gray_concrete": (125, 125, 115), "yellow_concrete": (240, 175, 21), "smooth_stone": (158, 158, 158),
    "stone_bricks": (122, 121, 122), "polished_andesite": (132, 135, 134), "andesite": (136, 136, 137),
    "glass_pane": (180, 220, 230), "light_blue_stained_glass_pane": (120, 170, 220),
    "blue_stained_glass": (60, 90, 200), "light_blue_stained_glass": (110, 160, 220),
    "cyan_stained_glass_pane": (80, 140, 150), "water": (63, 118, 228), "sand": (219, 207, 163),
    "oak_leaves": (60, 110, 30), "birch_leaves": (100, 140, 60), "oak_log": (109, 85, 50), "birch_log": (216, 215, 210),
    "smooth_sandstone": (223, 214, 170), "sandstone": (216, 203, 155), "cut_sandstone": (218, 206, 160),
    "quartz_block": (235, 229, 222), "quartz_pillar": (235, 229, 222), "smooth_quartz": (235, 229, 222),
    "gold_block": (246, 208, 61), "bricks": (150, 97, 83), "terracotta": (152, 94, 67),
    "orange_terracotta": (161, 83, 37), "white_terracotta": (209, 178, 161), "light_gray_terracotta": (135, 107, 98),
    "red_concrete": (142, 32, 32), "blue_concrete": (44, 46, 143), "light_blue_concrete": (36, 137, 199),
    "lime_concrete": (94, 168, 24), "green_concrete": (73, 91, 36), "black_concrete": (8, 10, 15),
    "coarse_dirt": (119, 85, 59), "gravel": (131, 127, 126), "blackstone": (42, 35, 40), "tuff": (108, 109, 102),
    "iron_bars": (150, 150, 150), "iron_block": (220, 220, 220), "rail": (120, 110, 90),
    "polished_granite": (154, 106, 89), "granite": (149, 103, 85), "dark_oak_planks": (66, 43, 20),
    "spruce_planks": (114, 84, 48), "red_nether_bricks": (69, 7, 9), "nether_bricks": (44, 21, 26),
    "moss_block": (89, 109, 45), "dirt_path": (148, 122, 65), "bone_block": (229, 225, 207),
    "sea_lantern": (172, 199, 190), "glowstone": (171, 131, 84), "lantern": (90, 70, 50),
    "smooth_stone_slab": (158, 158, 158), "stone_brick_wall": (122, 121, 122), "andesite_wall": (136, 136, 137),
    "poppy": (200, 30, 30), "dandelion": (240, 220, 40), "red_tulip": (200, 40, 40), "rose_bush": (180, 30, 40),
    "blue_orchid": (40, 160, 220), "oxeye_daisy": (230, 230, 220), "cornflower": (70, 100, 200),
    "dark_prismarine": (51, 91, 75), "cyan_terracotta": (86, 91, 91), "brown_concrete": (96, 59, 31),
    "light_gray_wool": (142, 142, 134), "white_wool": (233, 236, 236), "yellow_terracotta": (186, 133, 35),
    "chiseled_quartz_block": (231, 226, 218), "deepslate_tiles": (54, 54, 55), "polished_deepslate": (72, 72, 73),
    "copper_block": (192, 107, 79), "oak_planks": (162, 130, 78), "hay_block": (166, 136, 38),
    "lily_pad": (32, 128, 48), "oak_fence": (162, 130, 78), "chain": (60, 60, 70),
}


def _name(block):
    return block.split("[")[0].split("{")[0].replace("minecraft:", "")


def _mark(x1, y1, z1, x2, y2, z2, block):
    name = _name(block)
    if name == "air":
        return
    ytop = max(y1, y2)
    for x in range(min(x1, x2), max(x1, x2) + 1):
        for z in range(min(z1, z2), max(z1, z2) + 1):
            t = top.get((x, z))
            if t is None or ytop >= t[0]:
                top[(x, z)] = (ytop, name)


def fill(x1, y1, z1, x2, y2, z2, block, mode=""):
    x1, x2 = sorted((x1, x2)); y1, y2 = sorted((y1, y2)); z1, z2 = sorted((z1, z2))
    if mode == "outline":
        # только стены (внутри ничего не трогаем — там и так воздух)
        fill(x1, y1, z1, x2, y2, z1, block); fill(x1, y1, z2, x2, y2, z2, block)
        fill(x1, y1, z1 + 1, x1, y2, z2 - 1, block); fill(x2, y1, z1 + 1, x2, y2, z2 - 1, block)
        return
    vol = (x2 - x1 + 1) * (y2 - y1 + 1) * (z2 - z1 + 1)
    if vol > 32768:
        if x2 - x1 >= z2 - z1:
            m = (x1 + x2) // 2
            fill(x1, y1, z1, m, y2, z2, block); fill(m + 1, y1, z1, x2, y2, z2, block)
        else:
            m = (z1 + z2) // 2
            fill(x1, y1, z1, x2, y2, m, block); fill(x1, y1, m + 1, x2, y2, z2, block)
        return
    cmds.append(f"fill {x1} {y1} {z1} {x2} {y2} {z2} {block}")
    _mark(x1, y1, z1, x2, y2, z2, block)


def setblock(x, y, z, block):
    cmds.append(f"setblock {x} {y} {z} {block}")
    _mark(x, y, z, x, y, z, block)


# ------------------------------------------------------------------ шрифт 5x7
FONT = {
    "Д": ["00110", "01010", "01010", "01010", "01010", "11111", "10001"],
    "О": ["01110", "10001", "10001", "10001", "10001", "10001", "01110"],
    "Н": ["10001", "10001", "10001", "11111", "10001", "10001", "10001"],
    "Е": ["11111", "10000", "10000", "11110", "10000", "10000", "11111"],
    "Ц": ["10010", "10010", "10010", "10010", "10010", "11111", "00001"],
    "К": ["10001", "10010", "10100", "11000", "10100", "10010", "10001"],
    "А": ["01110", "10001", "10001", "11111", "10001", "10001", "10001"],
    "Б": ["11111", "10000", "10000", "11110", "10001", "10001", "11110"],
    "С": ["01110", "10001", "10000", "10000", "10000", "10001", "01110"],
    "Р": ["11110", "10001", "10001", "11110", "10000", "10000", "10000"],
    "2": ["01110", "10001", "00001", "00010", "00100", "01000", "11111"],
    "0": ["01110", "10001", "10011", "10101", "11001", "10001", "01110"],
    "1": ["00100", "01100", "00100", "00100", "00100", "00100", "01110"],
    "3": ["11110", "00001", "00001", "01110", "00001", "00001", "11110"],
    " ": ["00000"] * 7,
}


def text_ground(text, x, z, block, y=G, scale=1):
    for ch in text:
        g = FONT[ch]
        for r in range(7):
            for c in range(5):
                if g[r][c] == "1":
                    fill(x + c * scale, y, z + r * scale, x + c * scale + scale - 1, y, z + r * scale + scale - 1, block)
        x += 6 * scale


def text_wall_z(text, x, ybot, z, block, scale=1):
    """Надпись на стене, обращённой к -Z (читается слева направо по +X)."""
    for ch in text:
        g = FONT[ch]
        for r in range(7):
            for c in range(5):
                if g[r][c] == "1":
                    yy = ybot + (6 - r) * scale
                    fill(x + c * scale, yy, z, x + c * scale + scale - 1, yy + scale - 1, z, block)
        x += 6 * scale


def text_wall_x(text, z, ybot, x, block, scale=1):
    """Надпись на стене, обращённой к +X (читается слева направо по -Z... для смотрящего с востока — по -Z)."""
    for ch in text:
        g = FONT[ch]
        for r in range(7):
            for c in range(5):
                if g[r][c] == "1":
                    yy = ybot + (6 - r) * scale
                    fill(x, yy, z - c * scale - scale + 1, x, yy + scale - 1, z - c * scale, block)
        z -= 6 * scale


# ------------------------------------------------------------------ элементы города
def sign(x, z, facing_rot, lines):
    msgs = ",".join('"%s"' % l for l in (lines + ["", "", "", ""])[:4])
    setblock(x, Y, z, "oak_sign[rotation=%d]{front_text:{messages:[%s]}}" % (facing_rot, msgs))


def tree(x, z, kind="oak", h=4):
    leaves = f"{kind}_leaves[persistent=true]"
    fill(x - 2, Y + h - 1, z - 2, x + 2, Y + h, z + 2, leaves)
    fill(x - 1, Y + h + 1, z - 1, x + 1, Y + h + 1, z + 1, leaves)
    setblock(x, Y + h + 2, z, leaves)
    fill(x, Y, z, x, Y + h, z, f"{kind}_log")


def chestnut(x, z):  # каштаны на бульваре Пушкина — тёмные круглые кроны
    fill(x - 2, Y + 3, z - 2, x + 2, Y + 5, z + 2, "dark_oak_leaves[persistent=true]")
    fill(x - 1, Y + 6, z - 1, x + 1, Y + 6, z + 1, "dark_oak_leaves[persistent=true]")
    fill(x, Y, z, x, Y + 4, z, "dark_oak_log")


def lamp(x, z, h=5):
    fill(x, Y, z, x, Y + h - 1, z, "andesite_wall")
    setblock(x, Y + h, z, "lantern")


def road_ns(x, z1, z2, half=4, center_line=True):
    fill(x - half, G, z1, x + half, G, z2, "gray_concrete")
    if center_line:
        for z in range(min(z1, z2), max(z1, z2) + 1, 6):
            fill(x, G, z, x, G, min(z + 2, max(z1, z2)), "white_concrete")


def road_ew(z, x1, x2, half=4, center_line=True):
    fill(x1, G, z - half, x2, G, z + half, "gray_concrete")
    if center_line:
        for x in range(min(x1, x2), max(x1, x2) + 1, 6):
            fill(x, G, z, min(x + 2, max(x1, x2)), G, z, "white_concrete")


def sidewalk(x1, z1, x2, z2):
    fill(x1, G, z1, x2, G, z2, "smooth_stone")


def crosswalk_ns(x, z, half=4):
    """Зебра поперёк дороги, идущей С-Ю."""
    for xx in range(x - half, x + half + 1, 2):
        fill(xx, G, z - 1, xx, G, z + 1, "white_concrete")


def crosswalk_ew(x, z, half=4):
    for zz in range(z - half, z + half + 1, 2):
        fill(x - 1, G, zz, x + 1, G, zz, "white_concrete")


def building(x1, z1, x2, z2, floors, wall="white_concrete", win="glass_pane", roof="gray_concrete",
             spandrel=None, step=3, fh=3, base=None):
    """Пустая коробка-дом: стены, ленточное остекление, плоская крыша, внутри ничего нет."""
    h = floors * fh
    fill(x1, Y, z1, x2, Y + h, z2, wall, "outline")
    fill(x1, Y + h, z1, x2, Y + h, z2, roof)
    fill(x1, Y + h + 1, z1, x2, Y + h + 1, z1, wall); fill(x1, Y + h + 1, z2, x2, Y + h + 1, z2, wall)  # парапет
    fill(x1, Y + h + 1, z1, x1, Y + h + 1, z2, wall); fill(x2, Y + h + 1, z1, x2, Y + h + 1, z2, wall)
    if base:
        fill(x1, Y, z1, x2, Y + 1, z1, base, "outline") if False else None
    # окна: на каждом этаже — ряд окон через простенки
    for f in range(floors):
        yw = Y + f * fh + 1
        yw2 = yw + fh - 2
        for x in range(x1 + 2, x2 - 1, step):
            fill(x, yw, z1, min(x + step - 2, x2 - 2), yw2, z1, win)
            fill(x, yw, z2, min(x + step - 2, x2 - 2), yw2, z2, win)
        for z in range(z1 + 2, z2 - 1, step):
            fill(x1, yw, z, x1, yw2, min(z + step - 2, z2 - 2), win)
            fill(x2, yw, z, x2, yw2, min(z + step - 2, z2 - 2), win)
        if spandrel:
            fill(x1, yw - 1, z1, x2, yw - 1, z1, spandrel); fill(x1, yw - 1, z2, x2, yw - 1, z2, spandrel)
            fill(x1, yw - 1, z1, x1, yw - 1, z2, spandrel); fill(x2, yw - 1, z1, x2, yw - 1, z2, spandrel)


def panelka(x1, z1, x2, z2, floors, wall="white_concrete", accent="light_gray_concrete"):
    """Панельный дом (хрущёвка/девятиэтажка): швы панелей + балконы-полосы."""
    building(x1, z1, x2, z2, floors, wall=wall, win="glass_pane", roof="gray_concrete", spandrel=accent, step=3)


def bench(x, z, facing):
    setblock(x, Y, z, f"spruce_stairs[facing={facing}]")


def flowerbed(x1, z1, x2, z2, rnd):
    fill(x1, G, z1, x2, G, z2, "grass_block")
    flowers = ["poppy", "dandelion", "red_tulip", "cornflower", "oxeye_daisy", "blue_orchid"]
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if rnd.random() < 0.55:
                setblock(x, Y, z, rnd.choice(flowers))


rnd = random.Random(2013)

# ==================================================================== 0. основа
# весь город на «асфальте» тротуаров не заливаем — только улицы, площади, дворы

# ==================================================================== 1. улицы
# ул. Артёма (главная, С-Ю) x=-10
ARTEMA = -10
road_ns(ARTEMA, Z0, Z1, half=5)
sidewalk(ARTEMA - 8, Z0, ARTEMA - 6, Z1); sidewalk(ARTEMA + 6, Z0, ARTEMA + 8, Z1)
# трамвайные пути посередине ул. Артёма
fill(ARTEMA - 1, G, Z0, ARTEMA + 1, G, Z1, "polished_andesite")
fill(ARTEMA - 1, Y, Z0, ARTEMA - 1, Y, Z1, "rail"); fill(ARTEMA + 1, Y, Z0, ARTEMA + 1, Y, Z1, "rail")

# бульвар Пушкина (С-Ю) x=-62: две проезжие части и широкая аллея с каштанами посередине
PUSH = -62
road_ns(PUSH - 11, Z0, Z1, half=3)
road_ns(PUSH + 11, Z0, Z1, half=3)
fill(PUSH - 7, G, Z0, PUSH + 7, G, Z1, "grass_block")
fill(PUSH - 2, G, Z0, PUSH + 2, G, Z1, "polished_granite")        # центральная аллея
fill(PUSH - 1, G, Z0, PUSH + 1, G, Z1, "granite")

# поперечные улицы (З-В)
STREETS = {
    -78: "ул. Университетская",
    -25: "пр. Гурова",
    30: "пр. Ильича",
    78: "ул. Челюскинцев",
}
for z in STREETS:
    road_ew(z, X0, 52 if z != 30 else X1, half=4)
    sidewalk(X0, z - 6, 52 if z != 30 else X1, z - 5); sidewalk(X0, z + 5, 52 if z != 30 else X1, z + 6)
# восстанавливаем аллею бульвара на перекрёстках (пешеходные переходы)
for z in STREETS:
    crosswalk_ew(PUSH, z, half=4)
    crosswalk_ns(ARTEMA, z - 7, half=5); crosswalk_ns(ARTEMA, z + 7, half=5)
    fill(ARTEMA - 1, G, z - 4, ARTEMA + 1, G, z + 4, "polished_andesite")
    fill(ARTEMA - 1, Y, z - 4, ARTEMA - 1, Y, z + 4, "rail"); fill(ARTEMA + 1, Y, z - 4, ARTEMA + 1, Y, z + 4, "rail")

# каштаны, фонари и скамейки на бульваре Пушкина
for z in range(Z0 + 3, Z1, 8):
    if all(abs(z - s) > 7 for s in STREETS):
        chestnut(PUSH - 5, z); chestnut(PUSH + 5, z)
        lamp(PUSH - 3, z + 4); lamp(PUSH + 3, z + 4)
        bench(PUSH - 3, z, "east"); bench(PUSH + 3, z, "west")
# памятник Пушкину на бульваре
fill(PUSH - 2, Y, -52, PUSH + 2, Y, -48, "polished_granite")
fill(PUSH - 1, Y + 1, -51, PUSH + 1, Y + 3, -49, "polished_granite")
fill(PUSH, Y + 4, -50, PUSH, Y + 6, -50, "polished_deepslate")
setblock(PUSH, Y + 7, -50, "deepslate_tiles")
# фонтан на бульваре
fill(PUSH - 4, G, 50, PUSH + 4, G, 58, "polished_granite")
fill(PUSH - 3, Y, 51, PUSH + 3, Y, 57, "stone_brick_wall")
fill(PUSH - 2, Y, 52, PUSH + 2, Y, 56, "water")
fill(PUSH, Y, 54, PUSH, Y + 2, 54, "quartz_pillar"); setblock(PUSH, Y + 3, 54, "water")

# фонари и деревья вдоль ул. Артёма
for z in range(Z0 + 4, Z1, 12):
    if all(abs(z - s) > 8 for s in STREETS):
        lamp(ARTEMA - 7, z); lamp(ARTEMA + 7, z)

# ==================================================================== 2. площадь Ленина (восточнее Артёма)
SQ_X1, SQ_X2, SQ_Z1, SQ_Z2 = ARTEMA + 9, 48, -18, 22
fill(SQ_X1, G, SQ_Z1, SQ_X2, G, SQ_Z2, "smooth_stone")
for x in range(SQ_X1, SQ_X2 + 1, 4):
    fill(x, G, SQ_Z1, x, G, SQ_Z2, "polished_andesite")
# памятник Ленину: высокий постамент из красного гранита + фигура
LX, LZ = 30, 2
fill(LX - 4, Y, LZ - 4, LX + 4, Y, LZ + 4, "polished_granite")
fill(LX - 3, Y + 1, LZ - 3, LX + 3, Y + 1, LZ + 3, "polished_granite")
fill(LX - 2, Y + 2, LZ - 2, LX + 2, Y + 7, LZ + 2, "red_nether_bricks")
fill(LX - 2, Y + 8, LZ - 2, LX + 2, Y + 8, LZ + 2, "polished_granite")
# фигура (стоит лицом на запад, к ул. Артёма)
fill(LX - 1, Y + 9, LZ - 1, LX + 1, Y + 11, LZ + 1, "polished_deepslate")      # ноги/пальто
fill(LX - 1, Y + 12, LZ - 2, LX + 1, Y + 14, LZ + 2, "polished_deepslate")     # торс и плечи
setblock(LX, Y + 15, LZ, "deepslate_tiles")                                       # голова
fill(LX - 1, Y + 13, LZ - 3, LX - 1, Y + 14, LZ - 3, "polished_deepslate")      # вытянутая рука
setblock(LX - 2, Y + 14, LZ - 3, "polished_deepslate")
# клумбы и голубые ели вокруг
flowerbed(LX - 10, LZ - 9, LX + 10, LZ - 7, rnd)
flowerbed(LX - 10, LZ + 7, LX + 10, LZ + 9, rnd)
for (tx, tz) in [(SQ_X1 + 4, SQ_Z1 + 3), (SQ_X1 + 4, SQ_Z2 - 3), (SQ_X2 - 3, SQ_Z1 + 3), (SQ_X2 - 3, SQ_Z2 - 3)]:
    fill(tx, Y, tz, tx, Y + 6, tz, "spruce_log")
    fill(tx - 1, Y + 2, tz - 1, tx + 1, Y + 5, tz + 1, "spruce_leaves[persistent=true]")
    setblock(tx, Y + 7, tz, "spruce_leaves[persistent=true]")
for (fx, fz) in [(SQ_X1 + 6, -6), (SQ_X1 + 6, 10)]:
    fill(fx - 2, Y, fz - 2, fx + 2, Y, fz + 2, "stone_brick_wall")
    fill(fx - 1, Y, fz - 1, fx + 1, Y, fz + 1, "water")

# ==================================================================== 3. гостиница «Донбасс Палас» (восточнее Артёма, к северу)
HX1, HZ1, HX2, HZ2 = ARTEMA + 10, -70, 40, -40
building(HX1, HZ1 + 4, HX2, HZ2 - 4, 9, wall="orange_terracotta", win="glass_pane",
         roof="brown_concrete", spandrel="white_terracotta", step=3)
# крыльцо-ротонда и колоннада на фасаде к Артёма
fill(HX1 - 3, G, -60, HX1 - 1, G, -50, "polished_granite")
for z in range(-60, -49, 3):
    fill(HX1 - 2, Y, z, HX1 - 2, Y + 5, z, "quartz_pillar")
fill(HX1 - 3, Y + 6, -61, HX1, Y + 6, -49, "smooth_quartz")
text_wall_x("ДОНБАСС", -38, Y + 22, HX1 - 1, "gold_block")  # вывеска на фасаде (смотрит на запад)
# (надпись читается слева направо для смотрящего с ул. Артёма)

# ==================================================================== 4. Донецкий театр оперы и балета (западнее Артёма)
TX1, TZ1, TX2, TZ2 = -44, -14, ARTEMA - 12, 18
fill(TX1 - 2, G, TZ1 - 2, TX2 + 4, G, TZ2 + 2, "smooth_sandstone")
fill(TX1, Y, TZ1, TX2, Y + 14, TZ2, "cut_sandstone", "outline")
fill(TX1, Y + 14, TZ1, TX2, Y + 14, TZ2, "smooth_sandstone")
# сценическая коробка выше
fill(TX1, Y + 15, TZ1 + 6, TX1 + 10, Y + 20, TZ2 - 6, "cut_sandstone", "outline")
fill(TX1, Y + 20, TZ1 + 6, TX1 + 10, Y + 20, TZ2 - 6, "smooth_sandstone")
# портик с колоннами на восточном фасаде (к ул. Артёма)
fill(TX2 + 1, Y, TZ1 + 4, TX2 + 4, Y, TZ2 - 4, "quartz_block")
for z in range(TZ1 + 5, TZ2 - 3, 3):
    fill(TX2 + 3, Y + 1, z, TX2 + 3, Y + 11, z, "quartz_pillar")
fill(TX2 + 1, Y + 12, TZ1 + 4, TX2 + 4, Y + 12, TZ2 - 4, "chiseled_quartz_block")
# фронтон (треугольник)
mid = (TZ1 + TZ2) // 2
for i in range(0, 6):
    fill(TX2 + 1, Y + 13 + i, mid - (6 - i) * 2 + 1, TX2 + 4, Y + 13 + i, mid + (6 - i) * 2 - 1, "smooth_quartz")
# окна-арки по бокам
for x in range(TX1 + 3, TX2 - 1, 4):
    fill(x, Y + 3, TZ1, x + 1, Y + 9, TZ1, "light_blue_stained_glass_pane")
    fill(x, Y + 3, TZ2, x + 1, Y + 9, TZ2, "light_blue_stained_glass_pane")
# сквер перед театром
flowerbed(TX2 + 6, TZ1, TX2 + 7, TZ2, rnd) if False else None

# ==================================================================== 5. Облгосадминистрация (высотка на берегу Кальмиуса)
OX1, OZ1, OX2, OZ2 = 22, -98, 46, -84
building(OX1, OZ1, OX2, OZ2, 11, wall="light_gray_concrete", win="light_blue_stained_glass_pane",
         roof="gray_concrete", spandrel="white_concrete", step=2, fh=3)
fill(OX1 + 8, Y + 34, OZ1 + 4, OX1 + 16, Y + 36, OZ2 - 4, "light_gray_concrete", "outline")  # машинное отделение
fill(OX1 + 12, Y + 37, OZ1 + 7, OX1 + 12, Y + 44, OZ1 + 7, "iron_bars")                      # флагшток
fill(OX1 + 13, Y + 42, OZ1 + 7, OX1 + 16, Y + 42, OZ1 + 7, "blue_concrete")
fill(OX1 + 13, Y + 41, OZ1 + 7, OX1 + 16, Y + 41, OZ1 + 7, "yellow_concrete")
fill(OX1 - 2, G, OZ2 + 1, OX2 + 2, G, OZ2 + 5, "polished_andesite")

# ==================================================================== 6. река Кальмиус + набережная
RIVER_X = 60
for z in range(Z0, Z1 + 1):
    wob = int(round(3 * math.sin(z / 23.0)))
    xa, xb = RIVER_X - 5 + wob, RIVER_X + 5 + wob
    fill(xa - 2, G, z, xa - 1, G, z, "sand")
    fill(xb + 1, G, z, xb + 2, G, z, "sand")
    fill(xa, G - 1, z, xb, G, z, "water")
# мосты
for z in (-25, 30):
    fill(RIVER_X - 10, Y, z - 4, RIVER_X + 10, Y, z + 4, "smooth_stone")
    fill(RIVER_X - 10, Y + 1, z - 4, RIVER_X + 10, Y + 1, z - 4, "stone_brick_wall")
    fill(RIVER_X - 10, Y + 1, z + 4, RIVER_X + 10, Y + 1, z + 4, "stone_brick_wall")
    for x in range(RIVER_X - 9, RIVER_X + 10, 3):
        fill(x, Y, z, min(x + 1, RIVER_X + 9), Y, z, "white_concrete")
# пр. Ильича продолжается за мостом к «Донбасс Арене»
road_ew(30, RIVER_X + 10, X1, half=4)

# ==================================================================== 7. «Донбасс Арена» (на восточном берегу)
AX, AZ, RA, RB = 83, 64, 15, 22   # центр и полуоси (x, z)
for x in range(AX - RA - 3, AX + RA + 4):
    for z in range(AZ - RB - 3, AZ + RB + 4):
        d = ((x - AX) / (RA + 3)) ** 2 + ((z - AZ) / (RB + 3)) ** 2
        if d <= 1.0:
            setblock(x, G, z, "smooth_stone")
# поле
fill(AX - 6, G, AZ - 12, AX + 6, G, AZ + 12, "lime_concrete")
for z in range(AZ - 12, AZ + 13, 4):
    fill(AX - 6, G, z, AX + 6, G, min(z + 1, AZ + 12), "green_concrete")
fill(AX - 6, G, AZ, AX + 6, G, AZ, "white_concrete")
fill(AX - 6, G, AZ - 12, AX + 6, G, AZ - 12, "white_concrete"); fill(AX - 6, G, AZ + 12, AX + 6, G, AZ + 12, "white_concrete")
fill(AX - 6, G, AZ - 12, AX - 6, G, AZ + 12, "white_concrete"); fill(AX + 6, G, AZ - 12, AX + 6, G, AZ + 12, "white_concrete")
fill(AX - 2, Y, AZ - 12, AX + 2, Y + 1, AZ - 12, "white_wool"); fill(AX - 2, Y, AZ + 12, AX + 2, Y + 1, AZ + 12, "white_wool")
# трибуны (кольца, поднимающиеся наружу) и стеклянная оболочка с покатой крышей
for ring in range(0, 9):
    a, b = 8 + ring, 14 + ring
    hh = ring + 1
    pts = set()
    for t in range(0, 720):
        ang = math.radians(t / 2)
        pts.add((AX + int(round(a * math.cos(ang))), AZ + int(round(b * math.sin(ang)))))
    color = "orange_concrete" if ring % 2 == 0 else "black_concrete"
    for (x, z) in pts:
        fill(x, Y, z, x, Y + hh - 1, z, color)
# наружная стеклянная стена
a, b = RA + 2, RB + 2
pts = set()
for t in range(0, 900):
    ang = math.radians(t / 2.5)
    pts.add((AX + int(round(a * math.cos(ang))), AZ + int(round(b * math.sin(ang)))))
for (x, z) in pts:
    fill(x, Y, z, x, Y + 12, z, "light_blue_stained_glass")
# кольцевая крыша (козырёк над трибунами)
for ring in range(9, 14):
    a2, b2 = 8 + ring, 14 + ring
    pts = set()
    for t in range(0, 900):
        ang = math.radians(t / 2.5)
        pts.add((AX + int(round(a2 * math.cos(ang))), AZ + int(round(b2 * math.sin(ang)))))
    for (x, z) in pts:
        setblock(x, Y + 13, z, "white_concrete")
for ring in range(4, 9):
    a2, b2 = 8 + ring, 14 + ring
    pts = set()
    for t in range(0, 900):
        ang = math.radians(t / 2.5)
        pts.add((AX + int(round(a2 * math.cos(ang))), AZ + int(round(b2 * math.sin(ang)))))
    for (x, z) in pts:
        setblock(x, Y + 13, z, "white_stained_glass")

# ==================================================================== 8. террикон и шахтный копёр (северо-восток)
TKX, TKZ, TKR, TKH = 84, -78, 18, 26
for x in range(TKX - TKR, TKX + TKR + 1):
    for z in range(TKZ - TKR, TKZ + TKR + 1):
        r = math.hypot(x - TKX, z - TKZ)
        if r <= TKR:
            h = int(TKH * (1 - r / TKR) + rnd.uniform(-0.6, 0.6))
            if h >= 1:
                mat = rnd.choice(["coarse_dirt", "coarse_dirt", "gravel", "blackstone", "tuff"])
                fill(x, Y, z, x, Y + h - 1, z, mat)
# копёр (решётчатая башня с колёсами) + здание подъёмной машины
CX, CZ = 74, -50
for (dx, dz) in [(-2, -2), (2, -2), (-2, 2), (2, 2)]:
    fill(CX + dx, Y, CZ + dz, CX + dx, Y + 18, CZ + dz, "red_concrete")
for yy in range(Y + 3, Y + 19, 5):
    fill(CX - 2, yy, CZ - 2, CX + 2, yy, CZ - 2, "iron_bars"); fill(CX - 2, yy, CZ + 2, CX + 2, yy, CZ + 2, "iron_bars")
    fill(CX - 2, yy, CZ - 2, CX - 2, yy, CZ + 2, "iron_bars"); fill(CX + 2, yy, CZ - 2, CX + 2, yy, CZ + 2, "iron_bars")
fill(CX - 3, Y + 19, CZ - 3, CX + 3, Y + 19, CZ + 3, "red_concrete")
for dz in (-1, 1):  # шкивы
    fill(CX - 2, Y + 20, CZ + dz, CX + 2, Y + 22, CZ + dz, "iron_bars")
    setblock(CX, Y + 21, CZ + dz, "iron_block")
fill(CX + 5, Y, CZ - 6, CX + 14, Y + 7, CZ + 6, "bricks", "outline")
fill(CX + 5, Y + 7, CZ - 6, CX + 14, Y + 7, CZ + 6, "gray_concrete")
for z in range(CZ - 4, CZ + 5, 3):
    fill(CX + 14, Y + 3, z, CX + 14, Y + 5, z + 1, "glass_pane")

# ==================================================================== 9. Свято-Преображенский собор (юго-запад)
KX1, KZ1, KX2, KZ2 = -98, 48, -80, 72
fill(KX1 - 2, G, KZ1 - 2, KX2 + 2, G, KZ2 + 2, "polished_andesite")
fill(KX1, Y, KZ1, KX2, Y + 12, KZ2, "white_concrete", "outline")
fill(KX1, Y + 12, KZ1, KX2, Y + 12, KZ2, "white_concrete")
for z in range(KZ1 + 3, KZ2 - 2, 4):
    fill(KX1, Y + 4, z, KX1, Y + 9, z, "light_blue_stained_glass_pane")
    fill(KX2, Y + 4, z, KX2, Y + 9, z, "light_blue_stained_glass_pane")


def dome(cx, cz, base_y, r, drum_h):
    # барабан
    fill(cx - r + 1, base_y, cz - r + 1, cx + r - 1, base_y + drum_h, cz + r - 1, "white_concrete", "outline")
    for dy in range(0, r + 2):
        rr = r * math.sqrt(max(0.0, 1 - (dy / (r + 1)) ** 2))
        for x in range(cx - r, cx + r + 1):
            for z in range(cz - r, cz + r + 1):
                d = math.hypot(x - cx, z - cz)
                if rr - 1 < d <= rr:
                    setblock(x, base_y + drum_h + 1 + dy, z, "gold_block")
        if rr < 1:
            setblock(cx, base_y + drum_h + 1 + dy, cz, "gold_block")
    top_y = base_y + drum_h + r + 3
    fill(cx, top_y, cz, cx, top_y + 3, cz, "gold_block")      # крест
    setblock(cx - 1, top_y + 2, cz, "gold_block"); setblock(cx + 1, top_y + 2, cz, "gold_block")


cx, cz = (KX1 + KX2) // 2, (KZ1 + KZ2) // 2
dome(cx, cz, Y + 13, 4, 6)
for (dx, dz) in [(-6, -9), (6, -9), (-6, 9), (6, 9)]:
    dome(cx + dx, cz + dz, Y + 13, 2, 3)
# колокольня у входа (север)
fill(cx - 3, Y, KZ1 - 9, cx + 3, Y + 24, KZ1 - 3, "white_concrete", "outline")
for yy in (Y + 16, Y + 20):
    fill(cx - 3, yy, KZ1 - 7, cx - 3, yy + 2, KZ1 - 5, "air"); fill(cx + 3, yy, KZ1 - 7, cx + 3, yy + 2, KZ1 - 5, "air")
dome(cx, KZ1 - 6, Y + 25, 2, 2)

# ==================================================================== 10. жилые кварталы (панельки, хрущёвки)
blocks = [
    # (x1, z1, x2, z2, этажи, цвет)
    (-98, -98, -76, -86, 9, "white_concrete"),
    (-98, -70, -88, -32, 5, "light_gray_concrete"),
    (-98, -18, -88, 22, 5, "white_terracotta"),
    (-46, -98, -24, -86, 9, "white_concrete"),
    (-46, -70, -24, -60, 5, "yellow_terracotta"),
    (-46, -50, -24, -34, 5, "light_gray_concrete"),
    (-46, 38, -26, 48, 9, "white_concrete"),
    (-46, 56, -26, 70, 5, "white_terracotta"),
    (-46, 86, -20, 98, 9, "light_gray_concrete"),
    (-98, 86, -72, 98, 9, "white_concrete"),
    (2, 38, 22, 48, 5, "light_gray_concrete"),
    (2, 56, 22, 70, 9, "white_concrete"),
    (28, 38, 48, 48, 5, "yellow_terracotta"),
    (28, 56, 48, 70, 5, "white_terracotta"),
    (2, 86, 48, 98, 9, "white_concrete"),
    (2, -98, 16, -84, 5, "white_terracotta"),
    (2, 86, 48, 98, 9, "white_concrete"),
]
for (x1, z1, x2, z2, fl, col) in blocks:
    panelka(x1, z1, x2, z2, fl, wall=col)
    # двор с деревьями (только снаружи дома, внутри ничего)
    fill(x1 - 1, G, z2 + 1, x2 + 1, G, z2 + 2, "smooth_stone")
# деревья во дворах
for (tx, tz) in [(-80, -40), (-80, -10), (-80, 10), (-35, -75), (-35, 28), (-35, 78), (10, 75), (35, 76),
                 (-90, 76), (12, -74), (35, -30), (-30, -30)]:
    tree(tx, tz, "birch" if rnd.random() < 0.5 else "oak")

# ЦУМ / торговый центр на Артёма (стекло)
building(ARTEMA + 10, 38, ARTEMA + 10, 38, 1) if False else None
building(-46, -4, -46, -4, 1) if False else None

# ==================================================================== 11. ж/д-вокзал «Донецк» не влезает — ставим табличку-указатель
sign(ARTEMA + 7, Z0 + 2, 8, ["", "<- Вокзал", "6 км", ""])

# ==================================================================== 12. спавн и надпись
fill(ARTEMA + 9, G, 23, 48, G, 26, "smooth_stone")
text_ground("ДОНЕЦК 2013", ARTEMA + 10, 31 + 7, "white_concrete") if False else None
# большая надпись на площади Ленина (видна сверху)
text_ground("ДОНЕЦК", SQ_X1 + 1, SQ_Z1 + 1, "red_concrete")
text_ground("2013", SQ_X1 + 2, SQ_Z2 - 7, "red_concrete")

# таблички с названиями улиц
sign(ARTEMA + 7, -32, 4, ["ул. Артёма", "", "", ""])
sign(PUSH + 3, -34, 4, ["бульвар", "Пушкина", "", ""])
sign(ARTEMA - 7, 22, 12, ["пр. Ильича", "", "", ""])
sign(LX - 6, LZ, 4, ["Памятник", "В. И. Ленину", "", ""])
sign(TX2 + 6, mid, 12, ["Театр оперы", "и балета", "им. Соловьяненко", ""])
sign(KX2 + 3, KZ1 - 3, 4, ["Свято-", "Преображенский", "собор", ""])
sign(AX - RA - 4, 30 - 6, 12, ["Донбасс Арена", "ФК Шахтёр", "", ""])
sign(HX1 - 4, -46, 4, ["Донбасс", "Палас", "", ""])
sign(TKX - TKR - 2, TKZ + TKR, 4, ["Террикон", "шахты", "", ""])

# =================================================================== вывод
with open(sys.argv[1], "w", encoding="utf-8") as f:
    for c in cmds:
        f.write(c + "\n")

S = 4
img = Image.new("RGB", ((X1 - X0 + 1) * S, (Z1 - Z0 + 1) * S), COL["grass_block"])
px = img.load()
for (x, z), (yy, name) in top.items():
    if not (X0 <= x <= X1 and Z0 <= z <= Z1):
        continue
    col = COL.get(name, (200, 0, 200))
    shade = 0.7 + 0.3 * min(1.0, max(0.0, (yy - G) / 40))
    col = tuple(min(255, int(c * shade)) for c in col)
    for i in range(S):
        for j in range(S):
            px[(x - X0) * S + i, (z - Z0) * S + j] = col
img.save(sys.argv[2])
print(len(cmds), "commands")
missing = sorted({n for (_, n) in top.values() if n not in COL})
if missing:
    print("preview colours missing:", missing)
