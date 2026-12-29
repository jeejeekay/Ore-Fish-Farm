"""Mockups, 2026-12-29 (not in the mod): three looks each for the glowstone, lapis and emerald fish, and new looks for the
Dorado, the Red Lampfish and the Sea Brass. Jake picks; a picked one moves to its own maker."""
import math, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from fishkit import Fish, Sharp, hexes, noise, pick, height, big_eye, cell

n1, n2, n3 = noise(301), noise(302), noise(303)
def nz(p, a=.14, b=.06): return (n1(*p, sc=1.4) - .5) * a + (n2(*p, sc=.5) - .5) * b
def fleck(p, sc=2.4, th=.76, seed=0): return n3(p[0] * sc + seed, p[1] * sc, p[2] * sc, sc=.8) > th


LIGHT_EYE = {'stonefish': (26, 22, 22), 'calorcanth': (232, 190, 110), 'red_lampfish': (240, 200, 170), 'red_lampfish_a': (240, 200, 170), 'anglowfish': (232, 190, 110)}
def paint(f, ramp, fin, eye, masks, extra=None, tones=(.2, .75), back=.14, belly=.95, rays=.2, ring=None, fintone=.6, dark=(20, 16, 26)):
    """The usual fish paint: dark back to pale belly, rayed fins cut out by masks {part: keep(p)}, one big eye, extras."""
    def go(p, n, part, s, t):
        h = height(f, part, p, n); z = nz(p)
        e = big_eye(f, part, eye[0], p, n, eye[1], eye[2], ring=ring, dark=LIGHT_EYE.get(f.name, dark), size=eye[3] if len(eye) > 3 else 2)
        if e: return e
        if part in masks:
            if not masks[part](p): return None
            c = extra(p, n, part, h, z) if extra else None
            if c: return c
            k = p[1] if part.startswith('tail') else p[0] if n[2] != 0 else p[2]
            return pick(fin, fintone + z - (rays if int(k * 2) % 2 else 0))
        c = extra(p, n, part, h, z) if extra else None
        if c: return c
        tone = tones[0] + tones[1] * (1 - h) + z
        if n[1] > 0: tone = back + z
        if n[1] < 0: tone = belly + z * .3
        return pick(ramp, tone)
    f.paint = go
    return f


def line(f, part, p, n, row, back=99):
    """In texel row `row` (from the top) of this part, on its sides (the front `back` columns) and right across its front."""
    if n[1]: return False
    e = next(q for q in f.els if q['name'] == part); H = max(1, math.ceil((e['b'][1] - e['a'][1]) * 2 - 1e-6))
    if min(H - 1, int((e['b'][1] - p[1]) / (e['b'][1] - e['a'][1]) * H)) != row or n[0] < 0: return False
    if n[0] > 0: return True
    c, _, W, _ = cell(f, part, p, n); return W - 1 - c < back


def fork(x0, cy, depth=1.0, reach=1.0, x1=3.0):   # a forked tail: x0 = tips, narrowing to x1
    def m(p):
        d = abs(p[1] - cy)
        return d <= .7 + (x1 - p[0]) * reach and d >= (x0 + 1.4 - p[0]) * depth
    return m
def disc(cx, cy, r, sx=1.0, sy=1.0): return lambda p: math.hypot((p[0] - cx) * sx, (p[1] - cy) * sy) <= r
def wing(cx, r, z0=1.0): return lambda p: math.hypot(p[0] - cx, (abs(p[2] - 8) - z0) * .9) <= r
yes = lambda p: True
def mouth(f, part, p, n, col, row, w=1, front=True):
    if part not in f.mouths or n[2] == 0: return False
    c, r, W, H = cell(f, part, p, n); c = W - 1 - c
    return col <= c < col + w and r == row
Fish.mouths = ()

GLOW = hexes('#6b4420', '#8e6333', '#b5803f', '#d69f4c', '#f0bd5e', '#ffd678', '#ffe7a0', '#fff5cf')
GLOWF = hexes('#8e6333', '#c98f43', '#f0bd5e', '#ffdf8a')
LAP = hexes('#142a66', '#1b3a86', '#234ca6', '#2f61c4', '#4279dc', '#6496ec', '#9cc0f8', '#d5e6ff')
LAPF = hexes('#1b3a86', '#2a56b8', '#4279dc', '#7eabf2'); GOLD = [(255, 214, 84), (232, 178, 52)]
EM = hexes('#04592a', '#067a35', '#0a9a43', '#17bd57', '#2fdc70', '#5cf09a', '#9dfac2', '#dcffea')
EMF = hexes('#067a35', '#17bd57', '#41f384', '#9dfac2')
DOR = hexes('#a8660f', '#c47f14', '#de9f1f', '#f0ba32', '#fad04b', '#fde070', '#ffee9e', '#fff8d2')
DORF = hexes('#b0650f', '#d18a18', '#eeb12e', '#fbd45a')
RED = hexes('#2c0a0c', '#430e10', '#5e1214', '#7c1717', '#9c1d1a', '#bb2a22', '#d6493a', '#eb8068')
REDF = hexes('#430e10', '#6a1414', '#931c1a', '#bd3428'); LAMP = [(255, 84, 48), (255, 158, 110), (255, 220, 180)]
BRS = hexes('#7a4f10', '#9a6a14', '#bb861c', '#d6a026', '#eab93a', '#f6cf58', '#fce384', '#fff3be')
BRSF = hexes('#7a4a1a', '#a0652a', '#c48238', '#e0a350')


# ================================================================= glowstone
def glowfish():
    f = Fish('glowfish', 8, 4.0); f.mouths = ('face',)
    f.box('body', 5.6, 11.4, 4.8, 10.4, 2.7, 'body'); f.box('body_w', 6.2, 10.8, 5.4, 9.8, 3.1, 'body')
    f.box('face', 11.4, 13.2, 5.6, 9.4, 2.1, 'body'); f.box('back', 6.4, 10.6, 10.4, 11.0, 1.9, 'body')
    f.box('lips', 13.2, 13.8, 6.4, 7.4, .6, 'body')
    f.box('stalk', 4.0, 5.6, 6.6, 8.4, .9, 'body'); f.fin('tail', 1.4, 4.0, 5.6, 9.4, 'tail')
    f.fin('dorsal', 4.6, 6.8, 10.2, 12.0, 'body'); f.wings('pectoral', 7.8, 9.8, 7.2, 3.0, 4.8, 'body', 22.5)
    for k, (x, y) in enumerate(((7.0, 6.4), (9.6, 6.2), (8.3, 8.9), (6.6, 8.6), (10.2, 8.6))):
        f.pair(f'spike{k}', x, x + .5, y, y + .5, 3.0, 3.6, 'body')
    for k, x in enumerate((7.0, 8.4, 9.8)): f.box(f'spike_t{k}', x, x + .5, 11.0, 11.6, .25, 'body')
    def ex(p, n, part, h, z):
        if part.startswith('spike'): return Sharp((255, 246, 205))
        if part == 'lips': return pick(GLOW, .3)
        if part in ('body', 'body_w', 'back', 'face') and n[1] >= 0 and h > .3:
            q = n3(p[0] * 1.5, p[1] * 1.5, p[2] * 1.5, sc=.9)
            if q > .72: return Sharp(GLOW[7])
            if q < .22: return pick(GLOW, .25 + z)
    return paint(f, GLOW, GLOWF, ('face', 0, 1), {'tail': disc(3.8, 7.5, 2.4, 1, 1.15), 'dorsal': disc(6.2, 10.2, 1.8), 'pectoral': wing(8.8, 1.9, 3.0)}, ex, tones=(.38, .55), back=.4)


ANGLOW = {   # skin: (body ramp, fins, spots / veins, how the spots lie)
    'brown': (hexes('#4a3018', '#60401f', '#7a5228', '#956734', '#b08045', '#c99a5c', '#e0b97e', '#f3d9a8'), GLOWF, GLOW, 'spots'),
    'deep': (hexes('#15131c', '#1f1c29', '#2b2738', '#393449', '#4a445c', '#615a75', '#7f7893', '#a8a1b8'), hexes('#393449', '#615a75', '#c98f43', '#ffd678'), GLOW, 'veins'),
    'glowstone': (hexes('#6b4420', '#8e6333', '#b5803f', '#d69f4c', '#f0bd5e', '#ffd678', '#ffe7a0', '#fff5cf'), GLOWF, GLOW, 'block'),
    'nether': (hexes('#3a1212', '#511a1a', '#6c2424', '#863030', '#9e4040', '#b85a52', '#d48470', '#eeb79a'), hexes('#863030', '#b85a52', '#f0bd5e', '#ffdf8a'), GLOW, 'spots'),
    'belly': (hexes('#2c3a4a', '#3a4c5e', '#4c6175', '#64798a', '#8d8f7c', '#d9b465', '#ffd678', '#fff0b8'), hexes('#4c6175', '#64798a', '#d9b465', '#ffdf8a'), GLOW, 'belly'),
}


def anglowfish(skin='brown'):
    f = Fish('anglowfish', 7.6, 3.4); f.centre, f.scale = (7.6, 8.4, 8), 21
    f.box('head', 8.4, 13.2, 5.6, 10.2, 2.3, 'front'); f.box('jaw', 9.0, 13.8, 4.4, 5.9, 2.1, 'front')
    for z in (6.7, 7.6, 8.4, 9.3): f.box(f'tooth{z}', 13.3, 13.7, 5.9, 6.5, .2, 'front', zc=z)
    f.box('body', 5.0, 8.4, 5.2, 9.4, 1.7, 'body'); f.box('stalk', 3.4, 5.0, 6.2, 8.2, .9, 'body')
    f.fin('tail', .8, 3.4, 5.2, 9.4, 'tail'); f.fin('dorsal', 5.2, 7.6, 9.4, 10.8, 'body'); f.fin('anal', 5.0, 6.8, 4.0, 5.2, 'body')
    f.wings('pectoral', 6.6, 8.6, 6.4, 1.9, 3.6, 'body', -22.5)
    f.box('rod', 11.2, 11.6, 10.2, 12.4, .2, 'front', rot=dict(origin=[11.4, 10.2, 8], axis='z', angle=-22.5))
    f.box('lure', 12.2, 13.8, 11.6, 13.2, .8, 'front', glow=True)
    DK, FN, GL, how = ANGLOW[skin]
    def ex(p, n, part, h, z):
        if part == 'lure': return Sharp(GL[7] if fleck(p, 2.6, .55) else GL[5] if fleck(p, 2.2, .35, 5) else GL[4])
        if part.startswith('tooth'): return Sharp((255, 250, 232))
        if part == 'rod': return pick(DK, .2)
        if part == 'jaw' and n[1] > 0: return pick(DK, .02)
        if part not in ('body', 'head', 'stalk', 'jaw'): return None
        if how == 'spots' and part != 'jaw' and n[1] >= 0 and h > .4 and fleck(p, 1.8, .74): return Sharp(GL[5] if fleck(p, 3, .5) else GL[4])
        if how == 'veins' and part != 'jaw' and n[1] >= 0:                       # glowing cracks, like glowstone in dark rock
            v = abs(n3(p[0] * 1.3, p[1] * 1.3, p[2] * 1.3, sc=1.3) - .5)
            if v < .045: return Sharp(GL[6])
            if v < .085: return Sharp(GL[3])
        if how == 'block':                                                      # the glowstone block itself: bright lumps in brown grout
            v = n3(p[0] * 1.7, p[1] * 1.7, p[2] * 1.7, sc=.9)
            return Sharp(GL[7]) if v > .72 else Sharp(GL[5]) if v > .55 else pick(GL, .42 + z) if v > .36 else pick(GL, .12 + z)
        if how == 'belly' and h < .45: return pick(GL, .95 - .5 * h + z)          # lit from below by its own glowing belly
    ring = {'deep': (201, 143, 67), 'glowstone': (107, 68, 32)}.get(skin)
    return paint(f, DK, FN, ('head', 1, 2), {'tail': disc(3.2, 7.3, 2.5, 1, 1.1), 'dorsal': disc(6.6, 9.4, 1.5), 'anal': disc(6, 5.2, 1.3), 'pectoral': wing(7.6, 1.8, 1.9)}, ex, tones=(.3, .55), back=.25, belly=.8, ring=ring)


