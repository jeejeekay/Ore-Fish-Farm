"""Paints fish tank-model textures in a soft "painted" vanilla style (like the cod and salmon), by where each texel
sits on the fish (tools/fishtex.py maps texels to points on the shape).

  python tools/paint_fish.py <fish> [out.png]     fish: ironpaima, dorado, obsidmarlin

Each fish is: a shape, colour ramps (dark to light) for its materials, and a function choosing ramp + tone for a
point. Tones get a little smooth noise and are snapped to the ramp, then each texel is blended a little with the
points around it on the fish (BLUR) for softer transitions; eyes and other SHARP details are not blended. Eyes are a
single dot on each side of the head (like cod and salmon). Re-running overwrites the texture, hand edits included.
"""
import math, sys, random
from PIL import Image
sys.path.insert(0, 'tools')
import fishtex

TEX = 'common/src/main/resources/assets/orefishfarm/textures/item/fish'


def hexes(*h): return [tuple(int(x[i:i + 2], 16) for i in (1, 3, 5)) for x in h]


def noise(seed):
    """Smooth 3D value noise in about 0..1 (cell size 1 model unit)."""
    rnd = random.Random(seed); g = {}
    def v(i, j, k):
        if (i, j, k) not in g: g[(i, j, k)] = rnd.random()
        return g[(i, j, k)]
    def f(x, y, z, sc=1.0):
        x, y, z = x / sc, y / sc, z / sc
        i, j, k = math.floor(x), math.floor(y), math.floor(z); a, b, c = x - i, y - j, z - k
        a, b, c = a * a * (3 - 2 * a), b * b * (3 - 2 * b), c * c * (3 - 2 * c)
        def l(p, q, t): return p + (q - p) * t
        return l(l(l(v(i, j, k), v(i + 1, j, k), a), l(v(i, j + 1, k), v(i + 1, j + 1, k), a), b),
                 l(l(v(i, j, k + 1), v(i + 1, j, k + 1), a), l(v(i, j + 1, k + 1), v(i + 1, j + 1, k + 1), a), b), c)
    return f


class Sharp(tuple):
    """A colour that is not blended with its neighbours (eye dots and other small details)."""


BLUR = (0.45, 0.3)   # weight kept by the texel itself, and how far (model units) the neighbour samples reach


def pick(ramp, tone):
    return ramp[max(0, min(len(ramp) - 1, int(round(tone * (len(ramp) - 1)))))]


def side_height(p, n, e):
    """0 at the belly, 1 at the back, across this box (top faces 1, bottom faces 0)."""
    if n[1] > 0: return 1.0
    if n[1] < 0: return 0.0
    y0, y1 = e['from'][1], e['to'][1]
    return (p[1] - y0) / (y1 - y0) if y1 > y0 else 0.5


def is_eye(p, n, eye, r=0.26):
    return n[2] != 0 and abs(p[0] - eye[0]) < r and abs(p[1] - eye[1]) < r


