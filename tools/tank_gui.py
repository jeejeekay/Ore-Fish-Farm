"""Draws the tank screen: textures/gui/tank_screen_<look>.png, the aquarium itself (glass, light, sand, wooden base)
over a plain inventory panel. Run from the repository root (needs Pillow).

The liquid is see-through here: AquariumScreen draws it under this picture in the habitat's own colour. The picture shows
four rows of fish; for fewer, the screen leaves out rows of water. Rows of the picture: 0 lid air, WATER water,
FLOOR sand, BASE wood, INV inventory. Right of x 194: loose parts (see the end). Must match AquariumScreen and AquariumMenu.
"""
import math
import random
from PIL import Image

RES = "common/src/main/resources/assets/orefishfarm/textures/"
W, WATER, ROWS = 194, 20, 4
FLOOR = WATER + ROWS * 18
BASE = FLOOR + 11
INV = BASE + 30
H = INV + 100


def h(s, a=255):
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4)) + (a,)


LOOK = dict(
    water=dict(air="bcd6de", line="a9e3f4", sand=("e6d6a2", "d3bf87", "b9a26c"), stone=("8d9296", "6b7074")),
    lava=dict(air="d9b9a6", line="ffe08a", sand=("5c4a48", "473836", "33282a"), stone=("8d9296", "2a2226")),
    void=dict(air="b3a9c9", line="8f6fd0", sand=("e4e2ac", "cfcd94", "b0ad78"), stone=("8d9296", "6b7074")))
WOOD = [h(x) for x in ("24150b", "3d2614", "573619", "6e4722", "85592c", "a4733c")]
RIM, RIM2, INK = h("e4f0f3"), h("9fb8c2"), h("14232c")


