"""Fish kit (no Minecraft needed): describe a fish as boxes and fin planes plus a paint function; get its Blockbench
shape (UVs packed, groups front / body / tail), its texture, and pictures of it.

    f = Fish('desh_snapper', joint=8, tail=2.8)
    f.box('head', 11, 14, 5.6, 9.4, 1.1, 'front')            # x0 x1 y0 y1 half-width group
    f.fin('dorsal', 5, 10, 9, 11, 'body')                    # upright plane on the middle line (z0/z1 for side planes)
    f.wings('pectoral', 9, 11, 6.5, 1.0, 3.0, 'front', -22.5) # a pair of flat side fins: x0 x1 y, inner and outer z, droop
    f.sides('pelvic', ...)                                    # a pair of upright side planes
    f.paint = lambda p, n, part, s, t: (r, g, b[, a]) or None for see-through

Head toward +x, tail at x 0, middle line z 8. 2 texels per model unit, like every other fish. Rotations are Minecraft's
(one axis, 22.5 or 45 degrees either way). Used by tools/make_fish_2026_12.py.
"""
import json, math, random
import numpy as np
from PIL import Image


def hexes(*h): return [tuple(int(x[i:i + 2], 16) for i in (1, 3, 5)) for x in h]


def noise(seed):
    rnd = random.Random(seed); g = {}
    def v(i, j, k):
        if (i, j, k) not in g: g[(i, j, k)] = rnd.random()
        return g[(i, j, k)]
    def f(x, y, z, sc=1.0):
        x, y, z = x / sc, y / sc, z / sc
        i, j, k = math.floor(x), math.floor(y), math.floor(z); a, b, c = x - i, y - j, z - k
        a, b, c = a * a * (3 - 2 * a), b * b * (3 - 2 * b), c * c * (3 - 2 * c)
        l = lambda p, q, t: p + (q - p) * t
        return l(l(l(v(i, j, k), v(i + 1, j, k), a), l(v(i, j + 1, k), v(i + 1, j + 1, k), a), b),
                 l(l(v(i, j, k + 1), v(i + 1, j, k + 1), a), l(v(i, j + 1, k + 1), v(i + 1, j + 1, k + 1), a), b), c)
    return f


class Sharp(tuple):
    """A colour that isn't blended with its neighbours (eyes, spots, glow)."""


def pick(ramp, tone): return ramp[max(0, min(len(ramp) - 1, int(round(tone * (len(ramp) - 1)))))]


ALL = ('north', 'south', 'east', 'west', 'up', 'down')