# ---------------------------------------------------------------- Ironpaima: iron scales, rusty tail end
def ironpaima():
    iron = hexes('#2f3338', '#454a50', '#5d6268', '#767b81', '#8f9499', '#a9adb1', '#c4c7ca', '#dcdedf')
    rust = hexes('#5a2a1c', '#7a3a24', '#97492b', '#b25e38', '#c9804f', '#d8a47e')
    n1, n2 = noise(11), noise(12)
    x_min, x_max = 0.0, 14.5
    eye = (13.2, 7.5)
    def paint(p, n, e, face, s, t):
        part = e['part']; h = side_height(p, n, e); xn = (p[0] - x_min) / (x_max - x_min)
        soft = (n1(*p, sc=1.6) - 0.5) * 0.22 + (n2(*p, sc=0.6) - 0.5) * 0.08
        if part == 'tail':  # arapaima tail: rust red, darker rim
            edge = min(t, 1 - t, s) < 0.2
            return pick(rust, 0.25 + soft + (0 if edge else 0.25) + 0.2 * s)
        if part == 'dorsal':                                # rusty red-orange like the tail, darker at the base
            return pick(rust, 0.3 + soft + 0.25 * (1 - t))
        if 'fin' in part:
            return pick(rust, 0.35 + soft)
        if part in ('head', 'mid'):                         # mid: the deep gill section behind the head
            if part == 'head' and is_eye(p, n, eye): return Sharp((22, 22, 24))
            tone = 0.35 + 0.6 * (1 - h) + soft             # darker crown, pale throat
            if n[1] > 0: tone = 0.22 + soft   # same dark iron back as the body
            if part == 'head' and n[0] > 0: tone = 0.5 + soft   # snout
            if part == 'mid' and n[2] != 0 and p[0] < 10.25 and n[1] == 0: tone -= 0.18   # gill cover edge
            return pick(iron, tone)
        # body: big painted scales, iron grey fading to rust toward the tail, pale belly
        tone = 0.3 + 0.65 * (1 - h) + soft
        edge = False
        if n[1] == 0 and n[2] != 0:
            u, v = p[0] * 1.1, p[1] * 1.4 + (0.5 if int(p[0] * 1.1) % 2 else 0)
            fu, fv = u - math.floor(u), v - math.floor(v)
            edge = fu < 0.3 or fv < 0.25
            if edge: tone -= 0.1                            # soft scale edges
            elif fu > 0.62 and fv > 0.6: tone += 0.08       # scale shine
        if n[1] > 0: tone = 0.22 + soft                     # back
        if n[1] < 0: tone = 0.92 + soft * 0.5               # belly
        # rust creeps in toward the tail: scale centres first, then everything
        rust_amt = max(0.0, (0.55 - xn) / 0.45) + (n1(p[0], p[1], p[2], sc=0.9) - 0.5) * 0.5
        if n[1] >= 0 and rust_amt > (0.55 if not edge else 0.85):
            return pick(rust, tone * 0.8 + 0.1)
        return pick(iron, tone)
    def alpha(p, n, e):   # the tail narrows where it joins the body: its two corners there are see-through
        return 0 if e['part'] == 'tail' and p[0] > 1.2 and (p[1] > 8.4 or p[1] < 6.5) else 255
    paint.alpha = alpha
    paint.fresh = True    # head and mid have their own texture spots now (they shared texels in the drawn texture)
    return 'ironpaima', 'ironpaima', paint


# ---------------------------------------------------------------- Dorado: raw gold, ochre back, specks
def dorado():
    gold = hexes('#8a520c', '#a8660f', '#c47f14', '#da9a1d', '#eab42c', '#f5cb40', '#fadd63', '#fdeb93', '#fff6c8')
    n1, n2, n3 = noise(21), noise(22), noise(23)
    eye = (13.1, 8.7)
    def paint(p, n, e, face, s, t):
        part = e['part']; h = side_height(p, n, e)
        soft = (n1(*p, sc=1.5) - 0.5) * 0.2 + (n2(*p, sc=0.5) - 0.5) * 0.08
        if part == 'tail':
            fork = abs(t - 0.5) * 2
            return pick(gold, 0.35 + 0.35 * fork + soft - 0.15 * (1 - s))
        if part.startswith('dorsal') or part == 'anal':
            ray = (p[0] * 1.6) % 1 < 0.35
            return pick(gold, (0.22 if ray else 0.34) + 0.3 * (1 - t) * (part == 'anal') + soft)
        if part == 'pectoral':
            return pick(gold, 0.5 + soft)
        if part == 'head' and is_eye(p, n, eye): return Sharp((30, 18, 6))
        tone = 0.2 + 0.78 * (1 - h) + soft                      # amber back -> bright gold -> pale belly
        if n[1] > 0: tone = 0.18 + soft
        if n[1] < 0: tone = 0.95 + soft * 0.4
        if part == 'head' and n[0] > 0: tone = 0.45 + soft       # blunt forehead
        # raw-gold specks on the flanks
        if n[2] != 0 and 0.3 < h < 0.8 and part != 'head' and n3(p[0] * 2, p[1] * 2, p[2], sc=0.6) > 0.8: tone -= 0.22
        return pick(gold, tone)
    return 'dorado', 'dorado', paint


