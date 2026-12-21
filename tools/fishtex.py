"""Fish texture helpers (no Minecraft needed): map every texel of a fish shape's UV map to the point on the fish it
covers (so a painter can colour by position on the body), and render a textured shape to a PNG to check it.

  python tools/fishtex.py render <shape> <texture.png> <out.png>

Shapes are common/src/main/fishmodels/fish_category/<shape>.json (Blockbench, 16 units, head toward +x, tail at x 0).
UVs are in 16-unit space; a 32x32 texture has 2 px per unit. Face directions follow Minecraft's block models.
"""
import json, math, sys
import numpy as np
from PIL import Image

SHAPES = 'common/src/main/fishmodels/fish_category'


def path_of(shape):
    """'barkacuda' -> fish_category/barkacuda.json; 'fish/fur_bearing_trout' -> common/src/main/fishmodels/fish/..."""
    return f'common/src/main/fishmodels/{shape}.json' if '/' in shape else f'{SHAPES}/{shape}.json'


def load(shape):
    m = json.load(open(path_of(shape)))
    names = {}
    for g in m.get('groups', []):
        if isinstance(g, dict):
            for c in g.get('children', []):
                if isinstance(c, int): names[c] = g['name']
    out = []
    for i, e in enumerate(m['elements']):
        out.append(dict(e, group=names.get(i, 'body'), part=e.get('name', '')))
    return m, out


def face_frame(e, face):
    """(origin, u axis, v axis, normal) of a face: point = origin + s*u + t*v for s,t in 0..1 (texture u right, v down)."""
    (x0, y0, z0), (x1, y1, z1) = e['from'], e['to']
    P = np.array
    if face == 'north': return P([x1, y1, z0]), P([x0 - x1, 0, 0]), P([0, y0 - y1, 0]), P([0, 0, -1])
    if face == 'south': return P([x0, y1, z1]), P([x1 - x0, 0, 0]), P([0, y0 - y1, 0]), P([0, 0, 1])
    if face == 'east':  return P([x1, y1, z1]), P([0, 0, z0 - z1]), P([0, y0 - y1, 0]), P([1, 0, 0])
    if face == 'west':  return P([x0, y1, z0]), P([0, 0, z1 - z0]), P([0, y0 - y1, 0]), P([-1, 0, 0])
    if face == 'up':    return P([x0, y1, z0]), P([x1 - x0, 0, 0]), P([0, 0, z1 - z0]), P([0, 1, 0])
    if face == 'down':  return P([x0, y0, z1]), P([x1 - x0, 0, 0]), P([0, 0, z0 - z1]), P([0, -1, 0])
    raise ValueError(face)


def texels(shape, size=32):
    """Yield (px, py, point, normal, element, face, s, t) for every texel any face uses (later faces win overlaps)."""
    _, els = load(shape)
    k = size / 16
    for e in els:
        for face, f in e['faces'].items():
            if 'uv' not in f: continue
            u0, v0, u1, v1 = [c * k for c in f['uv']]
            o, ua, va, n = face_frame(e, face)
            for py in range(int(math.floor(min(v0, v1) + 1e-6)), int(math.ceil(max(v0, v1) - 1e-6))):
                for px in range(int(math.floor(min(u0, u1) + 1e-6)), int(math.ceil(max(u0, u1) - 1e-6))):
                    s = (px + 0.5 - u0) / (u1 - u0) if u1 != u0 else 0.5
                    t = (py + 0.5 - v0) / (v1 - v0) if v1 != v0 else 0.5
                    s, t = min(max(s, 0), 1), min(max(t, 0), 1)
                    yield px, py, o + s * ua + t * va, n, e, face, s, t


SHADE = {'up': 1.0, 'down': 0.5, 'north': 0.8, 'south': 0.8, 'east': 0.6, 'west': 0.6}


