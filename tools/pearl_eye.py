#!/usr/bin/env python3
"""The Pearl-eye (1.11.0): a barreleye of the void. Blimp-shaped, the top of its head a see-through dome with two pearl
eyes floating in it; near black, a row of lights along its side and teal fins ("Lantern", Jake's pick). Writes its shape
and its texture. Run from the repository root; its icons are in fish_icons.py.
"""
import json
import math
import os
import sys
from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
from fishkit import Fish, Sharp, hexes

BODY = hexes('#0f0c1a', '#191428', '#261f3c', '#372d55')
FIN = hexes('#15303a', '#1f4a50', '#2f6e6c', '#63ccb5')
# Much lighter than they look in the game: side shading and the void liquid take about half of it.
PEARL = hexes('#0c4a46', '#1d8577', '#3cc4a8', '#6fe8cc', '#a6fbe6', '#d2fff4', '#ffffff')
DOME = hexes('#b2aad6', '#d4cef0', '#f3f0fc')
LIGHT, LIGHT2 = hexes('#a4ecd6', '#2b8577')
SHINE, SHINE2 = hexes('#c4ffec', '#46c4a8')     # the same lights, lit
INSIDE, INSIDE2 = hexes('#16323a', '#235552')    # under and behind the floating eyes
MOUTH = hexes('#07050e')[0]
HW, TOP, BOT, FLOOR = 1.9, 9.3, 4.5, 6.5         # half width, back, belly, bottom of the dome