# ---------------------------------------------------------------- Obsidmarlin: obsidian back and sail, light belly
def obsidmarlin():
    obs = hexes('#0b0812', '#140f20', '#1e1630', '#2b2043', '#3b2c5a', '#523e7a')
    glint = hexes('#6c52a0', '#8f72c6')
    pale = hexes('#7e7896', '#9c97b0', '#b9b5c8', '#d3d0dc', '#e9e7ef')
    n1, n2, n3 = noise(31), noise(32), noise(33)
    eye = (13.3, 7.9)
    def paint(p, n, e, face, s, t):
        part = e['part']; h = side_height(p, n, e)
        soft = (n1(*p, sc=1.4) - 0.5) * 0.22 + (n2(*p, sc=0.5) - 0.5) * 0.1
        sparkle = n3(p[0] * 4, p[1] * 4, p[2] * 4, sc=0.5) > 0.82
        if part in ('sail', 'dorsal_2'):
            ray = (p[0] * 1.4) % 1 < 0.3
            if sparkle and t > 0.25: return pick(glint, 0.3 + soft)
            return pick(obs, 0.45 + (0.2 if ray else 0) + 0.25 * t + soft)
        if part in ('tail', 'bill', 'stalk'):
            return pick(obs, 0.3 + soft + (0.15 if part == 'tail' and abs(t - 0.5) < 0.2 else 0))
        if part.startswith('pectoral') or part == 'anal':
            return pick(obs, 0.45 + soft)
        if part == 'head' and is_eye(p, n, eye): return Sharp((214, 202, 240))
        if n[1] > 0: return pick(glint, 0.2) if sparkle else pick(obs, 0.3 + soft)
        if n[1] < 0: return pick(pale, 0.85 + soft * 0.4)
        # sides: obsidian above the line, a soft lilac band, light belly with faint marlin bars
        line = 0.5 + (n1(p[0], 0, 0, sc=2.0) - 0.5) * 0.18
        if h > line + 0.08:
            return pick(glint, 0.3 + soft) if sparkle else pick(obs, 0.25 + 0.4 * (h - line) + soft)
        if h > line - 0.06:
            return pick(pale, 0.05 + soft * 0.5)
        bar = n[2] != 0 and (p[0] * 0.9) % 1 < 0.22 and part != 'head'
        return pick(pale, 0.5 + 0.5 * (1 - h / max(line, 0.01)) - (0.3 if bar else 0) + soft * 0.5)
    return 'obsidmarlin', 'obsidmarlin', paint


FISH = {'ironpaima': ironpaima, 'dorado': dorado, 'obsidmarlin': obsidmarlin}


# ---------------------------------------------------------------- shared bits for the rest
def spot(nf, p, scale, thresh):
    """True on a scattered spot pattern (nf is a noise function)."""
    return nf(p[0] * scale, p[1] * scale, p[2] * scale, sc=0.7) > thresh


def eye_block(p, n, e, pupil, rim):
    """A raised eye block (mudskipper, stonefish): a dark pupil dot on its outer face, the rest in the rim colour."""
    out = (e['from'][2] + e['to'][2]) / 2 < 8
    facing = (n[2] < 0) if out else (n[2] > 0)
    cy = (e['from'][1] + e['to'][1]) / 2 + 0.15
    cx = (e['from'][0] + e['to'][0]) / 2
    if facing and abs(p[0] - cx) < 0.3 and abs(p[1] - cy) < 0.3: return Sharp(pupil)
    if n[1] > 0 and abs(p[0] - cx) < 0.3: return Sharp(pupil)
    return rim


# Barkacuda: a barracuda in tree bark - dark furrowed bark back, darker bars, tan belly
def barkacuda():
    bark = hexes('#231910', '#36261a', '#4b3524', '#614631', '#7a5a3f', '#97764f', '#b89a6a', '#d6bf8e')
    n1, n2, n3 = noise(41), noise(42), noise(43)
    eye = (14.07, 7.35)
    def paint(p, n, e, face, s, t):
        part = e['part']; h = side_height(p, n, e)
        soft = (n1(*p, sc=1.3) - 0.5) * 0.2 + (n2(*p, sc=0.45) - 0.5) * 0.1
        if part in ('tail', 'dorsal_1', 'dorsal_2', 'anal') or part.startswith('pectoral'):
            return pick(bark, 0.18 + soft + 0.2 * (1 - t))
        if part == 'head' and is_eye(p, n, eye): return Sharp((14, 10, 6))
        tone = 0.2 + 0.75 * (1 - h) + soft
        furrow = (p[1] * 3.0 + n3(p[0], p[1], p[2], sc=0.9) * 1.6) % 1 < 0.25   # bark grain along the body
        if furrow and h > 0.25: tone -= 0.18
        if n[2] != 0 and h > 0.4 and part in ('body_front', 'body_rear', 'stalk') and (p[0] * 0.8 + h * 0.4) % 1 < 0.3:
            return Sharp(pick(bark, max(0.0, tone - 0.35)))                 # barracuda bars, in dark bark
        if n[1] > 0: tone = 0.15 + soft
        if n[1] < 0: tone = 0.85 + soft * 0.5
        if part == 'jaw': tone = 0.6 + soft
        return pick(bark, tone)
    return 'barkacuda', 'barkacuda', paint