def render(shape, tex, yaw=-25, pitch=20, scale=28, size=(520, 300)):
    """Orthographic render, nearest opaque texel, Minecraft-style face shading. yaw/pitch in degrees."""
    tex = np.asarray(Image.open(tex).convert('RGBA')) if isinstance(tex, str) else np.asarray(tex.convert('RGBA'))
    TS = tex.shape[1]; k = TS / 16
    _, els = load(shape)
    W, H = size
    a, b = math.radians(yaw), math.radians(pitch)
    # camera basis: looking along d, screen right r, screen up up
    d = np.array([-math.sin(a) * math.cos(b), -math.sin(b), -math.cos(a) * math.cos(b)])
    r = np.array([math.cos(a), 0, -math.sin(a)])
    up = np.cross(r, d)
    ys, xs = np.mgrid[0:H, 0:W]
    centre = np.array([8, 7.5, 8])
    O = centre + ((xs - W / 2) / scale)[..., None] * r + ((H / 2 - ys) / scale)[..., None] * up - 40 * d
    best = np.full((H, W), np.inf); col = np.zeros((H, W, 3)); hit = np.zeros((H, W), bool)
    for e in els:
        for face, f in e['faces'].items():
            if 'uv' not in f: continue
            o, ua, va, n = face_frame(e, face)
            if np.dot(n, d) >= 0 and np.linalg.norm(np.cross(ua, va)) > 0: continue  # back face
            M = np.stack([ua, va, -d], 1)
            if abs(np.linalg.det(M)) < 1e-9: continue
            sol = (O - o) @ np.linalg.inv(M).T  # s, t, dist
            s, t, dist = sol[..., 0], sol[..., 1], sol[..., 2]
            ok = (s >= 0) & (s < 1) & (t >= 0) & (t < 1) & (dist < best)
            u0, v0, u1, v1 = [c * k for c in f['uv']]
            px = np.clip(np.floor(u0 + s * (u1 - u0)).astype(int), 0, TS - 1)
            py = np.clip(np.floor(v0 + t * (v1 - v0)).astype(int), 0, TS - 1)
            texel = tex[py, px]
            ok &= texel[..., 3] > 0
            best[ok] = dist[ok]; hit |= ok
            col[ok] = texel[ok][:, :3] * SHADE[face]
    img = np.zeros((H, W, 4), np.uint8); img[..., :3] = col.astype(np.uint8); img[..., 3] = hit * 255
    return Image.fromarray(img)



def render_alpha(shape, tex, yaw=-25, pitch=20, scale=28, size=(520, 300)):
    """Like render, but see-through texels are blended over what is behind them (back to front), so domes, glass
    and see-through fins look as they will in game. Slower."""
    tex = np.asarray(Image.open(tex).convert('RGBA')) if isinstance(tex, str) else np.asarray(tex.convert('RGBA'))
    TS = tex.shape[1]; k = TS / 16
    _, els = load(shape)
    W, H = size
    a, b = math.radians(yaw), math.radians(pitch)
    d = np.array([-math.sin(a) * math.cos(b), -math.sin(b), -math.cos(a) * math.cos(b)])
    r = np.array([math.cos(a), 0, -math.sin(a)])
    up = np.cross(r, d)
    ys, xs = np.mgrid[0:H, 0:W]
    centre = np.array([8, 7.5, 8])
    O = centre + ((xs - W / 2) / scale)[..., None] * r + ((H / 2 - ys) / scale)[..., None] * up - 40 * d
    dists, cols = [], []
    for e in els:
        for face, f in e['faces'].items():
            if 'uv' not in f: continue
            o, ua, va, n = face_frame(e, face)
            if np.dot(n, d) >= 0 and np.linalg.norm(np.cross(ua, va)) > 0: continue
            M = np.stack([ua, va, -d], 1)
            if abs(np.linalg.det(M)) < 1e-9: continue
            sol = (O - o) @ np.linalg.inv(M).T
            s, t, dist = sol[..., 0], sol[..., 1], sol[..., 2]
            u0, v0, u1, v1 = [c * k for c in f['uv']]
            px = np.clip(np.floor(u0 + s * (u1 - u0)).astype(int), 0, TS - 1)
            py = np.clip(np.floor(v0 + t * (v1 - v0)).astype(int), 0, TS - 1)
            texel = tex[py, px].astype(float)
            ok = (s >= 0) & (s < 1) & (t >= 0) & (t < 1) & (texel[..., 3] > 0)
            c = np.zeros((H, W, 4)); c[..., :3] = texel[..., :3] * SHADE[face]; c[..., 3] = texel[..., 3] / 255 * ok
            dists.append(np.where(ok, dist, -np.inf)); cols.append(c)
    D = np.stack(dists); C = np.stack(cols)
    order = np.argsort(-D, axis=0)                      # far to near
    out = np.zeros((H, W, 3)); cover = np.zeros((H, W))
    for i in range(D.shape[0]):
        c = np.take_along_axis(C, order[i][None, ..., None].repeat(4, -1), 0)[0]
        al = c[..., 3:4]
        out = out * (1 - al) + c[..., :3] * al
        cover = cover * (1 - al[..., 0]) + al[..., 0]
    img = np.zeros((H, W, 4), np.uint8)
    img[..., :3] = np.clip(out / np.maximum(cover, 1e-6)[..., None], 0, 255).astype(np.uint8)
    img[..., 3] = (np.clip(cover, 0, 1) * 255).astype(np.uint8)
    return Image.fromarray(img)


if __name__ == '__main__' and sys.argv[1] == 'render':
    shape, tex, out = sys.argv[2:5]
    views = [render(shape, tex, yaw=0, pitch=0), render(shape, tex, yaw=-30, pitch=25), render(shape, tex, yaw=150, pitch=-20)]
    W, H = views[0].size
    sheet = Image.new('RGBA', (W, H * 3), (96, 110, 128, 255))
    for i, v in enumerate(views): sheet.alpha_composite(v, (0, H * i))
    sheet.save(out)