def glowfin():
    f = Fish('glowfin', 7.4, 2.6); f.mouths = ('head',)
    f.box('head', 11.2, 13.8, 5.8, 9.2, 1.3, 'front'); f.box('nose', 13.8, 14.7, 6.2, 8.2, .8, 'front')
    f.box('body', 7.4, 11.2, 5.1, 10.0, 1.65, 'front'); f.box('rear', 4.4, 7.4, 5.7, 9.4, 1.2, 'body'); f.box('stalk', 2.6, 4.4, 6.9, 8.2, .5, 'body')
    f.fin('tail', .2, 2.8, 4.0, 11.2, 'tail'); f.fin('dorsal', 7.8, 10.2, 10.0, 12.4, 'front', glow=True); f.fin('anal', 5.4, 7.2, 3.4, 5.8, 'body', glow=True)
    for k, x in enumerate((3.0, 4.0, 5.0, 6.0)):
        y = 8.2 if k == 0 else 8.2 if k == 1 else 9.4; f.fin(f'finlet{k}', x, x + .7, y if k > 1 else 8.2, (y if k > 1 else 8.2) + .6 + (1.2 if k == 1 else 0), 'body', glow=True)
    f.sides('pectoral', 7.6, 10.4, 6.6, 7.6, 1.7, 'front', 22.5, glow=True)
    BL = hexes('#4b3a4e', '#64505f', '#836a6e', '#a88a7c', '#cbae93', '#e6d0b0', '#f6e9cf', '#fffaea')
    def ex(p, n, part, h, z):
        if part.startswith(('finlet', 'dorsal', 'anal', 'pectoral')): return Sharp(GLOW[5 if int(p[1] * 2) % 2 else 6])
        if part in ('body', 'rear', 'head') and n[2] != 0 and .5 < h < .68: return Sharp(GLOW[5])
    return paint(f, BL, GLOWF, ('head', 0, 2), {'tail': fork(.2, 7.6, 1.6, 1.15, 2.7), 'dorsal': lambda p: p[1] < 12.5 - abs(p[0] - 8.2) * 1.3, 'anal': lambda p: p[1] > 3.3 + abs(p[0] - 5.8) * 1.4,
                 'pectoral': lambda p: p[1] > 6.5 + (10.4 - p[0]) * .22}, ex)


# ================================================================= lapis
def lapistang():
    f = Fish('lapistang', 7.6, 3.0); f.mouths = ('snout',)
    f.box('body', 7.6, 11.4, 4.6, 10.8, 1.15, 'front'); f.box('rear', 4.8, 7.6, 5.2, 10.2, .95, 'body'); f.box('face', 11.4, 13.0, 5.6, 9.6, .95, 'front')
    f.box('snout', 13.0, 14.0, 6.0, 7.5, .6, 'front'); f.box('stalk', 3.0, 4.8, 6.6, 8.8, .5, 'body')
    f.fin('tail', .4, 3.0, 4.8, 10.6, 'tail'); f.fin('dorsal', 7.6, 11.6, 10.6, 12.2, 'front'); f.fin('dorsal_b', 3.8, 7.6, 9.0, 12.2, 'body')
    f.fin('anal_f', 7.6, 9.6, 3.4, 4.8, 'front'); f.fin('anal', 4.0, 7.6, 3.4, 6.4, 'body'); f.sides('pectoral', 7.8, 10.0, 6.6, 8.4, 1.2, 'front', 22.5)
    def ex(p, n, part, h, z):
        if part in ('tail', 'stalk'): return Sharp(GOLD[0] if part == 'stalk' and n[1] >= 0 or abs(p[1] - 7.7) < 1.9 - (3.0 - p[0]) * .1 else GOLD[1]) if part == 'tail' or p[0] < 4.0 else None
        if part == 'pectoral': return Sharp(GOLD[int(p[1] * 2) % 2])
        if part in ('body', 'rear') and n[2] != 0:
            d = math.hypot((p[0] - 7.6) * .62, (p[1] - 8.5) * 1.15)      # the blue tang's dark palette mark
            if 1.25 < d < 2.05 and p[1] > 7.2 and p[0] < 11: return pick(LAP, .02)
            if fleck(p, 2.8, .82): return Sharp(GOLD[0])
    top = lambda p: p[1] < 12.3 - .1 * abs(p[0] - 7.8) ** 1.6
    return paint(f, LAP, LAPF, ('face', 0, 2), {'tail': lambda p: abs(p[1] - 7.7) < 1.4 + (3 - p[0]) * .75 and abs(p[1] - 7.7) > (1.2 - p[0]) * 1.8, 'dorsal': top, 'dorsal_b': lambda p: top(p) and p[1] > 8.9,
                 'anal_f': lambda p: p[1] > 3.3 + .1 * abs(p[0] - 7.8) ** 1.6, 'anal': lambda p: p[1] > 3.3 + .1 * abs(p[0] - 7.8) ** 1.6, 'pectoral': disc(9.6, 7.5, 1.7)}, ex, tones=(.42, .3), back=.4, belly=.65)


def lazulionfish():
    f = Fish('lazulionfish', 7.6, 3.0); f.mouths = ('head',); f.centre, f.scale = (8, 8.4, 8), 21
    f.box('head', 10.8, 13.6, 5.8, 9.4, 1.4, 'front'); f.box('body', 7.6, 10.8, 5.4, 9.8, 1.5, 'front'); f.box('rear', 4.6, 7.6, 5.9, 9.2, 1.15, 'body'); f.box('stalk', 3.0, 4.6, 6.7, 8.5, .7, 'body')
    f.fin('tail', .4, 3.0, 5.0, 10.2, 'tail'); f.fin('spines', 6.4, 11.4, 9.6, 13.4, 'front'); f.fin('soft', 3.6, 6.2, 8.8, 11.0, 'body'); f.fin('anal', 4.0, 6.0, 4.2, 6.0, 'body')
    f.sides('fan', 5.4, 10.4, 4.6, 9.0, 1.55, 'front', 22.5); f.fin('brow', 12.4, 13.0, 9.4, 10.6, 'front', z=7.0); f.fin('brow2', 12.4, 13.0, 9.4, 10.6, 'front', z=9.0)
    WH = [(226, 238, 255), (190, 212, 246)]
    def ex(p, n, part, h, z):
        if part == 'spines': return Sharp(GOLD[0]) if p[1] > 12.2 - abs(p[0] - 8.9) * .45 else Sharp(WH[0] if int(p[1] * 1.0) % 2 else LAP[3])
        if part == 'fan':
            r = math.hypot(p[0] - 10.4, p[1] - 6.9); return Sharp(GOLD[0] if r > 3.9 else WH[1] if int(r * 1.05) % 2 else LAP[3])
        if part == 'head' and line(f, part, p, n, 5, 2): return pick(LAP, .02)
        if part.startswith('brow'): return Sharp(LAP[4])
        if part in ('tail', 'soft', 'anal') and int(p[0] * 1.2) % 2: return Sharp(WH[1])
        if part in ('body', 'rear', 'head', 'stalk') and n[1] >= 0 and (p[0] * .62 + (.12 if p[1] > 7.6 else 0)) % 1 < .32 and not (part == 'head' and p[0] > 13): return Sharp(WH[0 if n[2] else 1])
    def spin(p): return int(p[0] * 2) % 2 == 0 and p[1] < 13.5 - .5 * abs(p[0] - 8.9) or p[1] < 10.4
    def fan(p):
        dx, dy = 10.4 - p[0], p[1] - 6.9; r = math.hypot(dx, dy); a = math.degrees(math.atan2(dy, dx))
        return r < 2.2 or (r < 4.9 and int((a + 97) / 14) % 2 == 0)
    return paint(f, LAP, LAPF, ('head', 0, 1), {'tail': disc(2.8, 7.6, 2.6, 1, 1), 'spines': spin, 'soft': disc(5.4, 8.9, 2.0), 'anal': disc(5.2, 5.9, 1.6), 'fan': fan, 'brow': yes, 'brow2': yes}, ex, tones=(.25, .5))


def betta():
    f = Fish('betta_lazuli', 8.4, 5.0); f.mouths = ('head',); f.scale = 20
    f.box('head', 11.4, 13.8, 6.4, 9.2, 1.1, 'front'); f.box('body', 8.4, 11.4, 6.0, 9.4, 1.2, 'front'); f.box('rear', 6.0, 8.4, 6.4, 9.0, .9, 'body'); f.box('stalk', 5.0, 6.0, 6.8, 8.6, .6, 'body')
    f.fin('tail', -.4, 5.2, 2.6, 12.8, 'tail'); f.fin('dorsal', 5.2, 9.8, 9.0, 13.0, 'body'); f.fin('anal', 5.2, 10.4, 2.4, 6.4, 'body')
    f.sides('pelvic', 9.8, 11.2, 3.2, 6.0, .6, 'front', 0, tilt=-22.5); f.sides('pectoral', 8.8, 10.6, 6.8, 8.2, 1.25, 'front', 22.5)
    def ex(p, n, part, h, z):
        if part in ('tail', 'dorsal', 'anal'):
            c = {'tail': (5.4, 7.7), 'dorsal': (8, 8.6), 'anal': (8.4, 6.8)}[part]; r = math.hypot(p[0] - c[0], p[1] - c[1]); R = {'tail': 5.6, 'dorsal': 4.2, 'anal': 4.3}[part]
            a = int((math.degrees(math.atan2(p[1] - c[1], p[0] - c[0])) + 360) / 12) % 2
            if r > R - .75: return Sharp(GOLD[a])
            return pick(LAP, .3 + .42 * r / R + z - (.16 if a else 0))
        if part in ('body', 'rear') and n[2] != 0 and fleck(p, 3, .78): return Sharp(LAP[6])
    return paint(f, LAP, LAPF, ('head', 0, 1), {'tail': disc(5.4, 7.7, 5.6), 'dorsal': lambda p: disc(8, 8.6, 4.2)(p) and p[0] < 9.8, 'anal': lambda p: disc(8.4, 6.8, 4.3)(p), 'pelvic': lambda p: abs(p[0] - 10.9 + (6 - p[1]) * .3) < .45, 'pectoral': disc(10.4, 7.5, 1.7)}, ex, tones=(.25, .5))


# ================================================================= emerald
def emeray():
    f = Fish('emeray', 7.0, 3.6); f.mouths = ('face',); f.views = ((0, 0), (-38, 42), (145, 34))
    f.box('body', 6.2, 11.6, 6.8, 8.7, 2.0, 'body'); f.box('hump', 7.4, 10.8, 8.7, 9.3, 1.3, 'body'); f.box('face', 11.6, 13.0, 6.9, 8.6, 1.7, 'body')
    f.box('rump', 4.6, 6.2, 7.0, 8.4, 1.1, 'body'); f.pair('horn', 13.0, 14.2, 7.0, 7.8, 1.0, 1.7, 'body')
    f.wings('wing', 5.0, 12.4, 7.8, 2.0, 6.4, 'body')
    f.box('whip', .2, 4.6, 7.5, 7.9, .2, 'tail'); f.fin('dorsal', 4.2, 5.4, 8.2, 9.2, 'body')
    def ex(p, n, part, h, z):
        if part == 'wing':
            q = abs(p[2] - 8) - 2.0; edge = p[0] > 12.0 - q * 1.05 or p[0] < 5.5 + q * .55 or q > 3.9
            return Sharp(EM[6]) if edge else pick(EM, .35 + z + .3 * ((p[0] * .5 + q * .5) % 1 < .5))      # gem facets
        if part in ('hump', 'body') and n[1] > 0:
            return pick(EM, .25 + .35 * ((p[0] * .42 + abs(p[2] - 8) * .4) % 1 < .5) + z)
        if part == 'horn': return pick(EM, .75 + z)
        if part == 'whip': return pick(EM, .35 + z)
    def w(p):
        q = abs(p[2] - 8) - 2.0; return p[0] < 12.5 - q * 1.05 and p[0] > 5.0 + q * .55
    return paint(f, EM, EMF, ('face', 0, 0), {'wing': w, 'dorsal': yes}, ex, tones=(.4, .5))