# Sea Brass (id sea_brass, once brasszino): a gilt-head sea bream in brass
def sea_brass():
    """Sea Brass: a gilt-head sea bream of brass (deep flat body, gold band across the forehead, dark gill patch)."""
    brass = hexes('#4f3a12', '#6e5219', '#8f6c22', '#b08a2c', '#cfa83a', '#e3c252', '#f0d77a', '#f8e9a8')
    bronze = hexes('#4a2c12', '#64401a', '#7f5522', '#9c6a2c', '#b98238', '#d09a4c')
    gilt = Sharp((255, 226, 92))
    n1, n2 = noise(51), noise(52)
    eye = (12.85, 8.45)
    def paint(p, n, e, face, s, t):
        part = e['part']; h = side_height(p, n, e)
        soft = (n1(*p, sc=1.3) - 0.5) * 0.18 + (n2(*p, sc=0.45) - 0.5) * 0.07
        if part == 'tail':
            edge = p[0] < 0.5 or p[1] > 10.5 or p[1] < 4.9
            return pick(bronze, 0.55 + soft - (0.25 if edge else 0) + 0.15 * (p[0] / 2.5))
        if part in ('dorsal', 'dorsal_front'):                            # spiny: darker spine streaks
            tone = 0.6 + soft - 0.25 * min(1.0, (p[1] - e['from'][1]) / 1.4)
            return pick(bronze, tone - (0.2 if int(p[0] * 2) % 2 == 0 else 0))
        if part in ('anal', 'pelvic'):
            return pick(bronze, 0.6 + soft - 0.3 * min(1.0, (e['to'][1] - p[1]) / 1.0))
        if part.startswith('pectoral'):
            return pick(bronze, 0.75 + soft - 0.3 * (11.2 - p[0]) / 1.6)
        if part == 'head' and is_eye(p, n, eye): return Sharp((16, 12, 8))
        if part == 'head' and 12.35 < p[0] < 13.4 and (n[1] > 0 or (n[2] != 0 and p[1] > 8.85)):
            return gilt                                                   # the gilded band between the eyes
        if part == 'head' and n[2] != 0 and p[0] < 12.1 and 7.5 < p[1] < 8.9:
            return Sharp(brass[1])                                        # dark gill patch
        if part == 'snout' and n[2] != 0 and 6.2 < p[1] < 6.7 and p[0] > 13.9:
            return Sharp(brass[0])                                        # mouth line
        tone = 0.2 + 0.72 * (1 - h) + soft
        if n[1] > 0: tone = 0.18 + soft
        if n[1] < 0: tone = 0.9 + soft * 0.4
        if part in ('head', 'snout'): tone += 0.08
        if n[2] != 0 and part.startswith('body') and 0.12 < h < 0.9 and (p[1] * 1.45) % 1 < 0.22:
            tone -= 0.14                                                  # faint lines along the sides
        return pick(brass, tone)
    def alpha(p, n, e):
        part = e['part']
        if part == 'tail':   # deeply forked, pointed tips
            if abs(p[1] - 7.7) < (2.1 - p[0]) * 1.25: return 0
            if p[0] > 1.6 and abs(p[1] - 7.7) > 2.2 + (2.5 - p[0]) * 1.4: return 0
        if part == 'dorsal' and p[1] > 9.95 + (p[0] - 4.2) / 4.8 * 1.05: return 0          # one outline, highest over the front of the body
        if part == 'dorsal_front' and p[1] > 11.0 - (p[0] - 9.0) / 2.2 * 0.6: return 0
        if part == 'anal' and p[1] < 5.45 - (p[0] - 4.0) / 3.2 * 0.95: return 0
        return 255
    paint.alpha = alpha
    paint.fresh = True   # new shape and UV layout (2026-12-15: sea bream, was a golden dorado)
    return 'sea_brass', 'sea_brass', paint


# Cuprum Eel: the copper of its original item sprite (Jake liked it best): warm copper with a darker band along the
# back, a lighter belly, a pale yellow eye, a few bright copper flecks and rare small patina flecks
def cuprum_eel():
    copper = hexes('#4a2414', '#5f2f1a', '#783e24', '#8a4a2c', '#965432', '#9d6949', '#ad7a58', '#c3926c')
    bright = hexes('#b8714a', '#d68d62', '#eab08a')
    patina = hexes('#3f7f6b', '#5a9e86')
    n1, n2, n3, n4 = noise(61), noise(62), noise(63), noise(64)
    eye = (13.9, 7.9)
    def paint(p, n, e, face, s, t):
        part = e['part']; h = side_height(p, n, e)
        soft = (n1(*p, sc=1.4) - 0.5) * 0.12 + (n2(*p, sc=0.5) - 0.5) * 0.05
        if part == 'head' and is_eye(p, n, eye): return Sharp((214, 196, 120))
        fin = part.startswith('fin') or part in ('anal', 'tail_fin')
        if fin: return pick(copper, 0.3 + soft + 0.15 * (1 - t))
        tone = 0.3 + 0.55 * (1 - h) + soft                                   # darker band on the back, lighter belly
        if n[1] > 0: tone = 0.28 + soft
        if n[1] < 0: tone = 0.85 + soft
        if part in ('head', 'snout', 'jaw'): tone += 0.08
        if n[2] != 0 and 0.2 < h < 0.8 and spot(n3, p, 2.0, 0.83): return Sharp(pick(bright, 0.5 + soft))
        if n[2] != 0 and h > 0.4 and spot(n4, p, 2.4, 0.88): return Sharp(pick(patina, 0.5))
        return pick(copper, tone)
    return 'cuprum_eel', 'cuprum_eel', paint


