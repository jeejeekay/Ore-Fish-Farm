"""The fish added in 1.10.0: Calorcanth, Desh Snapper, Oarstrum, Sturganium (the Sturgzinc's shape), Debris Snail, Slime Snail.
   python tools/fish_new.py        writes their shapes and textures (hand edits are overwritten)"""
import json, math, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from fishkit import Fish, Sharp, hexes, noise, pick, height, big_eye, cell

n1, n2, n3 = noise(201), noise(202), noise(203)
def soft(p, a=.18, b=.07): return (n1(*p, sc=1.4) - .5) * a + (n2(*p, sc=.5) - .5) * b


def calorcanth():
    f = Fish('calorcanth', 7.6, 2.4)
    f.box('snout', 14.0, 15.1, 6.3, 8.4, .85, 'front')
    f.box('head', 11, 14.0, 5.9, 9.3, 1.25, 'front')
    f.box('jaw', 11.4, 14.6, 5.2, 6.1, 1.0, 'front')
    f.box('body_front', 7.6, 11, 5.3, 9.9, 1.4, 'front')
    f.box('body_rear', 4.6, 7.6, 5.8, 9.4, 1.1, 'body')
    f.box('stalk', 2.4, 4.6, 6.5, 8.7, .75, 'body')
    f.box('tail_core', 0.6, 2.4, 7.0, 8.2, .4, 'tail')
    f.fin('tail', 0.2, 3.6, 4.4, 10.8, 'tail')
    f.fin('tail_tip', -1.2, .6, 6.8, 8.4, 'tail')
    f.fin('dorsal', 7.9, 10.6, 9.8, 12.2, 'front')
    f.box('lobe_top', 5.0, 6.0, 9.2, 10.2, .35, 'body')
    f.fin('dorsal_2', 3.2, 5.8, 9.6, 11.8, 'body')
    f.box('lobe_low', 4.4, 5.4, 4.8, 5.9, .35, 'body')
    f.fin('anal', 2.6, 5.2, 3.4, 5.5, 'body')
    f.pair('arm', 9.6, 10.6, 5.9, 6.7, 1.3, 2.1, 'front')          # lobed, arm-like fins
    f.wings('pectoral', 7.4, 10.4, 6.3, 2.1, 4.1, 'front', -22.5)
    f.pair('leg', 7.8, 8.6, 4.7, 5.5, .5, 1.1, 'front')
    f.sides('pelvic', 6.4, 8.4, 3.2, 5.0, .85, 'front', 22.5)
    skin = hexes('#33081f', '#470d2f', '#6a1534', '#8a1b3a', '#9e1f3f', '#b83145', '#cb4e4f', '#df6d5c')
    spotc = hexes('#e8a08a', '#f4c9ad')
    fin = hexes('#5a1132', '#7c1838', '#9e1f3f', '#c03c4a', '#df6d5c')
    def paint(p, n, part, s, t):
        h = height(f, part, p, n); z = soft(p)
        if part in ('tail', 'tail_tip', 'dorsal', 'dorsal_2', 'anal', 'pelvic', 'pectoral'):
            if part == 'tail':
                r = abs(p[1] - 7.6); w = 3.2 - .55 * abs(p[0] - 2.0) ** 1.3
                if r > w or (p[0] > 2.9 and r < 1.0): return None
                ray = int((p[1] + .15 * p[0]) * 2) % 2
            elif part == 'tail_tip':
                if abs(p[1] - 7.6) > .3 + .45 * (p[0] + 1.2): return None
                ray = 0
            elif part == 'dorsal':
                if p[1] > 12.3 - .42 * max(0, 10.6 - p[0]) ** 1.15 + (.0 if int(p[0] * 2) % 2 else .35) or p[0] > 10.2 and p[1] > 11.4: return None
                ray = int(p[0] * 2) % 2
            elif part in ('dorsal_2', 'anal'):
                c = (5.4, 9.8) if part == 'dorsal_2' else (4.9, 5.3)
                if math.hypot((p[0] - c[0]) * .9, (p[1] - c[1]) * 1.1) > 1.95: return None
                ray = int(math.degrees(math.atan2(p[1] - c[1], p[0] - c[0])) / 20) % 2
            elif part == 'pelvic':
                if (8.4 - p[0]) * .5 + (5.0 - p[1]) > 2.15: return None
                ray = int(p[1] * 2) % 2
            else:
                if abs(p[2] - 8) - 2.1 > 1.9 - .35 * abs(p[0] - 9.2) ** 1.4: return None
                ray = int(abs(p[2] - 8) * 2) % 2
            return pick(fin, .55 + z - .28 * ray)
        e = big_eye(f, part, 'head', p, n, 1, 1, dark=(232, 190, 110))
        if e: return e
        if part == 'head' and n[2] != 0 and abs(p[0] - 11.25) < .26 and p[1] < 8.8: return pick(skin, .12)      # gill edge
        if part == 'jaw': return pick(skin, .5 + z + .15 * (1 - h))
        if part == 'snout' and n[1] == 0 and n[0] >= 0 and p[1] < 6.8: return pick(skin, .08)
        tone = .22 + .5 * (1 - h) + z
        if n[1] > 0: tone = .15 + z
        if n[1] < 0: tone = .8 + z * .4
        if n[2] != 0 and part.startswith(('body', 'stalk')):
            fu = (p[0] * 1.0 + (.5 if int(p[1] * 1.0) % 2 else 0)) % 1                                         # big heavy scales
            if fu < .3: tone -= .12
        if n[1] >= 0 and part.startswith(('body', 'stalk')) and .2 < h and n3(p[0] * 2.4, p[1] * 2.4, p[2] * 2.4, sc=.8) > .74:
            return Sharp(spotc[1] if n3(p[0], p[1], 9, sc=.6) > .5 else spotc[0])                              # the coelacanth's white blotches
        return pick(skin, tone)
    f.paint = paint
    return f


