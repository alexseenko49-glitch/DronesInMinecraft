#!/usr/bin/env python3
"""Генератор карты «Wildberries и военные базы» для мода Drones in Minecraft.

Выдаёт список серверных команд (fill/setblock/summon), которые строят карту
на суперплоском мире (трава на y=-61), и рисует превью сверху.

Использование:
    python3 tools/map/build_map.py OUT_COMMANDS.txt OUT_PREVIEW.png
"""
import sys
from PIL import Image

Y = -60  # первый блок над травой

cmds = []
# Для превью: (x, z) -> (y, block)
top = {}

PREVIEW_COLORS = {
    "grass": (98, 150, 60), "gray_concrete": (54, 57, 61), "white_concrete": (207, 213, 214),
    "yellow_concrete": (240, 175, 21), "purple_concrete": (100, 31, 156), "magenta_concrete": (169, 48, 159),
    "light_gray_concrete": (125, 125, 115), "black_concrete": (8, 10, 15), "glass": (180, 220, 230),
    "light_blue_stained_glass": (120, 170, 220), "stone_bricks": (122, 121, 122), "andesite": (136, 136, 137),
    "polished_andesite": (132, 135, 134), "smooth_stone": (158, 158, 158), "green_concrete": (73, 91, 36),
    "green_wool": (84, 109, 27), "brown_wool": (114, 71, 40), "moss_block": (89, 109, 45),
    "iron_block": (220, 220, 220), "barrel": (134, 100, 58), "oak_planks": (162, 130, 78),
    "spruce_planks": (114, 84, 48), "sandstone": (216, 203, 155), "sand": (219, 207, 163),
    "coarse_dirt": (119, 85, 59), "tnt": (219, 68, 26), "cyan_terracotta": (86, 91, 91),
    "polished_blackstone": (53, 48, 56), "dark_oak_planks": (66, 43, 20), "lime_concrete": (94, 168, 24),
    "red_concrete": (142, 32, 32), "orange_concrete": (224, 97, 0), "iron_bars": (150, 150, 150),
    "hay_block": (166, 136, 38), "sea_lantern": (172, 199, 190), "glowstone": (171, 131, 84),
    "obsidian": (15, 10, 24), "chest": (164, 116, 50), "smooth_stone_slab": (158, 158, 158),
    "stone_brick_wall": (122, 121, 122), "light_gray_wool": (142, 142, 134), "cobblestone": (127, 127, 127),
    "magenta_stained_glass": (178, 76, 216), "purple_stained_glass": (127, 63, 178),
    "water": (63, 118, 228), "oak_leaves": (60, 110, 30), "oak_log": (109, 85, 50),
}
MARKERS = []  # (x, z, color) — сущности для превью


def _mark(x1, y1, z1, x2, y2, z2, block):
    name = block.split("[")[0].split("{")[0].replace("minecraft:", "")
    if name == "air":
        for x in range(min(x1, x2), max(x1, x2) + 1):
            for z in range(min(z1, z2), max(z1, z2) + 1):
                t = top.get((x, z))
                if t and min(y1, y2) <= t[0] <= max(y1, y2):
                    del top[(x, z)]
        return
    ytop = max(y1, y2)
    for x in range(min(x1, x2), max(x1, x2) + 1):
        for z in range(min(z1, z2), max(z1, z2) + 1):
            t = top.get((x, z))
            if t is None or ytop >= t[0]:
                top[(x, z)] = (ytop, name)


def fill(x1, y1, z1, x2, y2, z2, block, mode=""):
    """fill с авторазбиением на куски ≤ 32768 блоков."""
    x1, x2 = sorted((x1, x2)); y1, y2 = sorted((y1, y2)); z1, z2 = sorted((z1, z2))
    if mode == "hollow" or mode == "outline":
        # стены + пол + потолок отдельными fill, чтобы не упираться в лимит
        fill(x1, y1, z1, x2, y2, z1, block); fill(x1, y1, z2, x2, y2, z2, block)
        fill(x1, y1, z1, x1, y2, z2, block); fill(x2, y1, z1, x2, y2, z2, block)
        fill(x1, y1, z1, x2, y1, z2, block); fill(x1, y2, z1, x2, y2, z2, block)
        if mode == "hollow" and x2 - x1 > 1 and y2 - y1 > 1 and z2 - z1 > 1:
            fill(x1 + 1, y1 + 1, z1 + 1, x2 - 1, y2 - 1, z2 - 1, "air")
        return
    vol = (x2 - x1 + 1) * (y2 - y1 + 1) * (z2 - z1 + 1)
    if vol > 32768:
        if x2 - x1 >= z2 - z1:
            m = (x1 + x2) // 2
            fill(x1, y1, z1, m, y2, z2, block, mode); fill(m + 1, y1, z1, x2, y2, z2, block, mode)
        else:
            m = (z1 + z2) // 2
            fill(x1, y1, z1, x2, y2, m, block, mode); fill(x1, y1, m + 1, x2, y2, z2, block, mode)
        return
    cmds.append(f"fill {x1} {y1} {z1} {x2} {y2} {z2} {block}{(' ' + mode) if mode else ''}")
    _mark(x1, y1, z1, x2, y2, z2, block)