# Glass Eel: a slim, wavy eel of clear glass (its own shape, laid out like the Cuprum Eel's) - pale aqua, a white
# highlight along the top, a faint spine, a dark dot eye; the body is a little see-through and the fins more so
def glass_eel():
    glass = hexes('#4f8792', '#6aaab6', '#8cc8d0', '#b3e1e6', '#d7f0f2', '#f2fbfc')
    n1 = noise(71)
    eye = (13.8, 8.08)
    def paint(p, n, e, face, s, t):
        part = e['part']; h = side_height(p, n, e); soft = (n1(*p, sc=1.2) - 0.5) * 0.12
        if part == 'head' and is_eye(p, n, eye, r=0.21): return Sharp((24, 38, 46))
        if e['from'][2] == e['to'][2] or part.startswith('pectoral'):    # fins and tail fin
            return pick(glass, 0.7 + soft + 0.15 * t)
        tone = 0.4 + 0.45 * h + soft
        if n[1] > 0: tone = 0.98
        if n[1] < 0: tone = 0.55 + soft
        if part in ('head', 'snout', 'jaw'): tone -= 0.08                # a touch more colour in the head
        if n[2] != 0 and part.startswith(('body', 'tail_body')) and abs(h - 0.5) < 0.2: tone = 0.2 + soft   # the spine
        return pick(glass, tone)
    def alpha(p, n, e):
        if e['from'][2] == e['to'][2] or e['part'].startswith('pectoral'): return 130
        return 225 if e['part'] in ('head', 'snout', 'jaw') else 200
    paint.alpha = alpha
    paint.fresh = True   # new UV layout: no mask from the old texture
    return 'glass_eel', 'glass_eel', paint


# Mudskipper: wet mud - brown, darker back, a few iridescent blue spots, raised eyes on top
def mudskipper():
    mud = hexes('#2b2118', '#3d2f22', '#524030', '#6b5541', '#866d55', '#a48a6e', '#c4ad8f')
    blue = hexes('#3d7fa8', '#62a8d1', '#9fd3ef')
    n1, n2, n3 = noise(81), noise(82), noise(83)
    eye = (13.56, 6.12)
    def paint(p, n, e, face, s, t):
        part = e['part']; h = side_height(p, n, e)
        soft = (n1(*p, sc=1.2) - 0.5) * 0.22 + (n2(*p, sc=0.45) - 0.5) * 0.1
        if part.startswith('eye'): return eye_block(p, n, e, (16, 12, 10), pick(mud, 0.45 + soft))
        if part in ('dorsal_front', 'dorsal_rear'):
            if t < 0.25 and spot(n3, p, 3.0, 0.55): return pick(blue, 0.5)
            return pick(mud, 0.25 + soft + 0.2 * t)
        if part in ('tail', 'pelvic') or part.startswith('arm'): return pick(mud, 0.35 + soft)
        tone = 0.2 + 0.7 * (1 - h) + soft
        if n[1] > 0: tone = 0.2 + soft
        if n[1] < 0: tone = 0.9 + soft * 0.4
        if n[2] != 0 and 0.35 < h < 0.9 and spot(n3, p, 2.6, 0.8): return pick(blue, 0.4 + soft)
        return pick(mud, tone)
    return 'mudskipper', 'mudskipper', paint