def desh_snapper():
    f = Fish('desh_snapper', 7.2, 2.7)
    f.box('snout', 13.4, 14.9, 5.9, 8.0, .75, 'front')
    f.box('head', 10.6, 13.4, 5.6, 9.6, 1.1, 'front')
    f.box('body_front', 7.2, 10.6, 5.2, 10.4, 1.25, 'front')
    f.box('body_mid', 4.6, 7.2, 5.7, 9.8, 1.0, 'body')
    f.box('stalk', 2.7, 4.6, 6.7, 8.8, .6, 'body')
    f.fin('tail', .2, 2.9, 4.8, 10.8, 'tail')
    f.fin('dorsal', 7.2, 10.8, 10.2, 12.2, 'front')
    f.fin('dorsal_2', 3.8, 7.2, 9.0, 11.6, 'body')
    f.fin('anal', 4.2, 6.6, 4.0, 6.0, 'body')
    f.sides('pectoral', 7.4, 10.2, 6.3, 7.8, 1.3, 'front', 22.5)
    f.sides('pelvic', 7.6, 9.4, 3.8, 5.3, .6, 'front', 0, tilt=-22.5)
    red = hexes('#7a3045', '#9e4539', '#b25b3d', '#c77142', '#d68d4d', '#e2a85a', '#e9ba5d', '#f6dca0', '#fdf0cf')
    fin = hexes('#7a3045', '#93393f', '#9e4539', '#b8543c', '#c77142')
    def paint(p, n, part, s, t):
        h = height(f, part, p, n); z = soft(p, .14)
        if part == 'tail':
            if abs(p[1] - 7.8) < (1.5 - p[0]) * .9: return None
            if abs(p[1] - 7.8) > 1.15 + (2.9 - p[0]) * .95: return None
            return pick(fin, .6 + z - (.4 if p[0] < .75 or abs(p[1] - 7.8) > .75 + (2.9 - p[0]) * .9 else 0))
        if part == 'dorsal':                                                    # spiny front
            spike = int(p[0] * 2) % 2 == 0
            if p[1] > 12.3 - .3 * abs(p[0] - 9.0) - (0 if spike else .9): return None
            return pick(fin, .2 if spike else .6 + z)
        if part == 'dorsal_2':                                                  # soft rounded back half
            if p[1] > 11.7 - .16 * (p[0] - 5.4) ** 2 or p[1] < 8.7: return None
            return pick(fin, .5 + z - (.25 if int(p[0] * 2) % 2 else 0) - (.25 if p[1] > 11.1 else 0))
        if part == 'anal':
            if p[1] < 4.0 + abs(p[0] - 4.9) * .75: return None
            return pick(fin, .5 + z)
        if part == 'pectoral':
            if p[1] > 7.9 - (10.2 - p[0]) * .1 or p[1] < 6.3 + (10.2 - p[0]) * .28: return None
            return pick(red, .5 + z)
        if part == 'pelvic':
            if (9.4 - p[0]) * .8 + (5.3 - p[1]) > 1.9: return None
            return pick(fin, .55 + z)
        e = big_eye(f, part, 'head', p, n, 1, 2, dark=(34, 12, 18))
        if e: return e
        if part == 'head' and n[2] != 0 and p[0] < 11.1 and p[1] < 9.0: return pick(red, .1 + z)                      # gill cover
        if part == 'snout' and (n[2] != 0 and p[0] > 13.8 or n[0] > 0) and 6.3 < p[1] < 6.9: return Sharp((104, 38, 48))            # mouth
        tone = .12 + .8 * (1 - h) ** 1.15 + z
        if n[1] > 0: tone = .1 + z
        if n[1] < 0: tone = .95 + z * .3
        if n[2] != 0 and part in ('body_front', 'body_mid') and h > .3 and int((p[1] + p[0] * .25) * 2) % 2: tone -= .07   # faint scale rows
        return pick(red, tone)
    f.paint = paint
    return f


