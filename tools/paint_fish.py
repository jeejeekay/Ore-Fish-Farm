"""Paints fish tank-model textures in a soft "painted" vanilla style (like the cod and salmon), by where each texel
sits on the fish (tools/fishtex.py maps texels to points on the shape).

  python tools/paint_fish.py <fish> [out.png]     fish: ironpaima, dorado, obsidmarlin

Each fish is: a shape, colour ramps (dark to light) for its materials, and a function choosing ramp + tone for a
point. Tones get a little smooth noise and are snapped to the ramp, so the result stays pixel art. Eyes are a single
dark dot on each side of the head (like cod and salmon). Re-running overwrites the texture, hand edits included.
"""
import math, sys, random
from PIL import Image
sys.path.insert(0, 'tools')
import fishtex

TEX = 'src/main/resources/assets/orefishfarm/textures/item/fish'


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
        if part == 'dorsal':
            return pick(rust, 0.3 + soft + 0.2 * (1 - t)) if xn < 0.22 else pick(iron, 0.25 + soft + 0.2 * (1 - t))
        if 'fin' in part:
            return pick(iron, 0.25 + soft)
        if part == 'head':
            if is_eye(p, n, eye): return (22, 22, 24)
            tone = 0.35 + 0.6 * (1 - h) + soft             # darker crown, pale throat
            if n[1] > 0: tone = 0.3 + soft
            if n[0] > 0: tone = 0.5 + soft                 # snout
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
    return 'paima_painted', 'ironpaima', paint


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
        if part == 'head' and is_eye(p, n, eye): return (30, 18, 6)
        tone = 0.2 + 0.78 * (1 - h) + soft                      # amber back -> bright gold -> pale belly
        if n[1] > 0: tone = 0.18 + soft
        if n[1] < 0: tone = 0.95 + soft * 0.4
        if part == 'head' and n[0] > 0: tone = 0.45 + soft       # blunt forehead
        # raw-gold specks on the flanks
        if n[2] != 0 and 0.3 < h < 0.8 and part != 'head' and n3(p[0] * 2, p[1] * 2, p[2], sc=0.6) > 0.8: tone -= 0.22
        return pick(gold, tone)
    return 'mahi', 'dorada', paint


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
        if part == 'head' and is_eye(p, n, eye): return (214, 202, 240)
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
    return 'marlin', 'obsidmarlin', paint


FISH = {'ironpaima': ironpaima, 'dorado': dorado, 'obsidmarlin': obsidmarlin}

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
    old = Image.open(f'{TEX}/{sys.argv[3] if len(sys.argv) > 3 else tex}.png').convert('RGBA')  # transparency mask
    out = sys.argv[2] if len(sys.argv) > 2 else f'{TEX}/{tex}.png'
    img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    for px, py, p, n, e, face, s, t in fishtex.texels(shape):
        if 0 <= px < 32 and 0 <= py < 32 and old.getpixel((px, py))[3]:
            img.putpixel((px, py), tuple(paint(p, n, e, face, s, t)) + (255,))
    img.save(out)
