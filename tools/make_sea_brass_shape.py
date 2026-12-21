"""Sea Brass (sea bream) shape: boxes + fin planes, UVs packed first-fit on a 32x32 texture (1 model unit = 1 uv unit = 2 texels).
   python tools/make_sea_brass_shape.py common/src/main/fishmodels/fish_category/sea_brass.json  (then: python tools/paint_fish.py sea_brass)"""
import json, math, sys
OUT = sys.argv[1]
Z0, Z1 = 7.15, 8.85     # thin, flat-sided body
boxes = [  # name, from, to, group
    ('head',       [11.6, 5.7, 7.25], [13.5, 9.5, 8.75], 'front'),
    ('snout',      [13.5, 5.9, 7.5],  [14.5, 7.5, 8.5],  'front'),
    ('body_front', [9.0, 4.7, 7.0],   [11.6, 10.3, 9.0], 'front'),
    ('pectoral_n', [9.6, 6.3, 6.9],   [11.2, 7.3, 7.0],  'front'),   # thin flaps against the sides
    ('pectoral_s', [9.6, 6.3, 9.0],   [11.2, 7.3, 9.1],  'front'),
    ('body_mid',   [5.8, 5.1, Z0],    [9.0, 9.9, Z1],    'body'),
    ('body_rear',  [3.6, 5.9, 7.35],  [5.8, 9.1, 8.65],  'body'),
    ('stalk',      [2.4, 6.8, 7.55],  [3.6, 8.2, 8.45],  'body'),
]
planes = [  # fins: zero-thickness, north/south share their uv
    ('dorsal_front', [9.0, 10.0, 8], [11.2, 11.4, 8], 'front'),
    ('pelvic',       [8.8, 3.9, 8],  [10.0, 4.9, 8],  'front'),
    ('dorsal',       [4.2, 9.0, 8],  [9.0, 10.9, 8],  'body'),
    ('anal',         [4.0, 4.5, 8],  [7.2, 5.5, 8],   'body'),
    ('tail',         [0.0, 4.4, 8],  [2.5, 11.0, 8],  'tail'),
]
def r(v): return math.ceil(v * 2 - 1e-6) / 2   # whole texels
rects = []   # (w, h, element index, faces)
for i, (n, f, t, g) in enumerate(boxes):
    dx, dy, dz = r(t[0]-f[0]), r(t[1]-f[1]), r(t[2]-f[2])
    rects.append((dx, dy, i, ['north', 'south']))   # both sides painted alike: one shared, mirrored spot
    for face, (w, h) in {'east': (dz, dy), 'west': (dz, dy), 'up': (dx, dz), 'down': (dx, dz)}.items():
        rects.append((w, h, i, [face]))
for j, (n, f, t, g) in enumerate(planes):
    rects.append((r(t[0]-f[0]), r(t[1]-f[1]), len(boxes) + j, ['north', 'south']))
rects.sort(key=lambda q: (-q[0] * q[1], -q[1]))
grid = [[False] * 32 for _ in range(32)]; uv = {}
def free(x, y, w, h):
    return x + w <= 32 and y + h <= 32 and all(not grid[yy][xx] for yy in range(y, y + h) for xx in range(x, x + w))
for w, h, i, faces in rects:
    W, H = int(w * 2), int(h * 2)
    spot = next(((x, y) for y in range(32) for x in range(32) if free(x, y, W, H)), None)
    assert spot, ('no room', boxes_planes_name := i)
    x, y = spot
    for yy in range(y, y + H):
        for xx in range(x, x + W): grid[yy][xx] = True
    for fc in faces: uv[(i, fc)] = (x / 2, y / 2, w, h)
print('texels used:', sum(map(sum, grid)), 'of 1024', file=sys.stderr)
els = []
for i, (n, f, t, g) in enumerate(boxes + planes):
    e = {'name': n, 'from': f, 'to': t, 'faces': {}}
    for fc in (['north', 'south', 'east', 'west', 'up', 'down'] if i < len(boxes) else ['north', 'south']):
        u, v, w, h = uv[(i, fc)]
        e['faces'][fc] = {'uv': [u, v, u + w, v + h] if fc != 'north' else [u + w, v, u, v + h], 'texture': '#t'}
    els.append(e)
groups = []
for g, origin in (('front', [9.0, 8, 8]), ('body', [9.0, 8, 8]), ('tail', [2.4, 7.5, 8])):
    groups.append({'name': g, 'origin': origin, 'color': 0, 'children': [k for k, q in enumerate(boxes + planes) if q[3] == g]})
m = {'credit': 'Ore Fish Farm: one fish shape. Groups front / body / tail become fish_category/<shape>[_front|_tail].json at build time; the body group\'s pivot is where the body swings, the tail group\'s pivot where the tail wags.',
     'texture_size': [32, 32], 'textures': {'t': 'orefishfarm:item/fish/sea_brass', 'particle': 'orefishfarm:item/fish/sea_brass'},
     'elements': els, 'groups': groups}
json.dump(m, open(OUT, 'w'), indent=1)