def setblock(x, y, z, block):
    cmds.append(f"setblock {x} {y} {z} {block}")
    _mark(x, y, z, x, y, z, block)


def summon(entity, x, y, z, nbt="", color=(255, 0, 0)):
    cmds.append(f"summon {entity} {x} {y} {z}{(' ' + nbt) if nbt else ''}")
    MARKERS.append((int(x), int(z), color))


# --------------------------------------------------------------- шрифт 5x7
FONT = {
    "W": ["10001", "10001", "10001", "10101", "10101", "11011", "10001"],
    "I": ["11111", "00100", "00100", "00100", "00100", "00100", "11111"],
    "L": ["10000", "10000", "10000", "10000", "10000", "10000", "11111"],
    "D": ["11110", "10001", "10001", "10001", "10001", "10001", "11110"],
    "B": ["11110", "10001", "10001", "11110", "10001", "10001", "11110"],
    "E": ["11111", "10000", "10000", "11110", "10000", "10000", "11111"],
    "R": ["11110", "10001", "10001", "11110", "10100", "10010", "10001"],
    "S": ["01111", "10000", "10000", "01110", "00001", "00001", "11110"],
    "H": ["10001", "10001", "10001", "11111", "10001", "10001", "10001"],
    "P": ["11110", "10001", "10001", "11110", "10000", "10000", "10000"],
    "V": ["10001", "10001", "10001", "10001", "10001", "01010", "00100"],
    "O": ["01110", "10001", "10001", "10001", "10001", "10001", "01110"],
    "A": ["01110", "10001", "10001", "11111", "10001", "10001", "10001"],
    "N": ["10001", "11001", "10101", "10011", "10001", "10001", "10001"],
    "T": ["11111", "00100", "00100", "00100", "00100", "00100", "00100"],
    "G": ["01110", "10001", "10000", "10111", "10001", "10001", "01110"],
    "C": ["01110", "10001", "10000", "10000", "10000", "10001", "01110"],
    "1": ["00100", "01100", "00100", "00100", "00100", "00100", "01110"],
    "2": ["01110", "10001", "00001", "00010", "00100", "01000", "11111"],
    " ": ["00000"] * 7,
}


def text_wall_z(text, x_start, y_bottom, z, block, scale=1):
    """Текст на плоскости XY (стена, смотрящая на -Z), слева направо по +X."""
    x = x_start
    for ch in text:
        g = FONT[ch]
        for row in range(7):
            for col in range(5):
                if g[row][col] == "1":
                    yy = y_bottom + (6 - row) * scale
                    xx = x + col * scale
                    fill(xx, yy, z, xx + scale - 1, yy + scale - 1, z, block)
        x += 6 * scale


def text_wall_x(text, z_start, y_bottom, x, block, scale=1):
    """Текст на плоскости ZY (стена, смотрящая на +X): читается слева направо по -Z... по +Z."""
    z = z_start
    for ch in text:
        g = FONT[ch]
        for row in range(7):
            for col in range(5):
                if g[row][col] == "1":
                    yy = y_bottom + (6 - row) * scale
                    zz = z + col * scale
                    fill(x, yy, zz, x, yy + scale - 1, zz + scale - 1, block)
        z += 6 * scale


def text_ground(text, x_start, z_top, block, y=Y - 1, scale=1):
    """Текст на земле, читается сверху (север = вверх)."""
    x = x_start
    for ch in text:
        g = FONT[ch]
        for row in range(7):
            for col in range(5):
                if g[row][col] == "1":
                    fill(x + col * scale, y, z_top + row * scale,
                         x + col * scale + scale - 1, y, z_top + row * scale + scale - 1, block)
        x += 6 * scale


# --------------------------------------------------------------- дороги
def road_x(x1, x2, zc, half=3):
    fill(x1, Y - 1, zc - half, x2, Y - 1, zc + half, "gray_concrete")
    for x in range(min(x1, x2), max(x1, x2) + 1, 6):
        fill(x, Y - 1, zc, min(x + 2, max(x1, x2)), Y - 1, zc, "white_concrete")


def road_z(z1, z2, xc, half=3):
    fill(xc - half, Y - 1, z1, xc + half, Y - 1, z2, "gray_concrete")
    for z in range(min(z1, z2), max(z1, z2) + 1, 6):
        fill(xc, Y - 1, z, xc, Y - 1, min(z + 2, max(z1, z2)), "white_concrete")