def oarstrum():
    f = Fish('oarstrum', 7.6, 1.8)
    f.box('snout', 14.6, 15.5, 6.5, 7.8, .45, 'front')
    f.box('head', 12.8, 14.6, 6.2, 8.8, .62, 'front')
    f.box('body_1', 10.2, 12.8, 6.3, 8.6, .55, 'front')
    f.box('body_2', 7.6, 10.2, 6.4, 8.5, .5, 'front')
    f.box('body_3', 4.6, 7.6, 6.5, 8.3, .45, 'body')
    f.box('body_4', 1.8, 4.6, 6.7, 8.1, .35, 'body')
    f.box('tail', -.8, 1.8, 6.95, 7.75, .22, 'tail')
    f.fin('crest', 10.6, 14.4, 8.6, 12.8, 'front')                               # the oarfish's plume, in ostrum pink
    f.fin('mane_f', 7.6, 12.6, 8.4, 9.6, 'front')
    f.fin('mane_b', 1.8, 7.6, 8.0, 9.2, 'body')
    f.fin('mane_t', -.8, 1.8, 7.7, 8.5, 'tail')
    f.sides('oar', 8.0, 12.6, 2.6, 6.5, .5, 'front', 0, tilt=-22.5)              # two long rays with a paddle at the end
    silver = hexes('#42313d', '#553e4b', '#775360', '#925e64', '#a86c73', '#bf7a82', '#d0919a')     # Ad Astra's ostrum
    red = hexes('#925e64', '#b0696f', '#c4747c', '#e09a98', '#ffd0c0')
    def paint(p, n, part, s, t):
        h = height(f, part, p, n); z = soft(p, .14)
        if part == 'crest':
            for k, (bx, tx, ty) in enumerate(((14.1, 13.4, 12.8), (13.4, 12.0, 12.3), (12.7, 10.9, 11.3))):     # three swept rays, wider at the tips
                q = (p[1] - 8.6) / (ty - 8.6)
                if 0 <= q <= 1 and abs(p[0] - (bx + (tx - bx) * q ** 1.3)) < .34 + (.22 if q > .75 else 0): return Sharp(red[4 if q > .75 else 2 if k % 2 else 3])
            if p[1] < 9.4 and p[0] < 14.3: return pick(red, .45 + z)
            return None
        if part.startswith('mane'):
            top = {'mane_f': 9.55, 'mane_b': 9.15, 'mane_t': 8.4}[part]
            if p[1] > top - (.5 if int(p[0] * 2) % 2 else 0): return None
            return pick(red, .35 + z + (.25 if int(p[0] * 2) % 2 else .1))
        if part == 'oar':
            q = (6.5 - p[1]) / 3.9; x = 12.4 - 3.2 * q ** 1.25
            if q > .74: return Sharp(red[4]) if math.hypot(p[0] - 8.9, (p[1] - 3.1) * 1.3) < .8 else None
            return Sharp(red[2]) if abs(p[0] - x) < .42 else None
        e = big_eye(f, part, 'head', p, n, 1, 1, dark=(40, 20, 32))
        if e: return e
        if part == 'snout' and (n[2] != 0 and p[0] > 14.9 or n[0] > 0) and p[1] < 7.0: return pick(silver, .1)
        if part == 'tail' : return pick(silver, .45 + z)
        tone = .5 + .35 * (1 - h) + z
        if n[1] > 0: tone = .3 + z
        if n[1] < 0: tone = .9
        if n[2] != 0 and part.startswith('body'):
            if (p[0] * .5 - p[1] * .35) % 1 < .3 and h > .2: return pick(silver, .2 + z)                        # slanting dark bars
            if abs(h - .45) < .13: tone += .15
        return pick(silver, tone)
    f.paint = paint
    f.scale = 23
    return f


