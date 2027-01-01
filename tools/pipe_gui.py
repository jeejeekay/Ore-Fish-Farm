#!/usr/bin/env python3
"""Draws the pipe screen: textures/gui/pipe_screen.png (512x256). Looking into a pipe: water with dark round sides and a
black rim, over a plain inventory panel. Lists, buttons and fish slots are drawn by PipeScreen. At x 332: a fish slot the
network doesn't have yet. Run from the repository root (needs Pillow). Must match PipeMenu (W, H, INV_X, INV_Y).
"""
import random
from PIL import Image

W, H, TUBE, INV_X, INV_Y = 330, 246, 152, 84, 164


def h(s, a=255):
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4)) + (a,)


BANDS = [h(c) for c in ("4a93bd", "3f83ae", "35739d", "2c638b", "245378")]
RIM = [h("050507"), h("3a3a42"), h("1b1b20")]
im = Image.new("RGBA", (512, 256))
p = im.load()
rnd = random.Random(3)

for y in range(TUBE):
    for x in range(W):
        side = abs(x - W / 2) / (W / 2)
        light = 1 - max(0, side - .55) / .45 * .78
        light = round(light * 7 + ((x + y) % 2) * .45) / 7  # a few steps, mixed in a checker where they meet
        c = tuple(max(6, min(255, int(v * light))) for v in BANDS[y * 5 // TUBE][:3]) + (255,)
        d = min(y, TUBE - 1 - y, x, W - 1 - x)
        p[x, y] = RIM[d] if d < 3 else c
for _ in range(26):  # glints
    x, y = rnd.randint(40, W - 50), rnd.randint(8, TUBE - 8)
    for k in range(rnd.randint(3, 9)):
        p[x + k, y] = tuple(int(v + (255 - v) * .16) for v in p[x + k, y][:3]) + (255,)

x0, x1, y0 = INV_X - 8, INV_X - 8 + 176, TUBE - 1
for y in range(y0, H):
    for x in range(x0, x1):
        d = min(x - x0, x1 - 1 - x, H - 1 - y, y - y0)
        lit = (y == y0 + 1 or x == x0 + 1) and x < x1 - 2
        p[x, y] = h("000000") if d == 0 else h("ffffff" if lit else "555555") if d == 1 else h("c6c6c6")
for row in range(4):
    for col in range(9):
        sx, sy = INV_X - 1 + col * 18, INV_Y - 1 + (row * 18 if row < 3 else 58)
        for y in range(18):
            for x in range(18):
                p[sx + x, sy + y] = h("ffffff" if x == 17 or y == 17 else "373737" if x == 0 or y == 0 else "8b8b8b")
for y in range(3, 15):
    for x in range(3, 15):
        if (x + y) % 4 == 0:
            p[332 + x, y] = h("0c1f2b")
im.save("common/src/main/resources/assets/orefishfarm/textures/gui/pipe_screen.png")