# Red Lampfish: redstone - near-black red body, bright redstone glow strips (sharp), dark fins
def red_lampfish():
    red = hexes('#1a0405', '#2c0708', '#430c0c', '#5f1310', '#7d1b14', '#9e2a1c')
    glow = hexes('#b0150c', '#e0261a', '#ff4a30', '#ff8a66')
    n1, n2, n3 = noise(91), noise(92), noise(93)
    eye = (13.15, 7.43)
    def paint(p, n, e, face, s, t):
        part = e['part']; h = side_height(p, n, e)
        soft = (n1(*p, sc=1.2) - 0.5) * 0.2 + (n2(*p, sc=0.45) - 0.5) * 0.1
        if part.startswith('glow'):
            return Sharp(pick(glow, 0.55 + (0.4 if spot(n3, p, 2.5, 0.55) else 0) + soft))
        if part == 'head' and is_eye(p, n, eye): return Sharp((230, 200, 190))   # a pale dot: its head is near black
        if part in ('tail', 'dorsal', 'anal', 'adipose') or part.startswith('pectoral'):
            return pick(red, 0.2 + soft + 0.2 * t)
        tone = 0.15 + 0.6 * (1 - h) + soft
        if n[1] > 0: tone = 0.1 + soft
        if n[1] < 0: tone = 0.75 + soft * 0.4
        return pick(red, tone)
    return 'red_lampfish', 'red_lampfish', paint


# Sandshark: sandstone - sandy back with darker speckles, pale belly, fins a shade darker
def sandshark():
    sand = hexes('#6e5a37', '#8c7448', '#a88f5c', '#c2a874', '#d6c08e', '#e6d5aa', '#f3e7c6')
    n1, n2, n3 = noise(101), noise(102), noise(103)
    eye = (14.0, 7.1)
    def paint(p, n, e, face, s, t):
        part = e['part']; h = side_height(p, n, e)
        soft = (n1(*p, sc=1.3) - 0.5) * 0.18 + (n2(*p, sc=0.45) - 0.5) * 0.1
        if part == 'head' and is_eye(p, n, eye): return Sharp((36, 28, 20))
        if part in ('tail', 'dorsal_1', 'dorsal_2', 'anal', 'pelvic') or part.startswith('pectoral') or part.startswith('barbel'):
            return pick(sand, 0.25 + soft + 0.2 * t)
        tone = 0.3 + 0.65 * (1 - h) + soft
        if n[1] > 0: tone = 0.3 + soft
        if n[1] < 0: tone = 0.95 + soft * 0.3
        if h > 0.3 and spot(n3, p, 3.0, 0.75): tone -= 0.25                  # sandstone speckles
        return pick(sand, tone)
    return 'sandshark', 'sandshark', paint


# Stonefish: stone - mottled greys, lighter pebble lumps and spines, raised eyes, a paler mouth
def stonefish():
    stone = hexes('#2f2f31', '#434345', '#58585a', '#6f6f70', '#878787', '#a1a09e', '#bcbab6')
    n1, n2, n3 = noise(111), noise(112), noise(113)
    def paint(p, n, e, face, s, t):
        part = e['part']; h = side_height(p, n, e)
        soft = (n1(*p, sc=0.9) - 0.5) * 0.3 + (n2(*p, sc=0.4) - 0.5) * 0.14
        if part.startswith('eye'): return eye_block(p, n, e, (18, 16, 16), pick(stone, 0.55 + soft))
        if part.startswith('lump') or part.startswith('spine'): return pick(stone, 0.6 + soft)
        if part == 'jaw': return pick(stone, 0.7 + soft)
        if part.startswith('pectoral'): return pick(stone, 0.35 + soft)
        tone = 0.3 + 0.45 * (1 - h) + soft
        if spot(n3, p, 2.0, 0.7): tone += 0.18                               # pebbles
        if n[1] < 0: tone = 0.75 + soft * 0.4
        return pick(stone, tone)
    return 'stonefish', 'stonefish', paint


# Sturgzinc: a sturgeon in zinc - slate back, pale zinc sides and belly, bright scutes, pale snout and barbels
def sturgzinc():
    zinc = hexes('#38434c', '#4c5964', '#64727e', '#7f8e99', '#9caab4', '#bac6ce', '#d6dfe5', '#eef3f6')
    n1, n2 = noise(121), noise(122)
    eye = (13.12, 7.88)
    def paint(p, n, e, face, s, t):
        part = e['part']; h = side_height(p, n, e)
        soft = (n1(*p, sc=1.3) - 0.5) * 0.18 + (n2(*p, sc=0.45) - 0.5) * 0.08
        if part.startswith('scute'): return pick(zinc, 0.9 if n[1] > 0 else 0.7)
        if part == 'head' and is_eye(p, n, eye): return Sharp((18, 20, 26))
        if part in ('snout', 'barbels'): return pick(zinc, 0.7 + soft)
        if part in ('tail', 'dorsal', 'pelvic', 'pectoral'): return pick(zinc, 0.25 + soft + 0.2 * t)
        tone = 0.2 + 0.75 * (1 - h) + soft
        if n[1] > 0: tone = 0.18 + soft
        if n[1] < 0: tone = 0.95 + soft * 0.3
        if n[2] != 0 and abs(h - 0.55) < 0.08: tone += 0.12                  # the lateral line of small scutes
        return pick(zinc, tone)
    return 'sturgzinc', 'sturgzinc', paint