def lamp(x, z, h=5):
    fill(x, Y, z, x, Y + h - 1, z, "stone_brick_wall")
    setblock(x, Y + h, z, "sea_lantern")


def tree(x, z):
    fill(x - 2, Y + 3, z - 2, x + 2, Y + 4, z + 2, "oak_leaves[persistent=true]")
    fill(x - 1, Y + 5, z - 1, x + 1, Y + 5, z + 1, "oak_leaves[persistent=true]")
    fill(x, Y, z, x, Y + 4, z, "oak_log")


# --------------------------------------------------------------- грузовик WB
def truck(x, z, facing_x=True):
    """Фиолетовый фургон 4x? длиной 10 (вдоль X, кабина на +X)."""
    if facing_x:
        fill(x, Y + 1, z, x + 7, Y + 4, z + 3, "purple_concrete")          # кузов
        fill(x + 1, Y + 3, z, x + 6, Y + 3, z, "white_concrete")           # полоса
        fill(x + 1, Y + 3, z + 3, x + 6, Y + 3, z + 3, "white_concrete")
        fill(x + 8, Y + 1, z, x + 10, Y + 3, z + 3, "white_concrete")      # кабина
        fill(x + 10, Y + 2, z, x + 10, Y + 3, z + 3, "light_blue_stained_glass")
        fill(x, Y + 5, z, x + 7, Y + 5, z + 3, "magenta_concrete")         # крыша
        for wx in (x + 1, x + 6, x + 9):
            setblock(wx, Y, z, "black_concrete"); setblock(wx, Y, z + 3, "black_concrete")
    else:
        fill(x, Y + 1, z, x + 3, Y + 4, z + 7, "purple_concrete")
        fill(x, Y + 3, z + 1, x, Y + 3, z + 6, "white_concrete")
        fill(x + 3, Y + 3, z + 1, x + 3, Y + 3, z + 6, "white_concrete")
        fill(x, Y + 1, z + 8, x + 3, Y + 3, z + 10, "white_concrete")
        fill(x, Y + 2, z + 10, x + 3, Y + 3, z + 10, "light_blue_stained_glass")
        fill(x, Y + 5, z, x + 3, Y + 5, z + 7, "magenta_concrete")
        for wz in (z + 1, z + 6, z + 9):
            setblock(x, Y, wz, "black_concrete"); setblock(x + 3, Y, wz, "black_concrete")


# ===================================================================
# 0. Площадь спавна
# ===================================================================
fill(-12, Y - 1, -12, 12, Y - 1, 12, "smooth_stone")
fill(-12, Y - 1, -12, 12, Y - 1, -12, "polished_andesite"); fill(-12, Y - 1, 12, 12, Y - 1, 12, "polished_andesite")
fill(-12, Y - 1, -12, -12, Y - 1, 12, "polished_andesite"); fill(12, Y - 1, -12, 12, Y - 1, 12, "polished_andesite")
# фонтан
fill(-3, Y - 1, -3, 3, Y - 1, 3, "stone_bricks")
fill(-3, Y, -3, 3, Y, 3, "stone_brick_wall")
fill(-2, Y, -2, 2, Y, 2, "water")
fill(0, Y, 0, 0, Y + 2, 0, "stone_bricks"); setblock(0, Y + 3, 0, "sea_lantern")
for (lx, lz) in [(-10, -10), (10, -10), (-10, 10), (10, 10)]:
    lamp(lx, lz)
# сундук с предметами мода
items = ('{Items:['
         '{Slot:0b,id:"dronesinminecraft:drone_remote",count:1},'
         '{Slot:1b,id:"dronesinminecraft:drone",count:16},'
         '{Slot:2b,id:"dronesinminecraft:shahed",count:16},'
         '{Slot:3b,id:"dronesinminecraft:pvo",count:16},'
         '{Slot:4b,id:"dronesinminecraft:drone_remote",count:1},'
         '{Slot:5b,id:"dronesinminecraft:drone_remote",count:1}]}')
setblock(5, Y, -6, "chest[facing=south]" + items)
setblock(6, Y, -6, "chest[facing=south]" + items)
text_ground("SPAWN", -36, -21, "white_concrete")

# ===================================================================
# 1. Дороги
# ===================================================================
road_x(-260, 300, 0)          # главная улица запад-восток
road_z(-260, -13, 0)          # на север к базе «Север»
road_z(13, 70, 0)             # на юг к ПВЗ
fill(-12, Y - 1, -3, 12, Y - 1, 3, "smooth_stone")  # площадь поверх перекрёстка
fill(-3, Y - 1, -12, 3, Y - 1, 12, "smooth_stone")
fill(-3, Y - 1, -3, 3, Y - 1, 3, "stone_bricks")
for x in range(-250, 300, 24):
    if abs(x) > 16:
        lamp(x, -5); lamp(x, 5)