def draw(kind):
    look, r = LOOK[kind], random.Random(4)
    im = Image.new("RGBA", (256, 256))
    p = im.load()

    def light(x, y, k):
        a = max(p[x, y][3], int(k * 255))
        p[x, y] = (255, 255, 255, a) if p[x, y][3] < 200 else p[x, y]

    # inside the glass
    if kind == "water":
        for x0 in (24, 31, 88, 128, 134):
            for y in range(WATER - 2, FLOOR - 14):
                for w in range(5):
                    light(x0 + w + (y - WATER) // 3, y, .055)
    if kind == "lava":
        for _ in range(26):
            x, y, n = r.randint(4, 165), r.randint(WATER, FLOOR - 3), r.randint(4, 11)
            for k in range(n):
                p[min(x + k, W - 4), y] = h("f7b04a", 190)
    if kind == "void":
        for _ in range(60):
            p[r.randint(4, W - 5), r.randint(WATER, FLOOR)] = h(r.choice(("7ff0d0", "c7a6ff", "5f49a0", "5f49a0")))
    for j in range(ROWS + 1):  # small marks where the fish's places meet
        for i in range(10):
            x, y = 7 + i * 18, WATER + j * 18
            for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
                if WATER - 3 < y + dy <= FLOOR:
                    light(x + dx, y + dy, .34)
    for x in range(W):
        for y in range(WATER - 2):
            p[x, y] = h(look["line"] if y == WATER - 3 else look["air"]) if y < WATER - 2 else p[x, y]
        top = FLOOR + 2 + round(1.4 * math.sin(x / 13) + math.sin(x / 5.3) * .6)
        for y in range(top, BASE):
            p[x, y] = h(look["sand"][0 if y == top else 2 if r.random() < .13 else 1])
    if kind == "water":
        for x0, n in ((13, 9), (17, 6), (64, 7), (118, 10), (122, 6), (150, 7)):
            for k in range(n):
                x = x0 + (k // 2) % 2
                p[x, BASE - 5 - k] = h("4f9a4a" if k % 3 else "78bf5e")
                if k % 3 == 1:
                    p[x + (1 if k % 2 else -1), BASE - 5 - k] = h("3a7a40")
    for x0, w in ((38, 7), (92, 9), (140, 6)):
        for x in range(w):
            for y in range(4):
                if y or 0 < x < w - 1:
                    p[x0 + x, BASE - 7 + y] = h(look["stone"][0 if y == 0 else 1])
    for y in range(BASE):  # the glass
        for x in range(W):
            d = min(x, W - 1 - x, y)
            if d < 3:
                p[x, y] = (0, 0, 0, 0) if y == 0 and x in (0, W - 1) else (INK, RIM, RIM2)[d]

    # the wooden base
    for y in range(BASE, INV):
        for x in range(W):
            d, k = min(x, W - 1 - x), y - BASE
            q, plank = (k - 3) % 9, (k - 3) // 9
            if d == 0 or k == 2:
                c = WOOD[0]
            elif k < 2:
                c = h("fff6d8" if k == 0 else "e9dcb6")
            elif d == 1:
                c = WOOD[5] if x < W / 2 else WOOD[2]
            else:
                c = WOOD[1] if q == 8 else WOOD[4] if q == 0 else WOOD[2] if (x * 7 + plank * 53) % 97 < 1 else WOOD[3]
            p[x, y] = c
    for _ in range(26):
        x, y = r.randint(4, W - 20), r.randint(BASE + 4, INV - 3)
        for k in range(r.randint(4, 14)):
            if (y - BASE - 3) % 9 not in (0, 8) and x + k < W - 3:
                p[x + k, y] = WOOD[2]

    # the inventory under a flat line
    for y in range(INV, H):
        for x in range(W):
            d = min(x, W - 1 - x, H - 1 - y, y - INV)
            c = h("000000") if d == 0 else h("c6c6c6")
            if d == 1:
                c = h("ffffff") if (y == INV + 1 or x == 1) and x < W - 2 and y < H - 2 else h("555555")
            p[x, y] = (0, 0, 0, 0) if y == H - 1 and x in (0, W - 1) else c

    def frame(x0, y0, w, hh, tl, br, fill):
        for y in range(hh):
            for x in range(w):
                p[x0 + x, y0 + y] = br if x == w - 1 or y == hh - 1 else tl if x == 0 or y == 0 else fill
    for i in range(9):
        for j in range(3):
            frame(7 + i * 18, INV + 14 + j * 18, 18, 18, h("373737"), h("ffffff"), h("8b8b8b"))
        frame(7 + i * 18, INV + 72, 18, 18, h("373737"), h("ffffff"), h("8b8b8b"))

    # loose parts: a wood slot (200,0); the breeding button (200,20), lit (200,40); scroll knob (220,0); its groove
    # (232,0, 72 high); the food jar full (200,60) and empty (200,80); the energy bar empty (220,20) and full (220,40)
    frame(200, 0, 18, 18, WOOD[0], WOOD[4], WOOD[1])
    for y0, fill in ((20, WOOD[4]), (40, WOOD[5])):
        for y in range(18):
            for x in range(18):
                e = min(x, 17 - x, y, 17 - y)
                p[200 + x, y0 + y] = WOOD[0] if e == 0 else (h("c08d50") if x == 1 or y == 1 else WOOD[2]) if e == 1 else fill
    for y in range(15):
        for x in range(10):
            e = min(x, 9 - x, y, 14 - y)
            p[220 + x, y] = RIM if e == 0 else RIM2 if y % 3 else h("6f8b97")
    for y in range(72):
        for x in range(14):
            p[232 + x, y] = h("0c2230", 150) if x in (0, 13) or y in (0, 71) else h("0c2230", 90)
    jar = Image.open(RES + "item/fish_food.png").convert("RGBA").crop((0, 0, 16, 16))
    im.paste(jar, (200, 60))
    for y in range(16):
        for x in range(16):
            a, b, c, d = jar.getpixel((x, y))
            if d:
                v = (a * 3 + b * 6 + c) // 10
                p[200 + x, 80 + y] = (v, v, v, 105)
    for y0, full in ((20, False), (40, True)):
        for y in range(18):
            for x in range(8):
                e = min(x, 7 - x, y, 17 - y)
                p[220 + x, y0 + y] = WOOD[0] if e == 0 else h("ffcf4a" if x < 4 else "f09a28") if full else h("1b1410")
    im.save(RES + "gui/tank_screen_" + kind + ".png")


for k in LOOK:
    draw(k)