class Fish:
    def __init__(self, name, joint, tail, texture=None):
        self.name, self.joint, self.tail = name, joint, tail
        self.els, self.paint, self.texture = [], None, texture or name
        self.share = {}

    def _add(self, name, a, b, group, faces, rot=None, like=None, glow=None, mirror=False):
        self.els.append(dict(name=name, a=np.array(a, float), b=np.array(b, float), group=group, faces=faces, rot=rot, like=like, glow=glow, mirror=mirror))
        return len(self.els) - 1

    def box(self, name, x0, x1, y0, y1, hw, group, rot=None, zc=8.0, like=None, glow=None, skip=()):
        return self._add(name, (x0, y0, zc - hw), (x1, y1, zc + hw), group, [f for f in ALL if f not in skip], rot, like, glow)

    def pair(self, name, x0, x1, y0, y1, z_in, z_out, group, rot=None, glow=None):
        """Two mirrored boxes, one each side (z measured from the middle line), sharing their texture."""
        i = self._add(name + '_n', (x0, y0, 8 - z_out), (x1, y1, 8 - z_in), group, list(ALL), rot and rot(-1), None, glow)
        self._add(name + '_s', (x0, y0, 8 + z_in), (x1, y1, 8 + z_out), group, list(ALL), rot and rot(1), i, glow, True)

    def fin(self, name, x0, x1, y0, y1, group, z=8.0, rot=None, glow=None):
        return self._add(name, (x0, y0, z), (x1, y1, z), group, ['north', 'south'], rot, None, glow)

    def wings(self, name, x0, x1, y, z_in, z_out, group, droop=0.0, glow=None):
        """A pair of flat fins held out sideways; droop in degrees (negative = tips down)."""
        def rot(side): return dict(origin=[x0, y, 8 + side * z_in], axis='x', angle=-side * droop) if droop else None
        i = self._add(name + '_n', (x0, y, 8 - z_out), (x1, y, 8 - z_in), group, ['up', 'down'], rot(-1), None, glow)
        self._add(name + '_s', (x0, y, 8 + z_in), (x1, y, 8 + z_out), group, ['up', 'down'], rot(1), i, glow, True)

    def sides(self, name, x0, x1, y0, y1, z, group, flare=0.0, hinge='front', glow=None, tilt=0.0):
        """A pair of upright side fins; flare opens them away from the body round their front (or back) edge."""
        def rot(side):
            if tilt: return dict(origin=[(x0 + x1) / 2, y1, 8 + side * z], axis='x', angle=-side * tilt)
            return dict(origin=[x1 if hinge == 'front' else x0, y0, 8 + side * z], axis='y', angle=side * flare * (1 if hinge == 'front' else -1)) if flare else None
        i = self._add(name + '_n', (x0, y0, 8 - z), (x1, y1, 8 - z), group, ['north', 'south'], rot(-1), None, glow)
        self._add(name + '_s', (x0, y0, 8 + z), (x1, y1, 8 + z), group, ['north', 'south'], rot(1), i, glow, True)

    # ------------------------------------------------------------ uv
    def pack(self):
        tx = lambda v: max(1, math.ceil(v * 2 - 1e-6))
        rects = []
        for i, e in enumerate(self.els):
            if e['like'] is not None: continue
            d = e['b'] - e['a']; W, H, D = tx(d[0]), tx(d[1]), tx(d[2])
            fs = set(e['faces'])
            if {'north', 'south'} & fs: rects.append((W, H, i, [f for f in ('north', 'south') if f in fs]))
            if {'up', 'down'} == fs: rects.append((W, D, i, ['up', 'down']))
            else:
                for f in ('up', 'down'):
                    if f in fs: rects.append((W, D, i, [f]))
            for f in ('east', 'west'):
                if f in fs: rects.append((D, H, i, [f]))
        rects.sort(key=lambda q: (-max(q[0], q[1]), -q[0] * q[1]))
        for TS in (32, 64):
            grid = np.zeros((TS, TS), bool); uv = {}; ok = True
            for w, h, i, faces in rects:
                spot = None
                for y in range(TS - h + 1):
                    for x in range(TS - w + 1):
                        if not grid[y:y + h, x:x + w].any(): spot = (x, y); break
                    if spot: break
                if not spot: ok = False; break
                grid[spot[1]:spot[1] + h, spot[0]:spot[0] + w] = True
                for f in faces: uv[(i, f)] = (spot[0], spot[1], w, h)
            if ok: break
        assert ok, self.name
        self.TS, self.used = TS, int(grid.sum())
        for i, e in enumerate(self.els):
            src = i if e['like'] is None else e['like']
            e['uv'] = {}
            for f in e['faces']:
                g = f
                if e['mirror'] and f in ('north', 'south') and len(e['faces']) == 6: g = f
                x, y, w, h = uv[(src, g)]
                r = [x, y, x + w, y + h]
                if f == 'north': r = [x + w, y, x, y + h]           # both sides alike: head the same way round
                if e['mirror'] and f in ('up', 'down'): r = [r[0], r[3], r[2], r[1]]
                if f == 'down' and e['faces'] == ['up', 'down']: r = [r[0], r[3], r[2], r[1]]
                e['uv'][f] = r
        return self

    @staticmethod
    def frame(e, f):
        (x0, y0, z0), (x1, y1, z1) = e['a'], e['b']; P = lambda *v: np.array(v, float)
        return {'north': (P(x1, y1, z0), P(x0 - x1, 0, 0), P(0, y0 - y1, 0), P(0, 0, -1)),
                'south': (P(x0, y1, z1), P(x1 - x0, 0, 0), P(0, y0 - y1, 0), P(0, 0, 1)),
                'east': (P(x1, y1, z1), P(0, 0, z0 - z1), P(0, y0 - y1, 0), P(1, 0, 0)),
                'west': (P(x0, y1, z0), P(0, 0, z1 - z0), P(0, y0 - y1, 0), P(-1, 0, 0)),
                'up': (P(x0, y1, z0), P(x1 - x0, 0, 0), P(0, 0, z1 - z0), P(0, 1, 0)),
                'down': (P(x0, y0, z1), P(x1 - x0, 0, 0), P(0, 0, z0 - z1), P(0, -1, 0))}[f]

    # ------------------------------------------------------------ paint
    def draw(self, blur=(0.5, 0.3)):
        self.pack(); img = np.zeros((self.TS, self.TS, 4), np.uint8); done = set()
        for e in self.els:
            if e['like'] is not None: continue
            for f, r in e['uv'].items():
                o, u, v, n = self.frame(e, f)
                lu, lv = u / max(1e-9, np.linalg.norm(u)), v / max(1e-9, np.linalg.norm(v))
                for py in range(min(r[1], r[3]), max(r[1], r[3])):
                    for px in range(min(r[0], r[2]), max(r[0], r[2])):
                        if (px, py) in done: continue
                        s = (px + .5 - r[0]) / (r[2] - r[0]); t = (py + .5 - r[1]) / (r[3] - r[1])
                        p = o + s * u + t * v
                        part = e['name'][:-2] if e['name'].endswith('_n') else e['name']   # paired parts paint under their plain name
                        c = self.paint(p, n, part, s, t)
                        done.add((px, py))
                        if c is None: continue
                        a = c[3] if len(c) > 3 else 255; rgb = list(c[:3])
                        if not isinstance(c, Sharp):
                            keep, reach = blur; acc = [keep * q for q in rgb]; k = keep
                            for du in (-1, 0, 1):
                                for dv in (-1, 0, 1):
                                    if du == dv == 0: continue
                                    q = self.paint(np.clip(p + (du * lu + dv * lv) * reach, e['a'] + 1e-6, np.maximum(e['b'] - 1e-6, e['a'])), n, part, s, t)
                                    if q is None or isinstance(q, Sharp): continue
                                    for i in range(3): acc[i] += (1 - keep) / 8 * q[i]
                                    k += (1 - keep) / 8
                            rgb = [q / k for q in acc]
                        img[py, px] = [int(max(0, min(255, round(q)))) for q in rgb] + [a]
        self.img = img
        return self

    # ------------------------------------------------------------ files
    def model(self):
        k = 16 / self.TS; els = []
        rnd = lambda v: round(float(v), 4)
        for e in self.els:
            m = {'name': e['name'], 'from': [rnd(q) for q in e['a']], 'to': [rnd(q) for q in e['b']]}
            if e['rot']: m['rotation'] = {'angle': e['rot']['angle'], 'axis': e['rot']['axis'], 'origin': [rnd(q) for q in e['rot']['origin']]}
            if e['glow']: m['forge_data'] = {'block_light': 15, 'sky_light': 15}; m['shade'] = False
            m['faces'] = {f: {'uv': [q * k for q in r], 'texture': '#t'} for f, r in e['uv'].items()}
            els.append(m)
        groups = [{'name': g, 'origin': o, 'color': 0, 'children': [i for i, e in enumerate(self.els) if e['group'] == g]}
                  for g, o in (('front', [self.joint, 8, 8]), ('body', [self.joint, 8, 8]), ('tail', [self.tail, 8, 8]))]
        return {'credit': "Ore Fish Farm: one fish shape. Groups front / body / tail become fish_category/<shape>[_front|_tail].json at build time; the body group's pivot is where the body swings, the tail group's pivot where the tail wags.",
                'texture_size': [self.TS, self.TS], 'textures': {'t': f'orefishfarm:item/fish/{self.texture}', 'particle': f'orefishfarm:item/fish/{self.texture}'},
                'elements': els, 'groups': [g for g in groups if g['children']]}

    # ------------------------------------------------------------ pictures
    def render(self, yaw=-35, pitch=22, scale=24, size=(400, 300), centre=(8, 7.5, 8), ss=1, pose=None):
        W, H = size[0] * ss, size[1] * ss; scale *= ss
        a, b = math.radians(yaw), math.radians(pitch)
        d = np.array([-math.sin(a) * math.cos(b), -math.sin(b), -math.cos(a) * math.cos(b)])
        r = np.array([math.cos(a), 0, -math.sin(a)]); up = np.cross(r, d)
        ys, xs = np.mgrid[0:H, 0:W]
        O = np.array(centre, float) + ((xs - W / 2 + .5) / scale)[..., None] * r + ((H / 2 - ys - .5) / scale)[..., None] * up - 40 * d
        frags = []
        for e in self.els:
            R = np.eye(3); c0 = np.zeros(3)
            if e['rot']:
                q = math.radians(e['rot']['angle']); c, s = math.cos(q), math.sin(q); ax = e['rot']['axis']
                R = np.array({'x': [[1, 0, 0], [0, c, -s], [0, s, c]], 'y': [[c, 0, s], [0, 1, 0], [-s, 0, c]], 'z': [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[ax])
                c0 = np.array(e['rot']['origin'], float)
            for f, uv in e['uv'].items():
                o, u, v, n = self.frame(e, f)
                o, u, v, n = R @ (o - c0) + c0, R @ u, R @ v, R @ n
                if np.dot(n, d) >= -1e-9: continue
                M = np.stack([u, v, -d], 1)
                if abs(np.linalg.det(M)) < 1e-9: continue
                sol = (O - o) @ np.linalg.inv(M).T
                s, t, dist = sol[..., 0], sol[..., 1], sol[..., 2]
                ok = (s >= 0) & (s < 1) & (t >= 0) & (t < 1)
                if not ok.any(): continue
                yy, xx = np.nonzero(ok)
                px = np.clip(np.floor(uv[0] + s[ok] * (uv[2] - uv[0])).astype(int), 0, self.TS - 1)
                py = np.clip(np.floor(uv[1] + t[ok] * (uv[3] - uv[1])).astype(int), 0, self.TS - 1)
                tex = self.img[py, px].astype(float); m = tex[:, 3] > 0
                shade = 1.0 if e['glow'] else n[1] ** 2 * (1.0 if n[1] > 0 else 0.5) + n[2] ** 2 * 0.82 + n[0] ** 2 * 0.62
                frags.append((yy[m], xx[m], dist[ok][m], tex[m, :3] * shade, tex[m, 3] / 255))
        out = np.zeros((H, W, 3)); cov = np.zeros((H, W))
        if frags:
            Y, X, Dd, C, A = [np.concatenate([q[i] for q in frags]) for i in range(5)]
            o = np.lexsort((-Dd, Y * W + X)); idx = (Y * W + X)[o]; C, A = C[o], A[o]
            first = np.r_[True, idx[1:] != idx[:-1]]; rank = np.arange(len(idx)) - np.maximum.accumulate(np.where(first, np.arange(len(idx)), 0))
            fo, fc = out.reshape(-1, 3), cov.reshape(-1)
            for k in range(rank.max() + 1):
                m = rank == k; i = idx[m]; al = A[m][:, None]
                fo[i] = fo[i] * (1 - al) + C[m] * al; fc[i] = fc[i] * (1 - al[:, 0]) + al[:, 0]
        img = np.zeros((H, W, 4), np.uint8)
        img[..., :3] = np.clip(out / np.maximum(cov, 1e-6)[..., None], 0, 255); img[..., 3] = np.clip(cov, 0, 1) * 255
        im = Image.fromarray(img)
        return im.resize(size, Image.LANCZOS) if ss > 1 else im


def height(fish, part, p, n):
    """0 at the belly, 1 at the back, across this box."""
    if n[1] > 0: return 1.0
    if n[1] < 0: return 0.0
    e = next(q for q in fish.els if q['name'] in (part, part + '_n'))
    y0, y1 = e['a'][1], e['b'][1]
    return min(1.0, max(0.0, (p[1] - y0) / (y1 - y0))) if y1 > y0 else 0.5


def dot(p, n, x, y, r=0.26): return n[2] != 0 and abs(p[0] - x) < r and abs(p[1] - y) < r


def cell(fish, part, p, n):
    """(column from the tail side, row from the top, columns, rows) of the texel this side point is in."""
    e = next(q for q in fish.els if q['name'] in (part, part + '_n'))
    d = e['b'] - e['a']; W, H = max(1, math.ceil(d[0] * 2 - 1e-6)), max(1, math.ceil(d[1] * 2 - 1e-6))
    return (int(min(W - 1, max(0, (p[0] - e['a'][0]) / d[0] * W))), int(min(H - 1, max(0, (e['b'][1] - p[1]) / d[1] * H))), W, H)


def big_eye(fish, part, want, p, n, col, row, dark=(20, 16, 26), glint=(255, 255, 255), size=2, ring=None):
    """A big round eye, size x size texels with a glint up front; col from the FRONT of the part, row from its top."""
    if part != want or n[2] == 0: return None
    c, r, W, _ = cell(fish, part, p, n); c = W - 1 - c - col; r -= row
    if 0 <= c < size and 0 <= r < size: return Sharp(glint if (c, r) == (0, 0) and size > 1 else dark)
    if ring and -1 <= c <= size and -1 <= r <= size and not (c in (-1, size) and r in (-1, size)): return Sharp(ring)
    return None