def from_shape(name, shape, joint=8, tail=3.7):
    """An existing shape with its own UV layout, for a new texture."""
    m = json.load(open(f'common/src/main/fishmodels/fish_category/{shape}.json'))
    f = Fish(name, joint, tail); TS = 32; k = TS / 16
    for i, e in enumerate(m['elements']):
        r = e.get('rotation')
        f.els.append(dict(name=e['name'], a=np.array(e['from'], float), b=np.array(e['to'], float), group='body', rot=r, like=None, glow=None, mirror=False,
                          faces=list(e['faces']), uv={q: [int(round(c * k)) for c in v['uv']] for q, v in e['faces'].items()}))
    f.TS = TS; f.pack = lambda: f
    return f


def sturganium():
    f = from_shape('sturganium', 'sturgzinc')
    dark = hexes('#0f1a14', '#17281c', '#203826', '#2c4d31', '#3d6a3d', '#5b9150', '#8fc872', '#c9f2a4')
    glow = hexes('#00a016', '#00df00', '#38ff38', '#b7ffb7')
    from PIL import Image
    old = np.asarray(Image.open('common/src/main/resources/assets/orefishfarm/textures/item/fish/sturgzinc.png').convert('RGBA'))
    def paint(p, n, part, s, t):
        h = height(f, part, p, n); z = soft(p, .16)
        if part.startswith('scute'): return Sharp(glow[2 if n[1] > 0 else 1])
        if part in ('tail', 'dorsal', 'pelvic', 'pectoral', 'barbels'):
            if part == 'tail' and int((p[1] + p[0]) * 2) % 3 == 0: return pick(glow, .1)
            return pick(dark, .35 + z)
        e = big_eye(f, part, 'head', p, n, 0, 1, dark=(214, 255, 190))
        if e: return e
        if part == 'snout' and (n[2] != 0 or n[0] > 0) and p[1] < 7.2 and p[1] > 6.95: return pick(dark, .05)
        if part == 'snout': return pick(dark, .45 + .4 * (1 - h) + z)
        tone = .14 + .5 * (1 - h) + z
        if n[1] > 0: tone = .1 + z
        if n[1] < 0: return pick(dark, .85 + z)
        if n[2] != 0:
            if part != 'head' and n3(p[0] * 2.2, p[1] * 2.2, 3, sc=.8) > .7 and h > .35: return Sharp(glow[1 if n3(p[0], p[1], 5, sc=.5) > .5 else 0])   # glowing mutant patches
            if h < .3: tone = .82 + z
        return pick(dark, tone)
    f.paint = paint
    draw = f.draw
    def masked(*a, **k):
        draw(*a, **k); f.img[old[..., 3] == 0] = 0; return f
    f.draw = masked
    return f


NEW = [calorcanth, desh_snapper, oarstrum, sturganium]