# Fur-Bearing Trout: a rainbow trout under a coat of soft wool (string) - the sheared body shows the trout
def fur_bearing_trout():
    trout = hexes('#3b4a2e', '#55673f', '#738553', '#94a26e', '#b9bf94', '#dcdcc0', '#f0ede0')
    pink = hexes('#a8485a', '#c96b78', '#e0959c')
    wool = hexes('#8f8a82', '#aaa59c', '#c5c0b6', '#dcd8cf', '#eeebe4', '#fbfaf6')
    n1, n2, n3 = noise(131), noise(132), noise(133)
    eye = (13.0, 8.72)
    def paint(p, n, e, face, s, t):
        part = e['part']; h = side_height(p, n, e)
        soft = (n1(*p, sc=1.2) - 0.5) * 0.2 + (n2(*p, sc=0.45) - 0.5) * 0.1
        if part.startswith('coat'):
            curl = n3(p[0] * 3, p[1] * 3, p[2] * 3, sc=0.6)
            return pick(wool, 0.35 + 0.45 * h + (curl - 0.5) * 0.5 + soft * 0.5)
        if part == 'head' and is_eye(p, n, eye): return Sharp((14, 14, 12))
        if part in ('tail_fin', 'dorsal_fin', 'belly_fin'):
            return pick(trout, 0.3 + soft) if not spot(n3, p, 3.0, 0.72) else pick(trout, 0.05)
        tone = 0.2 + 0.75 * (1 - h) + soft
        if n[1] > 0: tone = 0.18 + soft
        if n[1] < 0: tone = 0.95 + soft * 0.3
        if n[2] != 0 and abs(h - 0.5) < 0.14 and part == 'body': return pick(pink, 0.5 + soft)   # the pink band
        if n[2] != 0 and h > 0.55 and spot(n3, p, 3.2, 0.74): return pick(trout, 0.0)        # black spots
        return pick(trout, tone)
    return 'fish/fur_bearing_trout', 'fur_bearing_trout', paint


# Pearl-eye: a barreleye of the void - a small dark violet-black body flecked with faint stars, a pale pearly
# see-through dome over the head, two ender-pearl tube eyes inside it looking up (pearl lenses on top), pearly
# "nostril" dots on the snout where a fish's eyes would be, wide smoky see-through pectoral wings, a forked tail
def pearl_eye():
    void = hexes('#0c0814', '#150e22', '#1f1531', '#2a1d42', '#382755', '#4a346b', '#5f4683', '#7a5d9e')
    pearl = hexes('#0c3b38', '#12574f', '#1b7568', '#2b9584', '#4fb5a2', '#86d3c2', '#c2eee4')
    dome = hexes('#8f86a8', '#b2aac6', '#d4cee2', '#efebf6')
    fin = hexes('#1a1228', '#2a1d40', '#3d2b5a', '#544074', '#6e5890')
    star = Sharp((214, 206, 236))
    n1, n2, n3 = noise(81), noise(82), noise(83)
    def paint(p, n, e, face, s, t):
        part = e['part']; h = side_height(p, n, e)
        soft = (n1(*p, sc=1.2) - 0.5) * 0.16 + (n2(*p, sc=0.45) - 0.5) * 0.06
        if part.startswith('eye'):                                       # tube eyes: pearl lens on top, darker foot
            if n[1] > 0: return Sharp(pearl[5])
            if n[1] < 0: return pick(pearl, 0.1)
            return pick(pearl, 0.15 + 0.5 * (p[1] - 8.5) / 1.4 + soft * 0.5)
        if part == 'dome':
            return pick(dome, 0.55 + 0.35 * (1 if n[1] > 0 else (p[1] - 8.6) / 2.0) + soft)
        if part == 'tail':
            return pick(fin, 0.45 + soft + 0.25 * (p[0] / 2.8))
        if part.startswith('pectoral'):                                  # rays fanning out from the body
            ray = int(abs(p[2] - 8) * 3) % 2 == 0
            return pick(fin, 0.75 + soft - (0.2 if ray else 0) - 0.2 * abs(p[2] - 8) / 3.4)
        if part in ('dorsal', 'anal', 'pelvic'):
            return pick(fin, 0.5 + soft)
        if part == 'snout' and n[2] != 0 and abs(p[0] - 14.05) < 0.26 and abs(p[1] - 7.25) < 0.26:
            return Sharp(dome[3])                                        # pearly nostril, looks like an eye
        if part == 'snout' and n[2] != 0 and p[0] > 14.0 and 6.45 < p[1] < 6.75:
            return Sharp(void[0])                                        # small mouth
        if n[2] != 0 and spot(n3, p, 2.6, 0.86): return star               # faint star flecks
        tone = 0.12 + 0.55 * (1 - h) + soft                              # near black back, violet belly
        if n[1] > 0: tone = 0.1 + soft
        if n[1] < 0: tone = 0.72 + soft
        if part in ('head', 'snout'): tone += 0.06
        return pick(void, tone)
    def alpha(p, n, e):
        part = e['part']
        if part == 'dome': return 80
        if part == 'tail':   # forked
            if abs(p[1] - 7.3) < (2.0 - p[0]) * 1.15: return 0
            return 170
        if part.startswith('pectoral'):   # rounded wing tips
            out = abs(p[2] - 8) - 1.0
            if out > 3.4 - 1.6 * abs(p[0] - 10.6) ** 2 / 2.0: return 0
            return 150
        if part == 'dorsal' and p[1] > 9.6 - (p[0] - 4.8) / 2.0 * 1.2: return 0
        if part == 'anal' and p[1] < 5.0 + (p[0] - 4.4) / 2.0 * 0.9: return 0
        if part in ('dorsal', 'anal', 'pelvic'): return 170
        return 255
    paint.alpha = alpha
    paint.fresh = True
    return 'pearl_eye', 'pearl_eye', paint