# ===================================================================
# 2. Склад Wildberries (большой распределительный центр)
#    x 30..120, z 12..72, фасад на север (к дороге)
# ===================================================================
X1, X2, Z1, Z2 = 30, 120, 14, 74
H = 18
# парковка/двор
fill(X1 - 6, Y - 1, 4, X2 + 14, Y - 1, Z2 + 6, "light_gray_concrete")
for x in range(X1 - 4, X2 + 12, 4):
    fill(x, Y - 1, 6, x, Y - 1, 11, "white_concrete")
# коробка здания
fill(X1, Y, Z1, X2, Y + H, Z2, "purple_concrete", "hollow")
fill(X1, Y - 1, Z1, X2, Y - 1, Z2, "polished_andesite")               # пол
fill(X1, Y + H, Z1, X2, Y + H, Z2, "light_gray_concrete")             # крыша
# мадженто-полосы по периметру
for yy in (Y + 4, Y + H - 2):
    fill(X1, yy, Z1, X2, yy, Z1, "magenta_concrete"); fill(X1, yy, Z2, X2, yy, Z2, "magenta_concrete")
    fill(X1, yy, Z1, X1, yy, Z2, "magenta_concrete"); fill(X2, yy, Z1, X2, yy, Z2, "magenta_concrete")
# окна-ленты
for (a, b) in [(X1 + 3, X2 - 3)]:
    fill(a, Y + 6, Z1, b, Y + 7, Z1, "purple_stained_glass")
    fill(a, Y + 6, Z2, b, Y + 7, Z2, "purple_stained_glass")