def snail(kind):
    """The snails share one shape (snail.json) with a texture each."""
    import fish_mockups
    f = fish_mockups.snail_d3(kind, 'bead'); f.name = kind + '_snail'; f.texture = 'debris_snail'
    return f


def sprite(f, size=16, angle=42):
    """A first item sprite: the fish side-on, head to the lower left like vanilla's fish, shrunk to 16x16 by the
    commonest colour of each cell, with a dark outline of its own colours."""
    from PIL import Image
    import colorsys
    snail = 'snail' in f.name
    im = f.render(0, 0, scale=40, size=(900, 900), centre=(8, 7.8, 8)).transpose(Image.FLIP_LEFT_RIGHT)
    if not snail: im = im.rotate(angle, resample=Image.NEAREST, expand=True)
    im = im.crop(im.getbbox()); w, h = im.size; k = max(w, h) / 14.0
    cv = Image.new('RGBA', (int(k * 14), int(k * 14))); cv.paste(im, ((cv.width - w) // 2, cv.height - h if snail else (cv.height - h) // 2)); a = np.asarray(cv)
    out = np.zeros((16, 16, 4), np.uint8)
    for y in range(14):
        for x in range(14):
            c = a[int(y * k):int((y + 1) * k), int(x * k):int((x + 1) * k)].reshape(-1, 4); m = c[:, 3] > 60
            if m.mean() < .42: continue
            q, n = np.unique(c[m][:, :3] // 12, axis=0, return_counts=True)
            pickc = c[m][(c[m][:, :3] // 12 == q[n.argmax()]).all(1)][:, :3].mean(0)
            out[y + 1, x + 1] = [*pickc.astype(int), 255]
    solid = out[..., 3] > 0; res = out.copy()
    for y in range(16):
        for x in range(16):
            if solid[y, x]: 
                res[y, x, :3] = np.clip(out[y, x, :3].astype(float) * 1.08, 0, 255)
                if any(not (0 <= y + dy < 16 and 0 <= x + dx < 16) or not solid[y + dy, x + dx] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))): res[y, x, :3] = (out[y, x, :3] * .6).astype(int)
    return Image.fromarray(res)


if __name__ == '__main__':
    from PIL import Image
    A = 'common/src/main/resources/assets/orefishfarm'
    import fish_mockups as M
    fish = [make() for make in NEW] + [snail('debris'), snail('slime')]
    for name, make in (('anglowfish', lambda: M.angler('ball')), ('lazulionfish', M.lazulionfish), ('dorado', M.bull_mahi), ('red_lampfish', M.lampfish_a), ('sea_brass', M.brass_c), ('stonefish', lambda: M.stonefish2('b2')), ('shardine', lambda: M.icefish('shardine'))):
        f = make(); f.name = f.texture = name; fish.append(f)
    for f in fish:
        f.draw()
        Image.fromarray(f.img).save(f'{A}/textures/item/fish/{f.name}.png')
        if f.name not in ('sturganium', 'slime_snail'):
            json.dump(f.model(), open(f'common/src/main/fishmodels/fish_category/{"snail" if "snail" in f.name else f.name}.json', 'w'), indent=1)
        shape = 'snail' if 'snail' in f.name else 'sturgzinc' if f.name == 'sturganium' else f.name
        for part in (('', '_tail') if shape == 'snail' else ('', '_front', '_tail')):
            json.dump({'parent': f'orefishfarm:fish_category/{shape}{part}', 'textures': {'t': f'orefishfarm:item/fish/{f.name}', 'particle': f'orefishfarm:item/fish/{f.name}'}}, open(f'{A}/models/fish/{f.name}{part}.json', 'w'), indent=2)
        for d in ('', 'fish_bucket/', 'fish_bucket_fish/'):
            json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'orefishfarm:item/{d}{f.name}'}}, open(f'{A}/models/item/{d}{f.name}.json', 'w'), indent=2)
        if '--sprites' in sys.argv and f.name not in ('dorado', 'red_lampfish', 'sea_brass', 'stonefish'): sprite(f).save(f'{A}/textures/item/{f.name}.png')
        print(f.name, f.TS)