FISH.update({'barkacuda': barkacuda, 'sea_brass': sea_brass, 'cuprum_eel': cuprum_eel, 'glass_eel': glass_eel,
             'mudskipper': mudskipper, 'red_lampfish': red_lampfish, 'sandshark': sandshark, 'stonefish': stonefish,
             'sturgzinc': sturgzinc, 'fur_bearing_trout': fur_bearing_trout, 'pearl_eye': pearl_eye})

def soft(paint, p, n, e, face, s, t):
    """The texel's colour blended with 8 points around it on the same face (unless it is Sharp)."""
    c = paint(p, n, e, face, s, t)
    if isinstance(c, Sharp): return tuple(c)
    keep, reach = BLUR
    _, ua, va, _ = fishtex.face_frame(e, face)
    lu, lv = (ua / max(1e-9, (ua ** 2).sum() ** 0.5)), (va / max(1e-9, (va ** 2).sum() ** 0.5))
    acc = [keep * x for x in c]
    w = (1 - keep) / 8
    for du in (-1, 0, 1):
        for dv in (-1, 0, 1):
            if du == dv == 0: continue
            q = paint(p + (du * lu + dv * lv) * reach, n, e, face, s, t)
            for i in range(3): acc[i] += w * q[i]
    return tuple(int(round(x)) for x in acc)


def eye_of(shape, old):
    """Where the current texture's eye is: the darkest texel on the head's sides."""
    best = None
    for px, py, p, n, e, face, s, t in fishtex.texels(shape):
        if e['part'] != 'head' or n[2] == 0 or not (0 <= px < 32 and 0 <= py < 32): continue
        r, g, b, a = old.getpixel((px, py))
        if a and (best is None or r + g + b < best[0]): best = (r + g + b, p[0], p[1])
    return best and (best[1], best[2])


if __name__ == '__main__':
    shape, tex, paint = FISH[sys.argv[1]]()
    fresh = getattr(paint, 'fresh', False)   # a new shape/UV layout: paint every texel, transparency from paint.alpha
    old = None if fresh else Image.open(f'{TEX}/{sys.argv[3] if len(sys.argv) > 3 else tex}.png').convert('RGBA')  # transparency mask
    out = sys.argv[2] if len(sys.argv) > 2 else f'{TEX}/{tex}.png'
    img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    for px, py, p, n, e, face, s, t in fishtex.texels(shape):
        if not (0 <= px < 32 and 0 <= py < 32): continue
        if fresh:
            c = paint(p, n, e, face, s, t)
            a = 255 if isinstance(c, Sharp) else (paint.alpha(p, n, e) if hasattr(paint, 'alpha') else 255)
            img.putpixel((px, py), soft(paint, p, n, e, face, s, t) + (a,))
        elif old.getpixel((px, py))[3]:
            img.putpixel((px, py), soft(paint, p, n, e, face, s, t) + (old.getpixel((px, py))[3],))
    img.save(out)