fill(X1, Y + 6, Z1 + 3, X1, Y + 7, Z2 - 3, "purple_stained_glass")
# вывеска WILDBERRIES (белые буквы на фиолетовом фасаде, над окнами)
sign_len = 11 * 6 - 1
sx = X1 + ((X2 - X1 + 1) - sign_len) // 2
text_wall_z("WILDBERRIES", sx, Y + 9, Z1 - 1, "white_concrete")
# логотип на крыше (виден с дрона)
text_ground("WB", (X1 + X2) // 2 - 22, (Z1 + Z2) // 2 - 13, "white_concrete", y=Y + H, scale=4)
# вход
fill((X1 + X2) // 2 - 3, Y, Z1, (X1 + X2) // 2 + 3, Y + 4, Z1, "glass")
fill((X1 + X2) // 2 - 1, Y, Z1, (X1 + X2) // 2 + 1, Y + 2, Z1, "air")
# погрузочные доки на востоке
for z in range(Z1 + 6, Z2 - 4, 10):
    fill(X2, Y, z, X2, Y + 4, z + 4, "air")
    fill(X2 + 1, Y - 1, z - 1, X2 + 3, Y - 1, z + 5, "yellow_concrete")
# внутри: стеллажи с коробками
for zr in range(Z1 + 5, Z2 - 4, 6):
    for xr in range(X1 + 6, X2 - 14, 22):
        fill(xr, Y, zr, xr + 16, Y + 6, zr + 1, "iron_bars")
        for yy in (Y, Y + 2, Y + 4, Y + 6):
            fill(xr, yy, zr, xr + 16, yy, zr + 1, "barrel")
# освещение
for x in range(X1 + 5, X2, 10):
    for z in range(Z1 + 5, Z2, 10):
        setblock(x, Y + H - 1, z, "glowstone")
# фургоны во дворе и у доков
truck(X2 + 4, Z1 + 6); truck(X2 + 4, Z1 + 26); truck(X2 + 4, Z1 + 46)
truck(X1 - 4, 5, facing_x=False) if False else None
for i, x in enumerate(range(X1, X1 + 60, 14)):
    truck(x, 5)

# ===================================================================
# 3. Пункт выдачи заказов WB (рядом со спавном, на юг)
# ===================================================================
PX1, PX2, PZ1, PZ2 = -14, 14, 40, 58
fill(PX1 - 3, Y - 1, PZ1 - 6, PX2 + 3, Y - 1, PZ2 + 3, "light_gray_concrete")
fill(PX1, Y, PZ1, PX2, Y + 7, PZ2, "purple_concrete", "hollow")
fill(PX1, Y - 1, PZ1, PX2, Y - 1, PZ2, "white_concrete")
fill(PX1 + 2, Y + 1, PZ1, PX2 - 2, Y + 4, PZ1, "glass")
fill(-1, Y, PZ1, 1, Y + 2, PZ1, "air")
fill(PX1, Y + 7, PZ1, PX2, Y + 7, PZ2, "magenta_concrete")
text_wall_z("WB", -5, Y + 9, PZ1, "purple_concrete")
fill(-6, Y + 8, PZ1, 6, Y + 16, PZ1, "white_concrete")
text_wall_z("WB", -5, Y + 9, PZ1 - 1, "purple_concrete")
fill(-6, Y + 8, PZ1 - 1, 6, Y + 16, PZ1 - 1, "air")
text_wall_z("WB", -5, Y + 9, PZ1 - 1, "purple_concrete")
# стойка выдачи и стеллажи
fill(PX1 + 2, Y, PZ1 + 6, PX2 - 2, Y, PZ1 + 6, "purple_concrete")
fill(PX1 + 2, Y + 1, PZ1 + 6, PX2 - 2, Y + 1, PZ1 + 6, "smooth_stone_slab")
for z in range(PZ1 + 9, PZ2 - 1, 3):
    fill(PX1 + 2, Y, z, PX2 - 2, Y + 4, z, "barrel")
for x in range(PX1 + 3, PX2, 5):
    setblock(x, Y + 6, (PZ1 + PZ2) // 2, "glowstone")
# примерочные
for i in range(3):
    fill(PX1 + 1, Y, PZ1 + 1 + i * 2, PX1 + 1, Y + 2, PZ1 + 1 + i * 2, "magenta_stained_glass")

# ===================================================================
# Военная база: общая функция
# ===================================================================
def watchtower(x, z):
    fill(x - 2, Y, z - 2, x + 2, Y + 10, z + 2, "stone_bricks", "hollow")
    fill(x - 3, Y + 11, z - 3, x + 3, Y + 11, z + 3, "spruce_planks")
    fill(x - 3, Y + 12, z - 3, x + 3, Y + 12, z + 3, "stone_brick_wall")
    fill(x - 2, Y + 12, z - 2, x + 2, Y + 12, z + 2, "air")
    fill(x - 3, Y + 15, z - 3, x + 3, Y + 15, z + 3, "dark_oak_planks")
    for (cx, cz) in [(x - 3, z - 3), (x + 3, z - 3), (x - 3, z + 3), (x + 3, z + 3)]:
        fill(cx, Y + 12, cz, cx, Y + 14, cz, "spruce_planks")
    setblock(x, Y + 14, z, "sea_lantern")
    # лестница внутрь
    fill(x - 1, Y + 1, z - 1, x - 1, Y + 10, z - 1, "ladder[facing=south]")
    fill(x - 1, Y + 11, z - 1, x - 1, Y + 11, z - 1, "air")
    setblock(x - 1, Y, z - 2, "air")


def barracks(x, z, w=20, d=9):
    fill(x, Y, z, x + w, Y + 5, z + d, "green_concrete", "hollow")
    fill(x, Y - 1, z, x + w, Y - 1, z + d, "spruce_planks")
    fill(x - 1, Y + 6, z - 1, x + w + 1, Y + 6, z + d + 1, "dark_oak_planks")
    for xx in range(x + 2, x + w - 1, 4):
        fill(xx, Y + 2, z, xx + 1, Y + 3, z, "glass")
        fill(xx, Y + 2, z + d, xx + 1, Y + 3, z + d, "glass")
        setblock(xx, Y, z + 1, "red_bed[facing=south,part=head]")
        setblock(xx, Y + 4, z + d // 2, "glowstone")
    fill(x + w // 2, Y, z + d, x + w // 2, Y + 1, z + d, "air")


def hangar(x, z, w=26, d=30, h=12):
    # полукруглый ангар по оси Z, открытый с юга (z+d)
    for dx in range(w + 1):
        t = abs(dx - w / 2) / (w / 2)
        hh = int(round(h * (1 - t * t) ** 0.5))
        fill(x + dx, Y, z, x + dx, Y + max(hh, 1), z, "light_gray_concrete")  # задняя стена
        fill(x + dx, Y + max(hh, 1), z, x + dx, Y + max(hh, 1), z + d, "cyan_terracotta")  # крыша
        if dx in (0, w):
            fill(x + dx, Y, z, x + dx, Y + max(hh, 1), z + d, "cyan_terracotta")
    fill(x + 1, Y - 1, z + 1, x + w - 1, Y - 1, z + d, "smooth_stone")
    for zz in range(z + 4, z + d, 8):
        setblock(x + w // 2, Y + h - 1, zz, "glowstone")


def helipad(xc, zc, r=7):
    for dx in range(-r, r + 1):
        for dz in range(-r, r + 1):
            if dx * dx + dz * dz <= r * r:
                fill(xc + dx, Y - 1, zc + dz, xc + dx, Y - 1, zc + dz, "gray_concrete")
    for dx in range(-r, r + 1):
        for dz in range(-r, r + 1):
            d2 = dx * dx + dz * dz
            if (r - 1) ** 2 <= d2 <= r * r:
                setblock(xc + dx, Y - 1, zc + dz, "yellow_concrete")
    text_ground("H", xc - 2, zc - 3, "white_concrete")


def sandbags(x1, z1, x2, z2):
    fill(x1, Y, z1, x2, Y + 1, z2, "sandstone")
    fill(x1, Y + 2, z1, x2, Y + 2, z2, "smooth_sandstone_slab")


def camo_net(x1, z1, x2, z2, y):
    import random
    rnd = random.Random(x1 * 7 + z1)
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            b = rnd.choice(["green_wool", "green_wool", "brown_wool", "moss_block"])
            setblock(x, y, z, b) if False else None
    # быстрее: полосы fill
    for i, x in enumerate(range(x1, x2 + 1, 2)):
        b = ["green_wool", "brown_wool", "moss_block", "green_wool"][i % 4]
        fill(x, y, z1, min(x + 1, x2), y, z2, b)
    for (cx, cz) in [(x1, z1), (x2, z1), (x1, z2), (x2, z2)]:
        fill(cx, Y, cz, cx, y - 1, cz, "spruce_fence")


def ammo_depot(x, z):
    fill(x, Y, z, x + 10, Y + 4, z + 8, "polished_andesite", "hollow")
    fill(x - 1, Y + 5, z - 1, x + 11, Y + 6, z + 9, "moss_block")  # обвалование
    fill(x + 2, Y, z + 1, x + 8, Y + 1, z + 7, "tnt")
    fill(x + 5, Y, z + 8, x + 5, Y + 2, z + 8, "iron_door[facing=south,half=lower]")
    setblock(x + 5, Y + 1, z + 8, "iron_door[facing=south,half=upper]")


def flag(x, z, color):
    fill(x, Y, z, x, Y + 12, z, "iron_bars")
    fill(x + 1, Y + 9, z, x + 5, Y + 12, z, color)


def launch_pad(x, z):
    fill(x - 2, Y - 1, z - 2, x + 2, Y - 1, z + 2, "yellow_concrete")
    fill(x - 1, Y - 1, z - 1, x + 1, Y - 1, z + 1, "black_concrete")


def pvo(x, z, auto):
    fill(x - 2, Y - 1, z - 2, x + 2, Y - 1, z + 2, "polished_blackstone")
    summon("dronesinminecraft:pvo", x + 0.5, Y, z + 0.5,
           "{AutoMode:%s,PersistenceRequired:1b}" % ("1b" if auto else "0b"),
           (255, 60, 60) if auto else (255, 200, 0))


# ===================================================================
# 4. База «Север» (x -70..70, z -260..-140), ворота на юг
# ===================================================================
BX1, BX2, BZ1, BZ2 = -70, 70, -260, -140
fill(BX1, Y - 1, BZ1, BX2, Y - 1, BZ2, "coarse_dirt")
# забор-стена
for (a, b, c, d) in [(BX1, BZ1, BX2, BZ1), (BX1, BZ2, BX2, BZ2), (BX1, BZ1, BX1, BZ2), (BX2, BZ1, BX2, BZ2)]:
    fill(a, Y, b, c, Y + 5, d, "stone_bricks")
    fill(a, Y + 6, b, c, Y + 6, d, "stone_brick_wall")
# ворота
fill(-4, Y, BZ2, 4, Y + 4, BZ2, "air")
fill(-4, Y + 6, BZ2, 4, Y + 6, BZ2, "air")
fill(-5, Y, BZ2 + 1, -5, Y + 8, BZ2 + 1, "stone_bricks"); fill(5, Y, BZ2 + 1, 5, Y + 8, BZ2 + 1, "stone_bricks")
fill(-5, Y + 8, BZ2 + 1, 5, Y + 8, BZ2 + 1, "stone_bricks")
fill(-4, Y + 7, BZ2 + 1, 4, Y + 7, BZ2 + 1, "yellow_concrete")
setblock(-3, Y, BZ2 + 3, "red_concrete"); fill(-3, Y + 1, BZ2 + 3, 3, Y + 1, BZ2 + 3, "white_concrete")  # шлагбаум
# КПП
fill(7, Y, BZ2 + 2, 11, Y + 4, BZ2 + 6, "green_concrete", "hollow")
fill(8, Y + 2, BZ2 + 2, 10, Y + 3, BZ2 + 2, "glass")
# плац и дорога внутри
fill(-4, Y - 1, BZ1 + 1, 4, Y - 1, BZ2 - 1, "gray_concrete")
fill(-20, Y - 1, -215, 20, Y - 1, -185, "gray_concrete")
text_ground("BASE 1", -17, -206, "white_concrete", scale=1)
# вышки по углам
for (tx, tz) in [(BX1 + 3, BZ1 + 3), (BX2 - 3, BZ1 + 3), (BX1 + 3, BZ2 - 3), (BX2 - 3, BZ2 - 3)]:
    watchtower(tx, tz)
# казармы
barracks(-62, -170); barracks(-62, -158 + -2)
barracks(36, -170); barracks(36, -158 + -2)
# штаб
fill(-15, Y, -250, 15, Y + 9, -230, "polished_andesite", "hollow")
fill(-15, Y - 1, -250, 15, Y - 1, -230, "polished_andesite")
fill(-14, Y + 3, -230, 14, Y + 4, -230, "glass")
fill(-14, Y + 7, -230, 14, Y + 7, -230, "glass")
fill(-1, Y, -230, 1, Y + 2, -230, "air")
fill(-15, Y + 9, -250, 15, Y + 9, -230, "smooth_stone")
fill(10, Y + 10, -245, 10, Y + 16, -245, "iron_bars")  # антенна
setblock(10, Y + 17, -245, "redstone_lamp[lit=true]")
flag(-20, -228, "white_concrete"); flag(-20, -228 + 0, "white_concrete")
fill(-19, Y + 11, -228, -15, Y + 12, -228, "white_concrete")
fill(-19, Y + 9, -228, -15, Y + 10, -228, "blue_concrete") if False else None
# ангары
hangar(-62, -255, w=26, d=30)
hangar(36, -255, w=26, d=30)
# вертолётные площадки / площадки запуска дронов
helipad(-40, -200); helipad(40, -200)
for i, x in enumerate(range(-30, 31, 10)):
    launch_pad(x, -180)
    summon("dronesinminecraft:drone", x + 0.5, Y, -180 + 0.5, "{PersistenceRequired:1b}", (0, 200, 255))
# склад боеприпасов
ammo_depot(-62, -215)
camo_net(48, -222, 62, -208, Y + 5)
for x in (50, 54, 58):
    summon("dronesinminecraft:shahed", x + 0.5, Y, -215 + 0.5, "{Rotation:[180f,0f]}", (255, 140, 0))
# ПВО базы: 4 автоматические по углам у вышек + 2 ручные у ворот
for (px, pz) in [(BX1 + 12, BZ1 + 12), (BX2 - 12, BZ1 + 12), (BX1 + 12, BZ2 - 12), (BX2 - 12, BZ2 - 12)]:
    pvo(px, pz, auto=True)
for px in (-12, 12):
    sandbags(px - 3, BZ2 - 6, px + 3, BZ2 - 6)
    pvo(px, BZ2 - 9, auto=False)

# ===================================================================
# 5. Аэродром / база «Восток» (x 170..300, z -70..70)
# ===================================================================
AX1, AX2, AZ1, AZ2 = 170, 300, -90, 90
fill(AX1, Y - 1, AZ1, AX2, Y - 1, AZ2, "coarse_dirt")
# сетчатый забор
for (a, b, c, d) in [(AX1, AZ1, AX2, AZ1), (AX1, AZ2, AX2, AZ2), (AX1, AZ1, AX1, AZ2), (AX2, AZ1, AX2, AZ2)]:
    fill(a, Y, b, c, Y + 3, d, "iron_bars")
fill(AX1, Y, -3, AX1, Y + 3, 3, "air")  # въезд с главной дороги
# взлётная полоса (с севера на юг), x 240..256
fill(240, Y - 1, AZ1 + 4, 256, Y - 1, AZ2 - 4, "black_concrete")
for z in range(AZ1 + 8, AZ2 - 8, 10):
    fill(248, Y - 1, z, 248, Y - 1, z + 5, "white_concrete")
fill(240, Y - 1, AZ1 + 4, 240, Y - 1, AZ2 - 4, "white_concrete")
fill(256, Y - 1, AZ1 + 4, 256, Y - 1, AZ2 - 4, "white_concrete")
for x in range(242, 255, 2):
    fill(x, Y - 1, AZ1 + 6, x, Y - 1, AZ1 + 12, "white_concrete")
    fill(x, Y - 1, AZ2 - 12, x, Y - 1, AZ2 - 6, "white_concrete")
text_ground("12", 243, AZ1 + 16, "white_concrete")
# огни полосы
for z in range(AZ1 + 6, AZ2 - 4, 8):
    setblock(239, Y - 1, z, "sea_lantern"); setblock(257, Y - 1, z, "sea_lantern")
# рулёжка
fill(185, Y - 1, -3, 240, Y - 1, 3, "gray_concrete")
# пусковые позиции шахедов (стартовые рампы под маскировочной сеткой)
for i, z in enumerate(range(-70, 71, 20)):
    fill(200, Y - 1, z - 3, 230, Y - 1, z + 3, "gray_concrete")
    fill(214, Y, z - 2, 216, Y, z + 2, "polished_andesite")
    camo_net(208, z - 4, 222, z + 4, Y + 5)
    summon("dronesinminecraft:shahed", 215.5, Y, z + 0.5, "{Rotation:[270f,0f]}", (255, 140, 0))
# ангары аэродрома
hangar(265, -80, w=26, d=30)
hangar(265, -20, w=26, d=30)
hangar(265, 40, w=26, d=30)
# диспетчерская вышка
fill(180, Y, 20, 188, Y + 16, 28, "white_concrete", "hollow")
fill(179, Y + 17, 19, 189, Y + 20, 29, "light_blue_stained_glass", "hollow")
fill(179, Y + 21, 19, 189, Y + 21, 29, "white_concrete")
setblock(184, Y + 22, 24, "redstone_lamp[lit=true]")
fill(184, Y, 28, 184, Y + 1, 28, "air")
# казармы и склад
barracks(178, 40); barracks(178, 55)
ammo_depot(178, -60)
flag(176, -20, "red_concrete")
text_ground("BASE 2", 178, -40, "white_concrete")
# ПВО аэродрома
for (px, pz) in [(AX1 + 8, AZ1 + 8), (AX2 - 8, AZ1 + 8), (AX1 + 8, AZ2 - 8), (AX2 - 8, AZ2 - 8), (236, 0)]:
    pvo(px, pz, auto=True)
sandbags(190, -12, 196, -12); pvo(193, -15, auto=False)

# ===================================================================
# 6. Полигон на западе (цели для дронов) x -260..-120
# ===================================================================
fill(-260, Y - 1, -60, -120, Y - 1, 60, "coarse_dirt")
text_ground("POLIGON", -232, -55, "white_concrete", scale=2)
# мишени: блоки-«танки», бункеры, обсидиановый бункер
for i, (tx, tz) in enumerate([(-200, -20), (-170, 15), (-150, -30), (-230, 30), (-140, 40)]):
    fill(tx - 3, Y, tz - 2, tx + 3, Y + 1, tz + 2, "green_concrete")
    fill(tx - 1, Y + 2, tz - 1, tx + 1, Y + 2, tz + 1, "green_concrete")
    fill(tx + 2, Y + 2, tz, tx + 5, Y + 2, tz, "polished_blackstone")
    setblock(tx - 3, Y, tz - 2, "black_concrete"); setblock(tx + 3, Y, tz - 2, "black_concrete")
    setblock(tx - 3, Y, tz + 2, "black_concrete"); setblock(tx + 3, Y, tz + 2, "black_concrete")
# обсидиановый бункер — проверить шахед (20% на обсидиан)
fill(-195, Y, 35, -181, Y + 5, 49, "obsidian", "hollow")
fill(-188, Y, 35, -188, Y + 2, 35, "air")
# бетонный бункер
fill(-245, Y, -45, -231, Y + 4, -33, "stone_bricks", "hollow")
fill(-246, Y + 5, -46, -230, Y + 5, -32, "moss_block")
# стрельбище ПВО: пара ручных ПВО
for px in (-130, -126):
    pvo(px, -50, auto=False)

# деревья вдоль дорог
for x in range(-110, 160, 18):
    if not (25 <= x <= 135) and abs(x) > 20:
        tree(x, -12); tree(x, 12)

# ===================================================================
# Итог: правила мира
# ===================================================================
pre = []
post = []

with open(sys.argv[1], "w") as f:
    for c in cmds:
        f.write(c + "\n")

# превью сверху
minx = min(x for x, z in top) - 5; maxx = max(x for x, z in top) + 5
minz = min(z for x, z in top) - 5; maxz = max(z for x, z in top) + 5
S = 2
img = Image.new("RGB", ((maxx - minx + 1) * S, (maxz - minz + 1) * S), PREVIEW_COLORS["grass"])
px = img.load()
for (x, z), (yy, name) in top.items():
    col = PREVIEW_COLORS.get(name, (200, 0, 200))
    shade = 0.75 + 0.25 * min(1.0, max(0.0, (yy - (Y - 1)) / 20))
    col = tuple(int(c * shade) for c in col)
    for i in range(S):
        for j in range(S):
            px[(x - minx) * S + i, (z - minz) * S + j] = col
for (x, z, color) in MARKERS:
    cx, cz = (x - minx) * S, (z - minz) * S
    for i in range(-3, 4):
        for j in range(-3, 4):
            if 0 <= cx + i < img.width and 0 <= cz + j < img.height and abs(i) + abs(j) <= 3:
                px[cx + i, cz + j] = color
img.save(sys.argv[2])
print(len(cmds), "commands;", len(MARKERS), "entities; bounds", minx, maxx, minz, maxz)