def emerowana():
    f = Fish('emerowana', 7.6, 2.6); f.mouths = ('head',)
    f.box('head', 11.4, 14.0, 5.8, 9.0, 1.15, 'front'); f.box('chin', 13.4, 14.8, 6.2, 7.8, .85, 'front')
    f.box('body', 7.6, 11.4, 5.4, 9.4, 1.3, 'front'); f.box('rear', 4.2, 7.6, 5.7, 9.1, 1.0, 'body'); f.box('stalk', 2.6, 4.2, 6.5, 8.5, .6, 'body')
    f.fin('tail', .2, 2.8, 5.0, 10.0, 'tail'); f.fin('dorsal', 3.4, 7.0, 8.4, 11.0, 'body'); f.fin('anal', 3.4, 7.4, 3.6, 6.4, 'body')
    f.sides('pectoral', 8.6, 11.0, 4.0, 5.8, 1.0, 'front', 0, tilt=-22.5); f.pair('barbel', 14.7, 15.9, 7.6, 7.85, .3, .55, 'front')
    def ex(p, n, part, h, z):
        if part == 'barbel': return Sharp(EM[6])
        if part in ('body', 'rear') and n[2] != 0:                      # big gem-cut scales
            u = p[0] / 1.5 + (.5 if int(p[1] / 1.33) % 2 else 0); fu, fv = u % 1, (p[1] / 1.33) % 1
            if fu < .3 or fv < .3: return pick(EM, .1 + z)
            return Sharp(EM[7]) if fu > .62 and fv > .6 else pick(EM, .6 + .2 * (1 - h) + z)
    return paint(f, EM, EMF, ('head', 0, 1), {'tail': disc(2.8, 7.5, 2.5, 1, 1.0), 'dorsal': disc(5.8, 8.8, 2.4, .9, 1), 'anal': disc(6.0, 6.2, 2.6, .9, 1), 'pectoral': lambda p: p[1] > 4 + (10.9 - p[0]) * -.1 + abs(p[0] - 9.4) * .7}, ex, tones=(.3, .55))