def pearl_eye():
    f = Fish('pearl_eye', 9.6, 1.6)
    f.pair('lens', 10.45, 12.2, 7.1, 8.75, .2, 1.65, 'front', glow=True)     # full bright; before the dome, which is laid over them
    f.box('body', 6.2, 9.6, BOT, TOP, HW, 'body')
    f.box('back', 6.6, 9.6, TOP, TOP + .5, HW - .7, 'body', skip=('down',))
    f.box('belly', 6.4, 11.0, BOT - .5, BOT, HW - .7, 'body', skip=('up',))
    f.box('rear', 3.9, 6.2, BOT + .5, TOP - .45, HW - .4, 'body')
    f.box('rear2', 2.1, 3.9, BOT + 1.2, TOP - 1.1, HW - .85, 'body')
    f.box('stalk', .8, 2.1, 6.2, 7.7, .55, 'body')
    f.box('jaw', 9.6, 13.5, BOT + .2, FLOOR, HW - .12, 'front')
    f.box('snout', 13.5, 14.8, BOT + .7, FLOOR - .1, 1.05, 'front')
    f.box('dome', 9.6, 13.1, FLOOR, TOP - .05, HW - .08, 'front', skip=('down', 'west'))
    f.box('dome_top', 9.6, 12.2, TOP - .05, TOP + .45, HW - .75, 'front', skip=('down', 'west'))
    f.box('dome_front', 13.1, 14.2, FLOOR - .1, TOP - .95, HW - .6, 'front', skip=('down', 'west'))
    f.wings('pectoral', 8.0, 10.4, 5.7, HW - .05, HW + 2.8, 'body', -22.5)
    f.sides('pelvic', 4.6, 7.4, 1.9, BOT + .3, .9, 'body', tilt=22.5)
    f.fin('dorsal', 2.9, 5.2, TOP - .9, TOP + 1.0, 'body')
    f.fin('anal', 2.6, 4.6, BOT - .6, BOT + 1.3, 'body')
    f.fin('tail', -1.8, 1.1, 4.1, 9.8, 'tail')

    for part, x0, x1, y0, y1, hw, group in (('body', 6.2, 9.6, BOT, TOP, HW, 'body'), ('rear', 3.9, 6.2, BOT + .5, TOP - .45, HW - .4, 'body'),
                                            ('rear2', 2.1, 3.9, BOT + 1.2, TOP - 1.1, HW - .85, 'body'), ('jaw', 9.6, 13.5, BOT + .2, FLOOR, HW - .12, 'front'),
                                            ('snout', 13.5, 14.8, BOT + .7, FLOOR - .1, 1.05, 'front')):
        f.sides('lit_' + part, x0, x1, y0, y1, hw + .02, group, glow=True)      # its lights, full bright, a hair outside the skin
    f._add('lit_nose', (14.82, BOT + .7, 8 - 1.05), (14.82, FLOOR - .1, 8 + 1.05), 'front', ['east'], glow=True)

    def ray(v, tip, alpha):
        return Sharp((FIN[3] if tip else FIN[1] if int(v * 2) % 2 else FIN[2]) + (alpha,))

    def paint(p, n, part, s, t):
        side = n[2] != 0
        if part.startswith('lit_'):
            if part in ('lit_snout', 'lit_nose'): return Sharp(SHINE) if (side and p[0] > 14.3 or n[0] > 0 and abs(p[2] - 8) > .55) and p[1] > FLOOR - .6 else None
            return Sharp(SHINE if int(p[0] * 2) % 3 == 0 else SHINE2) if abs(p[1] - (BOT + 1.25)) < .25 and int(p[0] * 2) % 3 < 2 else None
        if part == 'lens':
            if n[1] > 0: return Sharp(PEARL[6] if s < .4 and t < .4 else PEARL[5] if .3 < s < .7 and .3 < t < .7 or s < .7 and t < .7 else PEARL[4])
            if n[1] < 0: return Sharp(PEARL[1])
            return Sharp(PEARL[6] if s < .4 and t < .34 else PEARL[4] if t < .34 else PEARL[3] if t < .67 else PEARL[2])
        if part.startswith('dome'):
            edge = p[1] > TOP + .05 or part == 'dome' and p[1] > TOP - .5 and p[0] > 12 or p[0] > 13.9
            return Sharp(DOME[2 if n[1] > 0 or edge else 1 if p[1] > 8 else 0] + (64 if n[1] > 0 or edge else 24,))
        if part == 'tail':
            d = abs(p[1] - 6.95)
            return None if d < (-.3 - p[0]) * 1.2 or d > 2.9 else ray(p[1], d > 2.3 or p[0] < -1.3, 225)
        if part == 'pectoral':
            o, e = abs(p[2] - 8) - HW, .9 * abs(p[0] - 9.4)
            return None if o > 2.75 - e else ray(p[0], o > 2.0 - e, 215)
        if part == 'pelvic':
            q = max(0, (BOT + .3 - p[1]) / (BOT - 1.6))
            return None if p[0] > 7.3 - 1.5 * q or p[0] < 4.6 + (1 - q) * 1.4 else ray(p[0], q > .75, 215)
        if part == 'dorsal':
            e = TOP + 1.0 - max(0, p[0] - 3.9) * 1.3
            return None if p[1] > e else ray(p[0], p[1] > e - .5, 225)
        if part == 'anal':
            e = BOT - .6 + max(0, p[0] - 3.4) * 1.3
            return None if p[1] < e else ray(p[0], p[1] < e + .5, 225)
        if part == 'snout':
            if (side and p[0] > 13.9 or n[0] > 0) and p[1] < BOT + 1.25: return Sharp(MOUTH)
            if (side and p[0] > 14.3 or n[0] > 0 and abs(p[2] - 8) > .55) and p[1] > FLOOR - .6: return Sharp(LIGHT)   # nostrils
        if part == 'jaw' and n[1] > 0: return Sharp(INSIDE2 if abs(p[2] - 8) < .5 else INSIDE)
        if part == 'body' and n[0] > 0: return Sharp(INSIDE)
        h = 0 if n[1] > 0 else 1 if n[1] < 0 else max(0, min(1, (TOP - p[1]) / (TOP - BOT) + .07 * math.sin(p[0] * 1.9 + .6)))
        if side and part != 'snout' and abs(p[1] - (BOT + 1.25)) < .25 and int(p[0] * 2) % 3 < 2:
            return Sharp(LIGHT if int(p[0] * 2) % 3 == 0 else LIGHT2)
        if side and part == 'body' and p[0] > 9.0: return Sharp(BODY[0])      # gill edge
        return Sharp(BODY[0] if h < .3 else BODY[1] if h < .6 else BODY[2] if h < .82 else BODY[3])
    f.paint = paint
    return f


if __name__ == '__main__':
    f = pearl_eye().draw()
    Image.fromarray(f.img).save('common/src/main/resources/assets/orefishfarm/textures/item/fish/pearl_eye.png')
    with open('common/src/main/fishmodels/fish_category/pearl_eye.json', 'w') as out:
        json.dump(f.model(), out, indent=1)