def cowmerald():
    f = Fish('cowmerald', 8, 4.2); f.mouths = ('snout',)
    f.box('body', 6.0, 11.6, 5.0, 9.0, 2.1, 'body'); f.box('keel', 6.4, 11.2, 4.5, 5.0, 2.5, 'body'); f.box('roof', 6.6, 10.8, 9.0, 10.0, 1.3, 'body')
    f.box('face', 11.6, 13.0, 5.4, 8.8, 1.7, 'body'); f.box('snout', 13.0, 13.8, 5.7, 6.9, .8, 'body')
    f.pair('horn', 12.2, 12.8, 8.7, 10.3, .75, 1.3, 'body', lambda s: dict(origin=[12.5, 8.7, 8 + s], axis='z', angle=-22.5))
    f.pair('spur', 5.0, 6.4, 4.5, 5.0, 1.5, 2.0, 'body')
    f.box('stalk', 4.2, 6.0, 6.2, 7.8, .7, 'body'); f.fin('tail', 1.2, 4.2, 5.0, 9.0, 'tail'); f.fin('dorsal', 5.0, 6.8, 8.8, 10.6, 'body'); f.wings('pectoral', 8.6, 10.2, 7.0, 2.1, 3.7, 'body', 22.5)
    def ex(p, n, part, h, z):
        if part in ('horn', 'spur'): return Sharp(EM[7] if (p[1] > 9.4 or part == 'spur') else EM[6])
        if part == 'snout' and n[0] > 0: return pick(EM, .85)
        if part in ('body', 'roof', 'keel', 'face') and n[1] >= 0:      # an emerald's cut: pale rims round darker faces
            c, r, W, H = cell(f, part, p, n) if n[2] != 0 else (1, 1, 9, 9)
            if n[2] != 0 and (c in (0, W - 1) or r == 0) and part == 'body': return pick(EM, .85)
            if part == 'body' and n[2] != 0: return pick(EM, .3 + .32 * ((c + r) // 2 % 2) + z)
            if part == 'roof': return pick(EM, .75 + z)
    return paint(f, EM, EMF, ('face', 0, 1), {'tail': disc(4.0, 7.0, 2.6, 1, 1.15), 'dorsal': disc(6.2, 8.9, 1.7), 'pectoral': wing(9.4, 1.7, 2.1)}, ex, tones=(.4, .5))


# ================================================================= dorado
TEAL = [(74, 190, 164), (124, 216, 186)]
def bull_mahi():
    f = Fish('dorado_a', 7.4, 2.4); f.mouths = ('chin',)
    f.box('head', 11.0, 14.0, 6.6, 11.0, 1.35, 'front'); f.box('chin', 11.0, 14.4, 5.2, 6.6, 1.15, 'front'); f.box('brow', 10.6, 13.2, 11.0, 11.6, .95, 'front')
    f.box('body', 7.4, 11.0, 5.2, 10.4, 1.3, 'front'); f.box('rear', 4.4, 7.4, 5.9, 9.6, 1.0, 'body'); f.box('stalk', 2.4, 4.4, 6.8, 8.6, .55, 'body')
    f.fin('tail', -.6, 2.6, 3.6, 11.8, 'tail'); f.fin('crest_f', 7.4, 12.6, 10.2, 13.0, 'front'); f.fin('crest', 3.0, 7.4, 8.4, 12.4, 'body'); f.fin('anal', 3.4, 8.0, 4.2, 6.2, 'body'); f.sides('pectoral', 8.4, 10.8, 6.4, 7.6, 1.35, 'front', 22.5)
    def ex(p, n, part, h, z):
        if part == 'chin' and line(f, part, p, n, 0, 5): return pick(DOR, .02)
        if part.startswith('crest'): return pick([TEAL[0], TEAL[1]], (int(p[0] * 2) % 2) + z) if p[1] < 11.6 else Sharp(DORF[3])
        if part in ('body', 'rear', 'stalk', 'head', 'brow') and n[1] == 0 and h > .45 and fleck(p, 2.8, .77): return Sharp(TEAL[0])
        if n[1] > 0 and part in ('body', 'rear', 'stalk'): return pick([DOR[1], TEAL[0]], .8 + z)
    return paint(f, DOR, DORF, ('head', 0, 5), {'tail': fork(-.6, 7.7, 1.5, 1.05, 2.5), 'crest_f': lambda p: p[1] < 13.1 - .12 * abs(p[0] - 10.4) ** 1.6, 'crest': lambda p: p[1] < 9.4 + (p[0] - 3) * .75, 'anal': lambda p: p[1] > 6.0 - (p[0] - 3.4) * .38, 'pectoral': lambda p: p[1] < 7.6 - (10.8 - p[0]) * .1}, ex)


def chubby_mahi():
    f = Fish('dorado_b', 7.8, 3.6); f.mouths = ('chin',)
    f.box('head', 10.2, 13.4, 5.2, 10.6, 1.9, 'front'); f.box('head_w', 10.6, 13.0, 5.8, 9.8, 2.15, 'front'); f.box('chin', 13.4, 14.0, 5.5, 6.9, 1.3, 'front')
    f.box('body', 7.0, 10.2, 5.4, 10.0, 1.6, 'body'); f.box('rear', 4.8, 7.0, 6.2, 9.2, 1.15, 'body'); f.box('stalk', 3.6, 4.8, 6.9, 8.5, .6, 'body')
    f.fin('tail', .8, 3.8, 4.2, 11.2, 'tail'); f.fin('sail', 4.6, 12.2, 8.8, 12.6, 'body'); f.fin('anal', 5.0, 7.8, 4.4, 6.2, 'body'); f.wings('pectoral', 8.0, 10.0, 6.8, 1.8, 3.6, 'body', -22.5)
    def ex(p, n, part, h, z):
        if part == 'sail': return pick(DORF, .15 + .6 * (p[1] - 9.6) / 3 + z + (.2 if int(p[0] * 2) % 2 else 0))
        if part == 'head_w' and n[2] != 0:
            c, r, W, H = cell(f, part, p, n)
            if W - 1 - c in (0, 1) and r == 5: return Sharp((255, 170, 110))                      # blush
        if part in ('body', 'rear') and n[2] != 0 and h > .5 and fleck(p, 2.6, .78): return Sharp(DOR[1])
    return paint(f, DOR, DORF, ('head_w', 0, 2), {'tail': fork(.8, 7.7, 1.5, 1.05, 3.7), 'sail': lambda p: p[1] < 12.7 - .13 * abs(p[0] - 10) ** 1.8 and p[1] < 9.6 + (p[0] - 4.6) * 1.2, 'anal': lambda p: p[1] > 6.2 - (p[0] - 4.8) * .7, 'pectoral': wing(9.2, 1.8, 1.8)}, ex, tones=(.32, .6), back=.3)


def river_dorado():
    f = Fish('dorado_c', 7.4, 2.8); f.mouths = ('jaw',)
    f.box('head', 10.8, 13.8, 6.5, 9.8, 1.35, 'front'); f.box('jaw', 11.0, 14.2, 5.4, 6.5, 1.15, 'front')
    f.box('body', 7.4, 10.8, 5.1, 10.2, 1.55, 'front'); f.box('rear', 4.6, 7.4, 5.7, 9.5, 1.15, 'body'); f.box('stalk', 2.8, 4.6, 6.7, 8.7, .65, 'body')
    f.fin('tail', .2, 3.0, 4.4, 11.0, 'tail'); f.fin('dorsal', 6.6, 9.2, 9.6, 12.2, 'body'); f.fin('adipose', 4.4, 5.2, 9.4, 10.4, 'body'); f.fin('anal', 4.4, 6.6, 3.8, 5.8, 'body')
    f.sides('pectoral', 8.4, 10.6, 5.8, 7.0, 1.6, 'front', 22.5); f.sides('pelvic', 7.4, 9.0, 3.8, 5.2, .7, 'body', 0, tilt=-22.5)
    OR = hexes('#a8400f', '#cc5a16', '#e87a24', '#f79c40')
    def ex(p, n, part, h, z):
        if part == 'tail' and abs(p[1] - 7.7) < .55: return Sharp((44, 30, 18))
        if part == 'stalk' and n[2] != 0 and p[0] < 3.8 and abs(p[1] - 7.7) < .55: return Sharp((44, 30, 18))
        if part in ('body', 'rear') and n[2] != 0 and h > .2 and (int(p[1] * 2) % 2 == 0) and int(p[0] * 2) % 2 == 0: return pick(DOR, .12 + z)      # rows of dots
    return paint(f, DOR, OR, ('head', 0, 2), {'tail': fork(-.2, 7.7, 1.3, 1.0, 3.0), 'dorsal': lambda p: p[1] < 12.3 - abs(p[0] - 7.8) * .9, 'adipose': yes, 'anal': lambda p: p[1] > 3.7 + abs(p[0] - 5.2) * .9,
                 'pectoral': yes, 'pelvic': lambda p: p[1] > 3.8 + (9 - p[0]) * .5}, ex)


# ================================================================= redstone
def lamp_rows(p, part, ys, every, parts, col=0):
    return part in parts and any(abs(p[1] - y) < .26 for y in ys) and int((p[0] + 20) * 2) % every == 0
def lampfish_a():
    f = Fish('red_lampfish_a', 8, 2.6); f.mouths = ('head',)
    f.box('head', 11.2, 14.4, 5.6, 9.0, 1.25, 'front'); f.box('nose', 14.4, 14.9, 6.0, 7.8, .85, 'front')
    f.box('body', 8.0, 11.2, 5.6, 9.0, 1.15, 'front'); f.box('rear', 4.6, 8.0, 6.0, 8.6, .9, 'body'); f.box('stalk', 2.6, 4.6, 6.6, 8.0, .55, 'body')
    f.fin('tail', 0, 2.8, 4.8, 9.8, 'tail'); f.fin('dorsal', 6.0, 8.4, 8.5, 10.6, 'body'); f.fin('adipose', 3.8, 4.6, 7.8, 8.8, 'body'); f.fin('anal', 4.4, 6.8, 4.6, 6.0, 'body'); f.sides('pectoral', 8.8, 10.8, 5.8, 6.8, 1.2, 'front', 22.5)
    for part, x0, x1, z in (('glow_f', 8.0, 11.2, 1.17), ('glow_r', 4.6, 8.0, .92)):
        f.sides(part + '1', x0, x1, 6.9, 7.4, z, 'front' if 'f' in part else 'body', glow=True); f.sides(part + '2', x0, x1, 6.05, 6.55, z, 'front' if 'f' in part else 'body', glow=True)
    g = lambda p: int(p[0] * 2) % 4 != 0
    def ex(p, n, part, h, z):
        if part.startswith('glow'): return Sharp(LAMP[1 if int(p[0] * 2) % 4 == 2 else 0])
        if part in ('tail', 'dorsal', 'adipose', 'anal', 'pectoral'): return pick(REDF, .5 + z - (.2 if int((p[1] if part == 'tail' else p[0]) * 2) % 2 else 0)) + (165,)
        if part == 'nose' and line(f, part, p, n, 2): return pick(RED, .02)
    m = {'tail': fork(0, 7.3, 1.4, .8, 2.7), 'dorsal': lambda p: p[1] < 10.7 - abs(p[0] - 7.4) * .9, 'adipose': yes, 'anal': lambda p: p[1] > 4.5 + abs(p[0] - 5.4) * .6, 'pectoral': yes}
    m.update({k: g for k in ('glow_f1', 'glow_r1')}); m.update({k: (lambda p: int(p[0] * 2) % 3 != 0) for k in ('glow_f2', 'glow_r2')})
    return paint(f, RED, REDF, ('head', 0, 1), m, ex, tones=(.15, .5), back=.08, belly=.7, dark=(24, 4, 6), ring=(156, 29, 26))


def lampfish_b():
    f = Fish('red_lampfish_b', 7.8, 3.4); f.mouths = ('head',)
    f.box('head', 10.4, 13.6, 5.2, 9.6, 1.6, 'front'); f.box('nose', 13.6, 14.2, 5.6, 8.2, 1.15, 'front')
    f.box('body', 7.8, 10.4, 5.3, 9.4, 1.4, 'front'); f.box('rear', 5.2, 7.8, 5.9, 8.9, 1.05, 'body'); f.box('stalk', 3.4, 5.2, 6.6, 8.3, .6, 'body')
    f.fin('tail', .8, 3.6, 4.6, 10.2, 'tail'); f.fin('dorsal', 6.4, 9.0, 8.8, 11.4, 'body'); f.fin('anal', 5.0, 7.0, 4.4, 6.0, 'body'); f.wings('pectoral', 8.6, 10.2, 6.4, 1.4, 3.0, 'front', -22.5)
    for k, (x, y, z) in enumerate(((10.0, 5.6, 1.42), (8.9, 5.7, 1.42), (7.0, 6.1, 1.07), (5.9, 6.4, 1.07), (9.4, 6.8, 1.42), (7.9, 7.0, 1.42), (6.4, 7.3, 1.07), (4.4, 7.2, .62))):
        f.pair(f'lamp{k}', x - .5, x + .1, y, y + .6, z - .1, z + .15, 'front' if x > 7.8 else 'body', glow=True)          # round lamps standing out from the skin
    def ex(p, n, part, h, z):
        if part.startswith('lamp'): return Sharp(LAMP[1] if n[2] != 0 else LAMP[0])
        if part == 'nose' and n[2] != 0 and h < .25: return pick(RED, .05)
    return paint(f, RED, REDF, ('head', 0, 1, 3), {'tail': fork(.8, 7.45, 1.5, .85, 3.5), 'dorsal': lambda p: p[1] < 11.5 - abs(p[0] - 7.9) * 1.1, 'anal': lambda p: p[1] > 4.3 + abs(p[0] - 5.9) * .9, 'pectoral': wing(9.4, 1.6, 1.4)}, ex, tones=(.3, .5), back=.2, belly=.8, dark=(24, 4, 6))


def lampfish_c():
    f = Fish('red_lampfish_c', 7.6, 3.2); f.mouths = ('head',)
    f.box('head', 10.4, 13.4, 5.0, 9.8, 1.45, 'front'); f.box('nose', 13.4, 14.0, 5.5, 8.0, 1.0, 'front')
    f.box('body', 7.4, 10.4, 4.8, 10.2, 1.4, 'front'); f.box('rear', 4.9, 7.4, 5.6, 9.4, 1.05, 'body'); f.box('stalk', 3.2, 4.9, 6.6, 8.4, .6, 'body')
    f.fin('tail', .4, 3.4, 4.2, 10.8, 'tail'); f.fin('dorsal', 7.8, 10.0, 10.1, 12.0, 'front'); f.fin('dorsal_2', 4.8, 7.2, 9.1, 11.8, 'body'); f.fin('anal', 4.8, 7.0, 3.6, 5.9, 'body'); f.sides('pectoral', 8.2, 10.0, 6.2, 7.6, 1.45, 'front', 22.5)
    f.pair('cheek', 11.4, 13.2, 5.8, 6.6, 1.4, 1.62, 'front', glow=True)                                           # the flashlight under each eye
    def ex(p, n, part, h, z):
        if part == 'cheek': return Sharp(LAMP[2] if n[2] != 0 and p[1] > 6.2 else LAMP[1])
        if part in ('tail', 'dorsal_2', 'anal') and int(p[0] * 2 + p[1]) % 3 == 0: return Sharp(LAMP[0])
        if part in ('body', 'rear') and n[2] != 0:
            c, r, W, H = cell(f, part, p, n)
            if r == H // 2 and c % 2: return Sharp(LAMP[0])
    return paint(f, RED, REDF, ('head', 0, 2), {'tail': fork(.4, 7.5, 1.4, .95, 3.3), 'dorsal': lambda p: p[1] < 11.2 + .8 * (int(p[0] * 2) % 2), 'dorsal_2': lambda p: p[1] < 11.9 - abs(p[0] - 5.8) * .8, 'anal': lambda p: p[1] > 3.5 + abs(p[0] - 5.7) * .8, 'pectoral': disc(9.8, 7, 1.7)}, ex, tones=(.18, .5), back=.1, belly=.7, dark=(24, 4, 6), ring=(156, 29, 26))


# ================================================================= sea brass
def brass_a():
    f = Fish('sea_brass_a', 7.6, 3.0); f.mouths = ('snout',)
    f.box('body', 7.6, 11.0, 4.6, 10.4, 1.7, 'front'); f.box('body_w', 7.9, 10.7, 5.2, 9.8, 1.95, 'front'); f.box('head', 11.0, 13.2, 5.2, 9.6, 1.5, 'front'); f.box('snout', 13.2, 14.0, 5.6, 7.4, .95, 'front')
    f.box('rear', 4.8, 7.6, 5.3, 9.7, 1.3, 'body'); f.box('stalk', 3.0, 4.8, 6.4, 8.6, .7, 'body')
    f.fin('tail', .4, 3.2, 4.6, 10.4, 'tail'); f.fin('dorsal', 7.6, 11.0, 10.2, 12.0, 'front'); f.fin('dorsal_b', 4.6, 7.6, 9.2, 12.0, 'body'); f.fin('anal', 4.8, 7.2, 3.6, 5.6, 'body'); f.wings('pectoral', 8.0, 10.0, 6.4, 1.9, 3.6, 'front', -22.5)
    def ex(p, n, part, h, z):
        if part == 'head' and (n[0] > 0 and p[1] > 8.6 or n[1] > 0 and p[0] > 12.2 or n[2] != 0 and p[0] > 12.6 and p[1] > 9.1): return Sharp((255, 232, 110))            # gilt brow
        if part == 'head' and n[2] != 0:
            c, r, W, H = cell(f, part, p, n)
            if W - 1 - c in (1, 2) and r == 5: return Sharp((246, 168, 96))
        if part == 'snout' and n[2] != 0 and cell(f, part, p, n)[1] == 2: return pick(BRS, .1)
        if part in ('body_w', 'rear') and n[2] != 0 and cell(f, part, p, n)[1] % 3 == 1: return pick(BRS, .42 + .3 * (1 - h) + z)
    top = lambda p: p[1] < 12.1 - .11 * abs(p[0] - 8.6) ** 1.7
    return paint(f, BRS, BRSF, ('head', 0, 2), {'tail': fork(.4, 7.5, 1.3, .85, 3.1), 'dorsal': top, 'dorsal_b': top, 'anal': lambda p: p[1] > 3.5 + abs(p[0] - 5.8) * .7, 'pectoral': wing(9.2, 1.8, 1.9)}, ex, tones=(.24, .58), back=.24)


def brass_b():
    f = Fish('sea_brass_b', 7.6, 2.8); f.mouths = ('jaw',)
    f.box('head', 10.8, 13.8, 6.4, 9.6, 1.4, 'front'); f.box('jaw', 11.2, 14.4, 5.2, 6.6, 1.2, 'front')
    f.box('body', 7.6, 10.8, 5.0, 10.0, 1.55, 'front'); f.box('rear', 4.6, 7.6, 5.6, 9.4, 1.2, 'body'); f.box('stalk', 2.8, 4.6, 6.6, 8.6, .7, 'body')
    f.fin('tail', .4, 3.0, 5.0, 10.2, 'tail'); f.fin('spiny', 7.6, 10.8, 9.8, 12.0, 'front'); f.fin('soft', 4.4, 7.0, 9.2, 11.4, 'body'); f.fin('anal', 4.6, 6.8, 3.8, 5.8, 'body'); f.sides('pectoral', 8.2, 10.4, 6.2, 7.6, 1.6, 'front', 22.5)
    def ex(p, n, part, h, z):
        if part == 'jaw' and n[2] != 0 and cell(f, part, p, n)[1] == 0 and p[0] > 12.2: return pick(BRS, .02)
        if part in ('body', 'rear', 'head', 'stalk') and n[2] != 0 and abs(p[1] - 7.7) < .3 and not (part == 'head' and p[0] > 12): return Sharp(BRSF[1])      # the bass's side line
        if part in ('body', 'rear') and n[2] != 0 and p[1] > 8.2 and fleck(p, 2.6, .72): return pick(BRS, .08)
        if part in ('spiny',): return Sharp(BRSF[3]) if int(p[0] * 2) % 2 == 0 else pick(BRSF, .3 + z)
    return paint(f, BRS, BRSF, ('head', 0, 1), {'tail': lambda p: abs(p[1] - 7.6) < 1.1 + (3 - p[0]) * .65 and abs(p[1] - 7.6) > (1.0 - p[0]) * 1.4, 'spiny': lambda p: p[1] < 12.1 - .25 * abs(p[0] - 9.4) ** 1.4 - (.8 if int(p[0] * 2) % 2 else 0), 'soft': disc(5.7, 9.2, 2.1, .9, 1), 'anal': disc(5.8, 5.8, 1.8), 'pectoral': disc(10.2, 6.9, 2.1)}, ex, tones=(.22, .68))


def brass_c():
    f = Fish('sea_brass_c', 7.6, 3.4); f.mouths = ('snout',)
    f.box('body', 7.6, 10.8, 4.9, 10.1, 1.8, 'front'); f.box('head', 11.0, 13.4, 5.1, 9.9, 1.65, 'front'); f.box('band', 10.7, 11.2, 4.7, 10.3, 2.0, 'front')
    f.box('snout', 13.4, 14.2, 5.6, 7.2, 1.0, 'front'); f.box('rear', 5.2, 7.4, 5.4, 9.6, 1.45, 'body'); f.box('band2', 7.2, 7.7, 5.0, 10.0, 1.75, 'body'); f.box('stalk', 3.4, 5.2, 6.4, 8.6, .8, 'body')
    f.fin('tail', .6, 3.6, 4.6, 10.4, 'tail'); f.fin('dorsal', 7.4, 10.8, 10.0, 11.8, 'front'); f.fin('dorsal_b', 5.0, 7.4, 9.4, 11.6, 'body'); f.fin('anal', 5.2, 7.2, 3.8, 5.6, 'body'); f.wings('pectoral', 8.2, 10.0, 6.6, 1.8, 3.4, 'front', -22.5)
    for k, (x, y, z, g) in enumerate(((10.0, 9.0, 1.8, 'front'), (10.0, 5.6, 1.8, 'front'), (8.2, 9.0, 1.8, 'front'), (8.2, 5.6, 1.8, 'front'), (6.4, 8.6, 1.45, 'body'), (6.4, 6.0, 1.45, 'body'))):
        f.pair(f'rivet{k}', x - .25, x + .25, y - .25, y + .25, z - .1, z + .2, g)
    def ex(p, n, part, h, z):
        if part.startswith('rivet'): return Sharp(BRS[7])
        if part.startswith('band'): return pick(BRSF, .35 + z + .3 * (n[1] > 0))
        if part == 'snout' and line(f, part, p, n, 1): return pick(BRS, .06)
        if part in ('body', 'rear') and n[2] != 0:
            c, r, W, H = cell(f, part, p, n); return pick(BRS, .78 + z * .5) if r == 1 else None                         # polished shine
    step = lambda p: p[1] < 11.8 - (.7 if int(p[0]) % 2 else 0)
    return paint(f, BRS, BRSF, ('head', 0, 2), {'tail': fork(.6, 7.5, 1.3, .85, 3.5), 'dorsal': step, 'dorsal_b': lambda p: step(p) and p[1] < 9.6 + (p[0] - 4.8) * 1.3, 'anal': disc(6.4, 5.6, 1.6), 'pectoral': wing(9.2, 1.7, 1.8)}, ex, tones=(.3, .45), back=.32, belly=.8)


# ================================================================= snails: one model, two skins
DEB = hexes('#2b1d1c', '#3d2926', '#553a33', '#6d4c42', '#866354', '#a17c69', '#bd9a83'); NETH = hexes('#241f23', '#332c31', '#443c41', '#574f53', '#6e666a', '#8b8386')
FLESH = hexes('#6e3323', '#8a432c', '#a95638', '#c66c46', '#de8a5e', '#f0ab80'); SL = hexes('#2f6d2a', '#3f8a38', '#549f49', '#6cb95c', '#86d174', '#a6e592', '#cdf7bb')


def coil(p, cx, cy, pitch=1.6):
    dx, dy = p[0] - cx, p[1] - cy
    return (math.hypot(dx, dy) / pitch - math.atan2(dy, dx) / (2 * math.pi) + .35) % 1


def snail_skin(f, kind, coils, eye_y, eye_x):
    """Skins for any snail built from: foot, foot_tail, skirt*, neck, cheeks, stalk, eye, core, shell*. coils: {shell part: (centre x, y)}"""
    slime = kind == 'slime'; R = SL if slime else FLESH
    def go(p, n, part, s, t):
        z = nz(p, .12, .08); h = height(f, part, p, n)
        if part == 'eye':                                                        # big round eyes: dark pupil with a glint, looking ahead and out
            if n[2] != 0:
                c, r, W, H = cell(f, part, p, n); c = W - 1 - c
                if c in (0, 1) and r in (1, 2): return Sharp((255, 255, 255) if (c, r) == (0, 1) else (26, 22, 34))
            if n[0] > 0:
                r = int((f.eye_top - p[1]) * 2); q = int((abs(p[2] - 8) - f.eye_in) * 2)
                if q in (1, 2) and r in (1, 2): return Sharp((255, 255, 255) if (q, r) == (1, 1) else (26, 22, 34))
            return Sharp((246, 252, 236) if slime else (255, 236, 196))
        if part == 'stalk': return pick(R, .6 + z)
        if part.startswith('skirt'):
            if slime: return pick(SL, .45 + z + .2 * h)
            return pick(NETH, .45 + z + (.3 if h > .6 else -.15 if h < .3 else 0))
        if part in ('foot', 'foot_tail'):
            if n[1] < 0: return pick(R, .9)
            if slime: return pick(SL, .5 + .25 * (1 - h) + z)
            if n[1] == 0 and part == 'foot' and n[2] != 0: return pick(NETH, (.12 if int(p[0] * 2) % 4 == 0 else .62 if h > .6 else .35) + z)      # iron plates, painted on
            return pick(NETH, .4 + z + (.22 if n[1] > 0 and (int(p[0] * 1.2) + int(p[2] * 1.2)) % 2 else 0))
        if part in ('neck', 'cheeks'):
            c, r, W, H = cell(f, part, p, n)
            if part == 'cheeks' and n[2] != 0 and r == H - 2 and W - 1 - c in (0, 1): return Sharp(pick(R, .05))          # little smile
            if part == 'cheeks' and n[2] != 0 and r == H - 3 and W - 1 - c == 2: return Sharp((255, 150, 130) if not slime else (150, 236, 120))
            if part == 'cheeks' and n[0] > 0 and r == H - 2: return Sharp(pick(R, .05))
            return pick(R, .35 + .45 * (1 - h) + z)
        if part == 'core': return pick(SL, .16 + z + .1 * h) if slime else pick(DEB, .1)
        q = None
        if part in coils and n[2] != 0: q = coil(p, *coils[part])
        if slime:
            if q is not None and q < .3: return Sharp(pick(SL, .25) + (215,))
            if not coils and n[1] == 0 and h > .72: return Sharp(pick(SL, .3) + (200,))             # rings of the swirl
            return Sharp(pick(SL, (.95 if n[1] > 0 else .72) + z) + (118 if n[2] else 140,))
        if q is not None: return pick(DEB, .04 + z * .3) if q < .3 else pick(DEB, .42 + .42 * q + z - .12 * (1 - h))
        g = (p[0] * .8) % 1 if n[1] > 0 else (p[1] * .8) % 1
        return pick(DEB, (.14 if g < .28 else .55) + z - (.2 if n[1] < 0 else 0) + (.12 if n[1] > 0 else 0))
    e = next(q for q in f.els if q['name'] == 'eye_n'); f.eye_top, f.eye_in = e['b'][1], 8 - e['b'][2]
    f.paint = go; f.centre = (8, 7.9, 8); f.scale = 22
    return f


def snail_base(name, head=0.0, eye_h=9.4):
    f = Fish(name, 8, 3.0); f.eye_in = .3
    f.box('foot', 3.0, 12.6, 4.0, 5.2, 1.6, 'body'); f.box('foot_tail', .8, 3.0, 4.0, 4.7, 1.0, 'tail')
    for k, x in enumerate((3.4, 5.6, 7.8, 10.0)):                               # iron plates on the debris snail, slime drips on the other
        f.pair(f'skirt{k}', x, x + 1.9, 4.1, 5.3, 1.55, 1.95, 'body', lambda s: dict(origin=[8, 5.3, 8 + s * 1.6], axis='x', angle=-s * 22.5))
    return f


def snail_a(kind):
    """Round coil: a big round shell and a small friendly head."""
    f = snail_base('snail_a'); 
    f.box('neck', 11.4, 13.2, 4.4, 7.4, 1.15, 'body'); f.box('cheeks', 12.2, 14.4, 4.6, 6.9, 1.35, 'body')
    f.pair('stalk', 12.6, 13.4, 6.9, 8.8, .5, 1.2, 'body'); f.pair('eye', 12.3, 13.8, 8.6, 10.1, .3, 1.8, 'body')
    f.box('core', 6.0, 9.2, 6.6, 9.8, 1.2, 'body')
    f.box('shell', 4.4, 11.0, 6.0, 10.8, 2.0, 'body'); f.box('shell_t', 5.4, 10.0, 5.2, 11.8, 1.95, 'body'); f.box('shell_w', 5.4, 9.8, 6.2, 10.6, 2.6, 'body')
    return snail_skin(f, kind, {'shell_w': (7.6, 8.4), 'shell': (7.6, 8.4), 'shell_t': (7.6, 8.4)}, 8.85, 12.3)


def snail_b(kind):
    """Big head: a chunky baby face, eyes on fat stalks, a smaller shell leaning back."""
    f = snail_base('snail_b')
    lean = dict(origin=[7.6, 5.0, 8], axis='z', angle=22.5)
    f.box('neck', 10.6, 12.0, 4.6, 7.4, 1.5, 'body'); f.box('cheeks', 11.4, 14.8, 4.4, 7.8, 1.85, 'body')
    f.pair('stalk', 12.6, 13.6, 7.8, 9.1, .6, 1.6, 'body'); f.eye_in = .35; f.pair('eye', 12.4, 13.9, 8.9, 10.4, .4, 1.9, 'body')
    f.box('core', 6.6, 9.4, 6.0, 8.8, 1.1, 'body', rot=lean)
    f.box('shell', 4.6, 11.2, 5.2, 9.8, 1.85, 'body', rot=lean); f.box('shell_t', 5.6, 10.2, 4.5, 10.6, 1.8, 'body', rot=lean); f.box('shell_w', 5.7, 10.1, 5.4, 9.7, 2.4, 'body', rot=lean)
    return snail_skin(f, kind, {'shell_w': (7.9, 7.5), 'shell': (7.9, 7.5), 'shell_t': (7.9, 7.5)}, 9.25, 12.2)


def snail_c(kind):
    """Swirl top: a shell stacked in rings like a soft-serve, eyes held wide."""
    f = snail_base('snail_c')
    f.box('neck', 11.0, 12.8, 4.4, 7.2, 1.2, 'body'); f.box('cheeks', 12.0, 14.4, 4.6, 7.2, 1.5, 'body')
    tilt = lambda s: dict(origin=[12.9, 7.2, 8 + s * .8], axis='x', angle=s * 22.5)
    f.eye_in = .7; f.pair('stalk', 12.6, 13.4, 7.0, 9.2, .5, 1.2, 'body', tilt); f.pair('eye', 12.3, 13.8, 9.0, 10.5, .15, 1.65, 'body', tilt); f.eye_in = .15
    f.box('core', 6.0, 8.8, 5.8, 9.4, 1.1, 'body')
    f.box('shell', 3.8, 11.0, 5.2, 7.8, 2.7, 'body'); f.box('shell_2', 4.6, 9.8, 7.8, 9.8, 2.05, 'body'); f.box('shell_3', 5.2, 8.6, 9.8, 11.4, 1.4, 'body'); f.box('shell_4', 5.8, 7.4, 11.4, 12.4, .7, 'body')
    return snail_skin(f, kind, {}, 9.25, 12.3)


def snail_flat(name):
    f = Fish(name, 8, 3.2); f.eye_in = .3
    f.box('foot', 3.2, 12.8, 4.0, 5.3, 1.45, 'body'); f.box('foot_tail', 1.0, 3.2, 4.0, 4.8, .95, 'tail')
    return f


def snail_d(kind):
    """The first slime snail, tidied: cube shell, slim neck, tall stalks; bigger eyes with a glint."""
    f = snail_flat('snail_d')
    f.box('cheeks', 11.6, 13.9, 4.6, 7.0, 1.05, 'body'); f.pair('stalk', 12.9, 13.4, 7.0, 9.0, .45, .95, 'body'); f.pair('eye', 12.4, 13.9, 8.8, 10.3, .1, 1.6, 'body')
    f.box('core', 5.8, 9.4, 6.4, 10.0, 1.55, 'body'); f.box('shell', 4.0, 11.0, 5.2, 11.6, 2.4, 'body'); f.box('shell_w', 4.9, 10.1, 6.0, 10.8, 3.0, 'body')
    return snail_skin(f, kind, {'shell_w': (7.5, 8.4)}, 9, 12.4)


def snail_e(kind):
    """Same snail, shell with its corners cut so it reads round, and a lip where the snail comes out."""
    f = snail_flat('snail_e')
    f.box('cheeks', 11.6, 14.0, 4.6, 7.0, 1.2, 'body'); f.pair('stalk', 12.9, 13.4, 7.0, 9.0, .5, 1.0, 'body'); f.pair('eye', 12.4, 13.9, 8.8, 10.3, .15, 1.65, 'body')
    f.box('core', 6.0, 9.2, 6.6, 9.8, 1.4, 'body'); f.box('shell', 4.0, 11.0, 6.2, 10.6, 2.2, 'body'); f.box('shell_t', 5.0, 10.0, 5.2, 11.6, 2.15, 'body'); f.box('shell_w', 5.0, 10.0, 6.2, 10.6, 2.8, 'body')
    f.box('shell_lip', 10.6, 11.6, 5.2, 8.4, 1.7, 'body')
    return snail_skin(f, kind, {'shell_w': (7.5, 8.4), 'shell': (7.5, 8.4), 'shell_t': (7.5, 8.4)}, 9, 12.4)


def snail_f(kind):
    """Same snail, chubbier: a bigger head, the cube shell sitting lower and further back, short fat stalks."""
    f = snail_flat('snail_f')
    f.box('cheeks', 10.8, 14.2, 4.4, 7.4, 1.6, 'body'); f.pair('stalk', 12.7, 13.7, 7.4, 8.8, .4, 1.4, 'body'); f.pair('eye', 12.4, 14.0, 8.6, 10.1, .1, 1.7, 'body')
    f.box('core', 5.2, 8.6, 6.0, 9.2, 1.5, 'body'); f.box('shell', 3.4, 10.4, 5.2, 10.8, 2.4, 'body'); f.box('shell_w', 4.3, 9.5, 5.8, 10.2, 3.0, 'body'); f.box('shell_top', 4.6, 9.2, 10.8, 11.4, 1.7, 'body')
    return snail_skin(f, kind, {'shell_w': (6.9, 8.0)}, 9, 12.4)


# --- round three: Snail D's body and head, simpler faces; no white eyeballs
def snail_d3(kind, face):
    f = snail_flat('snail'); slime = kind == 'slime'; R = SL if slime else FLESH
    f.box('cheeks', 11.6, 13.9, 4.6, 7.0, 1.05, 'body')
    f.box('core', 5.8, 9.4, 6.4, 10.0, 1.55, 'body'); f.box('shell', 4.0, 11.0, 5.2, 11.6, 2.4, 'body'); f.box('shell_w', 4.9, 10.1, 6.0, 10.8, 3.0, 'body')
    if face == 'bead':       # thin stalks, a small dark bead on each, like a real snail
        f.pair('stalk', 12.9, 13.4, 7.0, 9.2, .4, .9, 'body'); f.pair('eye', 12.8, 13.5, 9.2, 9.9, .3, 1.0, 'body')
    elif face == 'feelers':  # the same, with two short feelers low on the face
        f.pair('stalk', 12.7, 13.2, 7.0, 9.2, .4, .9, 'body'); f.pair('eye', 12.6, 13.3, 9.2, 9.9, .3, 1.0, 'body')
        f.pair('feeler', 13.9, 14.9, 5.0, 5.4, .35, .75, 'body')
    elif face == 'knob':     # stalks swell into a knob of the same skin, one dark pixel in it
        f.pair('stalk', 12.9, 13.4, 7.0, 8.8, .45, .95, 'body'); f.pair('eye', 12.6, 13.6, 8.8, 9.8, .2, 1.2, 'body')
    else:                    # 'lid': the round-two eye size, in skin colours, half closed
        f.pair('stalk', 12.9, 13.4, 7.0, 8.8, .45, .95, 'body'); f.pair('eye', 12.4, 13.9, 8.8, 10.3, .1, 1.6, 'body')
    snail_skin(f, kind, {'shell_w': (7.5, 8.4)}, 9, 12.4); base = f.paint; DK = (24, 34, 22) if slime else (34, 20, 22)
    def go(p, n, part, s, t):
        z = nz(p, .1, .08); h = height(f, part, p, n)
        if part.startswith('eye'):
            if face in ('bead', 'feelers'): return Sharp(DK)
            if face == 'knob':
                c, r, W, H = cell(f, part, p, n)
                if n[2] != 0 and r == 0 and c == W - 1: return Sharp(DK)
                if n[0] > 0 and r == 0 and abs(p[2] - 8) > .7: return Sharp(DK)
                return pick(R, .7 if n[1] >= 0 else .4)
            c, r, W, H = cell(f, part, p, n)
            if r == 0 and n[1] == 0: return pick(R, .3)                                   # lid
            if n[2] != 0 and r == 1 and W - 1 - c in (0, 1): return Sharp(DK)
            if n[0] > 0 and r == 1 and int((abs(p[2] - 8) - .1) * 2) in (1, 2): return Sharp(DK)
            return pick(R, .3 if n[1] > 0 else .78)
        if part.startswith('stalk') or part.startswith('feeler'): return pick(R, .5 + z)
        if part == 'cheeks':                                                                   # plain face: only a short mouth at the front corner
            c, r, W, H = cell(f, part, p, n)
            if face != 'bead' and r == H - 2 and (n[0] > 0 or n[2] != 0 and c == W - 1): return Sharp(pick(R, .16))
            return pick(R, .35 + .45 * (1 - h) + z)
        return base(p, n, part, s, t)
    f.paint = go
    return f


# --- Anglowfish: the dark deep-sea skin, no cracks, on four shapes
def angler(shape):
    DK, FN, GL, _ = ANGLOW['deep']; FN = hexes('#2b2738', '#4a445c', '#6a5f78', '#8d7f92')
    f = Fish('anglowfish', 7.6, 3.4); f.centre, f.scale = (7.6, 8.4, 8), 21
    def teeth(xs, y0, y1, zs, tag='t'):
        for x in xs:
            for z in zs: f.box(f'tooth{tag}{x}_{z}', x, x + .4, y0, y1, .2, 'front', zc=z)
    if shape == 'first':
        f.box('head', 8.4, 13.2, 5.6, 10.2, 2.3, 'front'); f.box('jaw', 9.0, 13.8, 4.4, 5.9, 2.1, 'front'); teeth((13.3,), 5.9, 6.5, (6.7, 7.6, 8.4, 9.3))
        f.box('body', 5.0, 8.4, 5.2, 9.4, 1.7, 'body'); f.box('stalk', 3.4, 5.0, 6.2, 8.2, .9, 'body')
        f.fin('tail', .8, 3.4, 5.2, 9.4, 'tail'); f.fin('dorsal', 5.2, 7.6, 9.4, 10.8, 'body'); f.fin('anal', 5.0, 6.8, 4.0, 5.2, 'body'); f.wings('pectoral', 6.6, 8.6, 6.4, 1.9, 3.6, 'body', -22.5)
        f.box('rod', 11.2, 11.6, 10.2, 12.4, .2, 'front', rot=dict(origin=[11.4, 10.2, 8], axis='z', angle=-22.5)); f.box('lure', 12.2, 13.8, 11.6, 13.2, .8, 'front', glow=True)
        masks = {'tail': disc(3.2, 7.3, 2.5, 1, 1.1), 'dorsal': disc(6.6, 9.4, 1.5), 'anal': disc(6, 5.2, 1.3), 'pectoral': wing(7.6, 1.8, 1.9)}; eye = ('head', 1, 2)
    elif shape == 'ball':      # a footballfish: one round ball, little fins, a short lamp on its forehead
        f.box('head', 9.0, 13.0, 4.8, 10.4, 2.6, 'front'); f.box('head_f', 13.0, 13.8, 5.4, 9.2, 2.0, 'front')
        f.box('body', 5.4, 9.0, 4.4, 11.0, 2.9, 'body'); f.box('body_b', 4.4, 5.4, 5.4, 10.0, 2.0, 'body'); f.box('stalk', 3.0, 4.4, 6.6, 8.6, .9, 'body')
        f.fin('tail', .8, 3.0, 5.6, 9.6, 'tail'); f.fin('dorsal', 4.4, 6.4, 10.2, 12.2, 'body'); f.fin('anal', 4.4, 6.0, 3.2, 5.0, 'body'); f.wings('pectoral', 6.0, 8.0, 7.0, 2.9, 4.6, 'body', -22.5)
        f.box('rod', 12.0, 12.4, 10.4, 12.0, .2, 'front', rot=dict(origin=[12.2, 10.4, 8], axis='z', angle=-22.5)); f.box('lure', 12.4, 13.8, 11.6, 13.0, .7, 'front', glow=True)
        masks = {'tail': disc(2.9, 7.6, 2.3), 'dorsal': disc(5.8, 10.4, 1.7), 'anal': disc(5.4, 4.8, 1.5), 'pectoral': wing(7.0, 1.8, 2.9)}; eye = ('head', 1, 2, 1)
    elif shape == 'gape':      # a black seadevil: mouth hanging open, long teeth top and bottom, body tapering away
        f.box('head', 8.6, 13.0, 7.2, 11.0, 2.2, 'front'); f.box('throat', 8.6, 10.4, 5.0, 7.2, 1.9, 'front'); f.box('jaw', 9.4, 14.0, 4.2, 5.2, 2.1, 'front', rot=dict(origin=[9.4, 4.8, 8], axis='z', angle=-0))
        teeth((13.4,), 5.2, 6.6, (6.4, 7.5, 8.5, 9.6), 'a'); teeth((12.4,), 6.0, 7.2, (6.9, 8, 9.1), 'b')
        f.box('body', 5.4, 8.6, 5.2, 10.2, 1.7, 'body'); f.box('body_b', 3.8, 5.4, 6.0, 9.2, 1.1, 'body')
        f.fin('tail', .8, 3.8, 5.2, 10.0, 'tail'); f.fin('dorsal', 4.4, 6.6, 10.0, 11.6, 'body'); f.fin('anal', 4.6, 6.4, 3.8, 5.4, 'body'); f.wings('pectoral', 6.2, 8.0, 6.6, 1.7, 3.2, 'body', -22.5)
        f.box('rod', 11.0, 11.4, 11.0, 13.6, .2, 'front', rot=dict(origin=[11.2, 11.0, 8], axis='z', angle=-45)); f.box('lure', 13.0, 14.4, 12.4, 13.8, .7, 'front', glow=True)
        masks = {'tail': fork(.8, 7.6, .8, 1.2, 3.8), 'dorsal': disc(5.8, 10.2, 1.6), 'anal': disc(5.8, 5.2, 1.5), 'pectoral': wing(7.0, 1.6, 1.7)}; eye = ('head', 1, 1, 1)
    else:                       # 'frog': a monkfish: wide, flat and low, big underbite, the lamp hanging out in front
        f.box('head', 8.4, 13.4, 5.6, 8.6, 3.2, 'front'); f.box('jaw', 9.4, 14.2, 4.6, 5.8, 3.0, 'front'); f.box('brow', 9.0, 11.6, 8.6, 9.4, 2.2, 'front'); teeth((13.7,), 5.8, 6.5, (5.8, 6.9, 8, 9.1, 10.2))
        f.box('body', 5.4, 8.4, 5.2, 8.4, 2.1, 'body'); f.box('body_b', 3.4, 5.4, 5.6, 7.6, 1.2, 'body')
        f.fin('tail', .8, 3.4, 4.8, 8.6, 'tail'); f.fin('dorsal', 4.0, 7.0, 7.8, 9.6, 'body'); f.wings('pectoral', 6.0, 8.6, 5.8, 2.1, 4.6, 'body', -22.5)
        f.box('rod', 10.6, 11.0, 9.4, 12.0, .2, 'front', rot=dict(origin=[10.8, 9.4, 8], axis='z', angle=-45)); f.box('lure', 12.6, 14.0, 10.4, 11.8, .7, 'front', glow=True)
        masks = {'tail': disc(3.2, 6.7, 2.4), 'dorsal': disc(5.8, 8.0, 1.8), 'pectoral': wing(7.3, 2.4, 2.1)}; eye = ('head', 1, 1, 1)
    front = max((e for e in f.els if e['name'].startswith('head')), key=lambda e: e['b'][0])['name']
    def ex(p, n, part, h, z):
        if part == 'lure': return Sharp(GL[7] if fleck(p, 2.6, .55) else GL[5] if fleck(p, 2.2, .35, 5) else GL[4])
        if part.startswith('tooth'): return Sharp((214, 208, 196))
        if part == 'rod': return pick(DK, .3)
        if part == 'jaw' and n[1] > 0 or part == 'throat' and n[0] > 0: return pick(DK, 0)
        if shape == 'ball' and (part == 'head_f' and line(f, part, p, n, 5) or part == 'head' and line(f, part, p, n, 7, 2)): return pick(DK, 0)
    return paint(f, DK, FN, eye, masks, ex, tones=(.3, .55), back=.22, belly=.8, dark=(12, 10, 16) if len(eye) < 4 else (232, 190, 110))


# --- Stonefish, streamlined: smooth boxes, the cobble only in the paint
STONE = hexes('#3c3a39', '#504e4b', '#64615d', '#797670', '#8e8a82', '#a29d93', '#b7b1a5', '#cbc5b7')
STONEF = hexes('#5a4a40', '#7c5f4c', '#9c7354', '#b98a62')
def bump(f, part, p, n):
    """Painted lumps, 3 texels wide in staggered rows: lit along the top, shaded underneath. Some are left out, so it stays calm."""
    c, r, W, H = cell(f, part, p, n); k = c // 4 if (r // 3) % 2 == 0 else (c + 2) // 4
    c = c % 4 if (r // 3) % 2 == 0 else (c + 2) % 4
    if (k * 7 + r // 3 * 5 + len(part) * 3 + (n[2] > 0) * 2) % 5 < 2: return 0
    if c == 3: return -.07
    return (.2 if c < 2 else .1, .03, -.17)[r % 3]


def stonefish(shape):
    f = Fish('stonefish', 7.6, 3.4); f.centre, f.scale = (7.4, 7.0, 8), 21
    if shape == 'plain':      # today's outline without the lumps, cubes and stuck-on eyes
        f.box('head', 9.8, 13.4, 4.8, 8.0, 2.3, 'front'); f.box('jaw', 13.4, 14.4, 5.2, 7.4, 1.6, 'front')
        f.box('body', 5.2, 9.8, 4.8, 8.8, 2.0, 'body'); f.box('rear', 3.0, 5.2, 5.4, 7.8, 1.2, 'body')
        f.fin('tail', .6, 3.0, 4.6, 8.6, 'tail'); f.fin('dorsal', 4.8, 9.8, 8.4, 10.0, 'body'); f.wings('pectoral', 7.2, 10.2, 5.6, 2.0, 4.6, 'body', -22.5)
        masks = {'tail': disc(3.0, 6.6, 2.3), 'dorsal': lambda p: p[1] < 9.0 + .9 * (int(p[0] * 2) % 3 != 0) - max(0, 6 - p[0]) * .6, 'pectoral': wing(8.7, 2.5, 2.0)}; eye, mr = ('head', 1, 1, 1), 1
    elif shape == 'wedge':    # low and wide at the front, sloping in one line to a narrow tail
        f.box('head', 9.4, 13.6, 4.6, 7.8, 2.9, 'front'); f.box('jaw', 13.6, 14.4, 4.9, 7.2, 2.1, 'front')
        f.box('body', 6.2, 9.4, 4.6, 8.4, 2.3, 'body'); f.box('rear', 3.8, 6.2, 4.9, 7.6, 1.5, 'body'); f.box('stalk', 2.6, 3.8, 5.2, 6.8, .8, 'body')
        f.fin('tail', .4, 2.6, 4.4, 7.8, 'tail'); f.fin('dorsal', 3.6, 9.4, 7.4, 9.4, 'body'); f.wings('pectoral', 6.8, 10.0, 5.2, 2.3, 5.0, 'body', 0)
        masks = {'tail': disc(2.8, 6.1, 2.3), 'dorsal': lambda p: p[1] < 7.2 + (p[0] - 3.4) * .33 + .5 * (int(p[0] * 2) % 2), 'pectoral': wing(8.6, 2.7, 2.3)}; eye, mr = ('head', 1, 1, 1), 1
    else:                      # 'round': a chubby boulder of a fish, rounded by steps, tiny fins
        f.box('head', 10.2, 13.0, 4.8, 8.6, 2.4, 'front'); f.box('jaw', 13.0, 14.0, 5.0, 7.6, 1.8, 'front')
        f.box('body', 5.8, 10.2, 4.4, 9.6, 2.6, 'body'); f.box('rear', 4.2, 5.8, 5.2, 8.8, 1.8, 'body'); f.box('stalk', 2.8, 4.2, 5.8, 7.6, .9, 'body')
        f.fin('tail', .6, 2.8, 4.8, 8.6, 'tail'); f.fin('dorsal', 5.4, 9.4, 9.4, 10.6, 'body'); f.wings('pectoral', 7.4, 9.8, 5.8, 2.6, 4.6, 'body', -22.5)
        masks = {'tail': disc(2.8, 6.7, 2.2), 'dorsal': lambda p: p[1] < 9.8 + .7 * (int(p[0] * 2) % 2), 'pectoral': wing(8.6, 2.1, 2.6)}; eye, mr = ('head', 0, 2, 1), 2
    def ex(p, n, part, h, z):
        if part == 'jaw' and line(f, part, p, n, mr): return pick(STONE, 0)
        if part in masks: return None
        return pick(STONE, (.92 if n[1] < 0 else .5 if n[1] > 0 else .42 + .3 * (1 - h)) + (0 if n[1] < 0 else bump(f, part, p, n)))
    paint(f, STONE, STONEF, eye, masks, ex); f.name = 'stonefish'
    return f


# --- Stonefish, round two: B with a real stonefish's face; four flat stone greys, hard edges, nothing blended
COB = hexes('#4f4d4a', '#6d6a66', '#8b8780', '#aca79d')
def warts(f, part, p, n, z):
    """Crisp cobbles: 2-3 texel stones with a lit top-left texel and a dark one beneath; flat grey between."""
    c = math.floor((p[0] if not n[0] else p[2]) * 2); r = 40 - math.floor((p[2] if n[1] else p[1]) * 2)
    row = r // 2; c += (row % 2) * 2; k = c // 4
    if (k * 5 + row * 3 + (n[1] != 0)) % 4 == 0: return None
    if r % 2 == 0: return 3 if c % 4 == 0 else 2 if c % 4 < 3 else None
    return 0 if c % 4 in (1, 2) else None


def stonefish2(shape):
    f = Fish('stonefish', 7.6, 3.4); f.centre, f.scale = (7.4, 7.0, 8), 21
    spines = lambda lo, hi, k: (lambda p: p[1] < lo + (hi if int((p[0] - .0) * 2) % 2 else k))
    if shape == 'b1':          # B, mouth turned up: the lower jaw closes the face and stands above the snout
        f.box('head', 9.4, 13.0, 4.6, 7.8, 2.8, 'front'); f.box('jaw', 13.0, 14.2, 4.8, 8.0, 2.2, 'front'); f.box('brow', 10.4, 12.0, 7.8, 8.6, 1.9, 'front')
        f.box('body', 6.2, 9.4, 4.6, 8.4, 2.3, 'body'); f.box('rear', 3.8, 6.2, 4.9, 7.6, 1.5, 'body'); f.box('stalk', 2.6, 3.8, 5.2, 6.8, .8, 'body')
        f.fin('tail', .4, 2.6, 4.4, 7.8, 'tail'); f.fin('dorsal', 3.8, 9.4, 7.4, 9.6, 'body'); f.wings('pectoral', 7.0, 10.2, 5.2, 2.3, 5.2, 'body', 0)
        masks = {'tail': disc(2.8, 6.1, 2.3), 'dorsal': spines(8.2, 1.2, .3), 'pectoral': wing(8.8, 2.8, 2.3)}; eye = ('brow', 0, 0, 1)
    elif shape == 'b2':        # frog-mouthed: head tipped up in two steps, jaw jutting, big round pectoral fans
        f.box('head', 9.8, 12.6, 4.6, 8.4, 3.0, 'front'); f.box('snout', 12.6, 13.4, 4.6, 7.4, 2.7, 'front'); f.box('jaw', 13.4, 14.4, 5.0, 8.2, 2.3, 'front')
        f.box('body', 6.4, 9.8, 4.6, 8.0, 2.4, 'body'); f.box('rear', 4.0, 6.4, 4.8, 7.2, 1.6, 'body'); f.box('stalk', 2.8, 4.0, 5.0, 6.6, .8, 'body')
        f.fin('tail', .4, 2.8, 4.0, 7.8, 'tail'); f.fin('dorsal', 4.0, 9.8, 7.0, 9.2, 'body'); f.wings('pectoral', 6.6, 10.8, 5.4, 2.4, 6.2, 'body', -22.5)
        masks = {'tail': disc(3.0, 5.9, 2.4), 'dorsal': spines(7.9, 1.2, .4), 'pectoral': wing(9.0, 3.7, 2.4)}; eye = ('head', 1, 0, 1)
    elif shape == 'b3':        # hunched: the back rises to a lump behind the head, tall stiff spines, mouth straight up
        f.box('head', 10.0, 13.0, 4.4, 7.4, 2.7, 'front'); f.box('jaw', 13.0, 14.2, 4.6, 7.8, 2.1, 'front'); f.box('brow', 11.2, 12.4, 7.4, 8.2, 2.2, 'front')
        f.box('hump', 6.8, 10.0, 4.4, 9.0, 2.4, 'body'); f.box('body', 4.8, 6.8, 4.6, 8.0, 1.8, 'body'); f.box('rear', 3.0, 4.8, 5.0, 7.0, 1.1, 'body')
        f.fin('tail', .8, 3.0, 4.2, 7.8, 'tail'); f.fin('dorsal', 4.8, 10.0, 7.8, 10.6, 'body'); f.wings('pectoral', 7.0, 10.0, 5.4, 2.4, 5.0, 'body', -22.5)
        masks = {'tail': disc(3.0, 6.0, 2.2), 'dorsal': lambda p: p[1] < (8.8 if p[0] > 6.8 else 7.8) + (1.6 if int(p[0] * 2) % 2 else .2), 'pectoral': wing(8.6, 2.5, 2.4)}; eye = ('brow', 0, 0, 1)
    else:                       # 'rock': a cobblestone with a face: one block, mouth across its top edge, stubby tail
        f.box('head', 5.0, 12.2, 4.0, 10.2, 3.2, 'front'); f.box('jaw', 12.2, 13.2, 4.6, 9.0, 2.4, 'front')
        f.box('body', 3.8, 5.0, 5.0, 8.8, 2.2, 'body'); f.fin('tail', 1.2, 3.8, 5.0, 9.0, 'tail'); f.wings('pectoral', 7.4, 9.8, 4.8, 3.2, 5.0, 'front', -22.5); f.pair('stub', 7.0, 8.2, 10.2, 10.8, .6, 1.8, 'front')
        masks = {'tail': disc(3.8, 7.0, 2.2), 'pectoral': wing(8.6, 2.2, 3.2)}; eye = ('head', 1, 3, 1)
    def ex(p, n, part, h, z):
        if part in masks: return Sharp(STONEF[1 if int((p[1] if part == 'tail' else p[0]) * 2) % 2 else 2])
        if part == 'jaw':                                               # mouth: dark along the top of the lower jaw, corners turned down
            if n[1] > 0 or n[0] < 0: return Sharp((38, 32, 32))
            c, r, W, H = cell(f, part, p, n)
            if n[2] != 0 and c == 0 and r < 3: return Sharp((38, 32, 32))
            if r == 0: return Sharp(COB[3])                             # lip
        if n[1] < 0: return Sharp(COB[2])
        w = warts(f, part, p, n, z)
        return Sharp(COB[w] if w is not None else COB[1])
    paint(f, STONE, STONEF, eye, masks, ex); f.name = 'stonefish'
    return f


# --- Ice Shard fish (Ad Astra: ice shards freeze into cryo fuel). Colours are the Ice Shard item's own.
ICE = hexes('#4b6174', '#627998', '#7991bc', '#98bad6', '#c6d7f1', '#e8effa', '#ffffff')
def icefish(kind):
    f = Fish('ice', 7.6, 3.4); f.centre, f.scale = (7.8, 7.6, 8), 21; crystals = ('shard',)
    if kind == 'shardine':     # a sardine: slim, silver, a row of spots; shards for a back fin
        f.box('head', 10.6, 14.0, 6.0, 8.6, 1.1, 'front'); f.box('body', 6.0, 10.6, 5.8, 9.0, 1.2, 'body'); f.box('rear', 3.4, 6.0, 6.4, 8.6, .8, 'body')
        for i, (x, t) in enumerate(((9.4, 11.0), (8.2, 11.6), (7.0, 10.6))): f.box(f'shard{i}', x - .4, x + .4, 8.6, t, .4, 'body', rot=dict(origin=[x, 9, 8], axis='z', angle=22.5))
        f.fin('tail', .6, 3.4, 5.4, 9.6, 'tail'); f.fin('anal', 5.0, 7.0, 4.8, 6.0, 'body'); f.wings('pectoral', 9.2, 10.8, 6.4, 1.2, 2.4, 'body', -22.5)
        masks = {'tail': fork(.6, 7.5, .8, 1.0, 3.4), 'anal': disc(6.2, 6.0, 1.2), 'pectoral': wing(10, 1.2, 1.2)}; eye = ('head', 1, 1, 1); ramp = ICE
        def ex(p, n, part, h, z):
            if part in ('body', 'head') and n[2] != 0:
                c, r, W, H = cell(f, part, p, n)
                if r == 2 and part == 'body' and c % 2: return Sharp(ICE[0])
                if r < 2: return Sharp(ICE[1 if r == 0 else 2])
    elif kind == 'cryodile':   # a crocodile icefish: long flat snout, see-through pale body, big fan fins
        f.box('head', 9.6, 12.2, 5.8, 8.6, 1.9, 'front'); f.box('snout', 12.2, 15.2, 6.2, 7.4, 1.3, 'front'); f.box('jaw', 12.2, 14.8, 5.6, 6.2, 1.2, 'front')
        f.box('body', 6.0, 9.6, 5.8, 8.4, 1.5, 'body'); f.box('rear', 2.8, 6.0, 6.2, 7.8, .9, 'body')
        f.fin('tail', .6, 2.8, 5.4, 8.6, 'tail'); f.fin('dorsal', 6.6, 9.4, 8.4, 11.0, 'body'); f.fin('dorsal2', 3.0, 6.0, 7.8, 9.0, 'body'); f.fin('anal', 3.0, 6.0, 5.0, 6.2, 'body'); f.wings('pectoral', 7.4, 10.4, 6.4, 1.5, 4.4, 'body', -22.5)
        masks = {'tail': disc(2.8, 7.0, 2.1), 'dorsal': lambda p: p[1] < 8.4 + (p[0] - 6.4) * .95, 'dorsal2': yes, 'anal': yes, 'pectoral': wing(9, 2.7, 1.5)}; eye = ('head', 0, 1, 1); ramp = ICE[2:]
        def ex(p, n, part, h, z):
            if part == 'jaw' and n[2] != 0:
                c, r, W, H = cell(f, part, p, n)
                if c % 2 == 0: return Sharp(ICE[6])
            if part in ('body', 'rear') and n[2] != 0:
                if int(p[0]) % 3 == 0 and h > .4: return pick(ICE, .3) + (225,)
                return pick(ICE[2:], .35 + .5 * (1 - h) + z) + (200,)
    elif kind == 'char':       # an arctic char: a proper trout shape, dark back, pale spots, frosted belly, icicles under the chin
        f.box('head', 10.4, 13.8, 5.4, 9.2, 1.6, 'front'); f.box('jaw', 11.6, 14.2, 4.8, 5.8, 1.3, 'front'); f.box('body', 6.0, 10.4, 5.0, 10.0, 1.8, 'body'); f.box('rear', 3.6, 6.0, 6.0, 9.2, 1.1, 'body')
        for i, (x, y) in enumerate(((12.0, 3.8), (13.0, 3.2), (11.0, 4.2))): f.box(f'shard{i}', x - .25, x + .25, y, 5.0, .25, 'front')
        f.fin('tail', .8, 3.6, 5.2, 10.0, 'tail'); f.fin('dorsal', 6.8, 9.2, 10.0, 11.6, 'body'); f.fin('adipose', 4.4, 5.4, 9.2, 10.0, 'body'); f.fin('anal', 4.8, 6.6, 4.2, 5.8, 'body'); f.wings('pectoral', 9.2, 10.8, 5.6, 1.8, 3.4, 'body', -22.5)
        masks = {'tail': fork(.8, 7.6, .5, 1.1, 3.6), 'dorsal': lambda p: p[1] < 11.6 - (9.2 - p[0]) * .4, 'adipose': yes, 'anal': disc(5.8, 5.6, 1.4), 'pectoral': wing(10, 1.5, 1.8)}; eye = ('head', 1, 1, 1); ramp = ICE[:6]
        def ex(p, n, part, h, z):
            if part in ('body', 'rear', 'head') and n[2] != 0 and h > .4 and fleck(p, 2.2, .76): return Sharp(ICE[4])
            if part in ('body', 'jaw', 'rear') and n[2] != 0 and h < .3: return Sharp(ICE[5])
    elif kind == 'cryoi':      # a koi: white with blocks of frozen blue, whiskers, trailing fins
        f.box('head', 10.6, 13.6, 5.6, 8.8, 1.7, 'front'); f.box('snout', 13.6, 14.2, 5.8, 7.4, 1.1, 'front'); f.pair('whisker', 13.4, 13.8, 4.8, 5.8, 1.1, 1.4, 'front')
        f.box('body', 6.0, 10.6, 5.2, 9.6, 2.0, 'body'); f.box('rear', 3.6, 6.0, 6.0, 8.8, 1.2, 'body')
        f.fin('tail', .2, 3.6, 4.6, 10.4, 'tail'); f.fin('dorsal', 5.6, 9.8, 9.4, 11.4, 'body'); f.fin('anal', 4.6, 6.4, 3.8, 5.6, 'body'); f.wings('pectoral', 8.4, 10.8, 5.8, 2.0, 4.6, 'body', -22.5)
        masks = {'tail': fork(.2, 7.5, .5, 1.0, 3.6), 'dorsal': lambda p: p[1] < 9.6 + (p[0] - 5.0) * .4, 'anal': disc(5.8, 5.4, 1.7), 'pectoral': wing(9.6, 2.4, 2.0)}; eye = ('head', 1, 1, 1); ramp = ICE[3:]
        def ex(p, n, part, h, z):
            if part in ('body', 'rear', 'head'):
                v = n3(math.floor(p[0] * 2) / 2, math.floor(p[1] * 2) / 2, math.floor(p[2] * 2) / 2, sc=.42)
                if n[1] >= 0 and h > .3 and v > .52: return Sharp(ICE[1 if v > .64 else 2])
                return Sharp(ICE[6 if h > .5 else 5])
            if part == 'whisker': return Sharp(ICE[2])
    else:                       # 'crystal': not a real fish: a cluster of ice shards swimming along
        f.box('body', 5.4, 11.0, 6.0, 9.0, 1.5, 'body'); f.box('head', 11.0, 13.0, 6.4, 8.6, 1.1, 'front'); f.box('snout', 13.0, 14.6, 6.9, 7.9, .5, 'front'); f.box('rear', 3.4, 5.4, 6.8, 8.2, .7, 'body')
        for i, (x, a, b, w, ang) in enumerate(((9.6, 8.4, 12.4, .6, 22.5), (8.0, 8.4, 11.6, .5, 45), (6.4, 8.2, 10.6, .4, 45), (8.8, 3.6, 6.4, .5, -22.5))): f.box(f'shard{i}', x - w, x + w, a, b, w, 'body', rot=dict(origin=[x, 8.6 if a > 6 else 6.2, 8], axis='z', angle=ang))
        f.box('shard_t1', .8, 3.8, 8.0, 8.8, .4, 'tail', rot=dict(origin=[3.8, 7.6, 8], axis='z', angle=-22.5)); f.box('shard_t2', 1.2, 3.8, 6.2, 7.0, .4, 'tail', rot=dict(origin=[3.8, 7.4, 8], axis='z', angle=22.5))
        masks = {}; eye = ('head', 0, 1, 1); ramp = ICE[2:]
        def ex(p, n, part, h, z):
            if part in ('body', 'rear') and n[2] != 0:
                c, r, W, H = cell(f, part, p, n); k = (c + r) % 7
                return Sharp(ICE[6] if k == 0 else ICE[4] if k < 3 else ICE[3] if k < 6 else ICE[2])
    def go(p, n, part, h, z):
        if part.startswith('shard'):                                    # an ice shard: a white edge, clear blue middle
            c, r, W, H = cell(f, part, p, n)
            return Sharp((ICE[6] if c == W - 1 or r == 0 else ICE[4] if (c + r) % 3 else ICE[3]) + (225,))
        return ex(p, n, part, h, z)
    paint(f, ramp, ICE[2:6], eye, masks, go, dark=(24, 32, 48))
    return f


SETS = {
    'glowstone': [(glowfish, 'Glowfish', 'blowfish'), (anglowfish, 'Anglowfish', 'anglerfish, glowstone lure'), (glowfin, 'Glowfin Tuna', 'yellowfin tuna')],
    'lapis': [(lapistang, 'Lapistang', 'blue tang, pyrite-gold tail'), (lazulionfish, 'Lazulionfish', 'lionfish'), (betta, 'Betta Lazuli', 'betta')],
    'emerald': [(emeray, 'Emeray', 'manta ray, cut like a gem'), (emerowana, 'Emerowana', 'arowana, the money fish'), (cowmerald, 'Cowmerald', 'longhorn cowfish')],
    'dorado': [(bull_mahi, 'Dorado A', 'bull mahi-mahi, tall brow and crest'), (chubby_mahi, 'Dorado B', 'chubby mahi-mahi'), (river_dorado, 'Dorado C', 'golden river dorado')],
    'red_lampfish': [(lampfish_a, 'Red Lampfish A', 'the current fish, jaw fixed'), (lampfish_b, 'Red Lampfish B', 'lanternfish, round lamps'), (lampfish_c, 'Red Lampfish C', 'flashlight fish, glowing cheeks')],
    'sea_brass': [(brass_a, 'Sea Brass A', 'plump sea bream'), (brass_b, 'Sea Brass B', 'sea bass'), (brass_c, 'Sea Brass C', 'bream with bands and rivets')],
    'snail': [(lambda: snail_a('debris'), 'Snail A: Debris', 'round coil'), (lambda: snail_a('slime'), 'Snail A: Slime', 'same model'),
              (lambda: snail_b('debris'), 'Snail B: Debris', 'big head, leaning shell'), (lambda: snail_b('slime'), 'Snail B: Slime', 'same model'),
              (lambda: snail_c('debris'), 'Snail C: Debris', 'swirl top, wide eyes'), (lambda: snail_c('slime'), 'Snail C: Slime', 'same model')],
    'snail_2': [(lambda: snail_d('slime'), 'Snail D: Slime', 'the first slime snail, better eyes'), (lambda: snail_d('debris'), 'Snail D: Debris', 'same model'),
                (lambda: snail_e('slime'), 'Snail E: Slime', 'rounder shell with a lip'), (lambda: snail_e('debris'), 'Snail E: Debris', 'same model'),
                (lambda: snail_f('slime'), 'Snail F: Slime', 'chubby head, short stalks'), (lambda: snail_f('debris'), 'Snail F: Debris', 'same model')],
    'anglowfish': [(lambda: anglowfish('brown'), 'Texture 1', 'brown with glowing spots (the first)'), (lambda: anglowfish('deep'), 'Texture 2', 'deep-sea dark, glowing cracks'),
                   (lambda: anglowfish('glowstone'), 'Texture 3', 'all glowstone'), (lambda: anglowfish('nether'), 'Texture 4', 'netherrack red, glowing spots'),
                   (lambda: anglowfish('belly'), 'Texture 5', 'blue-grey, glowing belly')],
    'snail_3': [(lambda k=k, x=x: snail_d3(k, x), f'Face {a}: {k.title()}', t if k == 'slime' else 'same model') for a, x, t in (('1', 'bead', 'thin stalks, dark beads, no mouth'), ('2', 'feelers', 'dark beads, two short feelers, small mouth'), ('3', 'knob', 'stalk ends in a knob, one dark pixel'), ('4', 'lid', 'skin-coloured eyes, half closed')) for k in ('slime', 'debris')],
    'anglowfish_2': [(lambda x=x: angler(x), f'Model {i}', t) for i, (x, t) in enumerate((('first', 'the first shape, dark skin, no cracks'), ('ball', 'footballfish: round, small lamp'), ('gape', 'black seadevil: open mouth, long teeth'), ('frog', 'monkfish: wide and flat, underbite')), 1)],
    'stonefish': [(lambda x=x: stonefish(x), f'Stonefish {a}', t) for a, x, t in (('A', 'plain', 'the same outline, smooth'), ('B', 'wedge', 'low, wide head, one sloping line to the tail'), ('C', 'round', 'round like a boulder, small fins'))],
    'stonefish_2': [(lambda x=x: stonefish2(x), f'Stonefish {a}', t) for a, x, t in (('B1', 'b1', 'B, with the jaw turned up and eyes on top'), ('B2', 'b2', 'frog mouth, big fan fins'), ('B3', 'b3', 'humped back, tall stiff spines'), ('D', 'rock', 'very different: a cobblestone with a face'))],
    'ice': [(lambda x=x: icefish(x), a, t) for a, x, t in (('Shardine', 'shardine', 'sardine; ice shards for a back fin'), ('Cryodile', 'cryodile', 'crocodile icefish, a real Antarctic fish; part see-through'), ('Arctic Shard', 'char', 'arctic char; icicle beard'), ('Cryoi', 'cryoi', 'koi in frozen blue and white'), ('Icicle Pike', 'crystal', 'made of ice shards'))],
}
