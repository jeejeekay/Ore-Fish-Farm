"""Pearl-eye shape (a barreleye of the void): small dark body, a see-through dome over the head with two upward
tube eyes inside, wide wing-like pectoral fins held out flat, a small mouth, a forked tail.
Boxes + fin planes, UVs packed first-fit on a 32x32 texture (1 model unit = 1 uv unit = 2 texels).
   python tools/make_pearl_eye_shape.py common/src/main/fishmodels/fish_category/pearl_eye.json  (then: python tools/paint_fish.py pearl_eye)

The tube eyes come before the dome in the element list: they are drawn first, so the see-through dome is laid over
them and they show through it (the other way round, the dome would hide them)."""
import json, math, sys
OUT = sys.argv[1]
boxes = [  # name, from, to, group
    ('eye_n',      [11.5, 8.5, 7.2],  [12.7, 9.9, 7.8],  'front'),   # tube eyes, looking up
    ('eye_s',      [11.5, 8.5, 8.2],  [12.7, 9.9, 8.8],  'front'),
    ('head',       [10.8, 6.0, 7.0],  [13.6, 8.6, 9.0],  'front'),
    ('snout',      [13.6, 6.3, 7.5],  [14.6, 7.7, 8.5],  'front'),
    ('dome',       [10.6, 8.6, 6.8],  [13.8, 10.6, 9.2], 'front'),   # see-through shield over the head
    ('body_mid',   [6.6, 5.7, 7.1],   [10.8, 8.7, 8.9],  'body'),
    ('body_rear',  [4.2, 6.2, 7.35],  [6.6, 8.3, 8.65],  'body'),
    ('stalk',      [2.8, 6.75, 7.6],  [4.2, 7.75, 8.4],  'body'),
]
planes = [  # fins: zero-thickness; 'z' planes show north/south, 'y' planes up/down, each pair sharing one uv
    ('pectoral_n', [9.6, 6.6, 4.6],  [12.0, 6.6, 7.0],  'front', 'y'),   # wide wings held out flat
    ('pectoral_s', [9.6, 6.6, 9.0],  [12.0, 6.6, 11.4], 'front', 'y'),
    ('pelvic',     [8.0, 4.8, 8],    [9.4, 5.7, 8],     'body',  'z'),
    ('dorsal',     [4.8, 8.2, 8],    [6.8, 9.6, 8],     'body',  'z'),
    ('anal',       [4.4, 5.0, 8],    [6.4, 6.2, 8],     'body',  'z'),
    ('tail',       [0.2, 4.9, 8],    [2.8, 9.7, 8],     'tail',  'z'),
]
def r(v): return math.ceil(v * 2 - 1e-6) / 2   # whole texels
rects = []   # (w, h, element index, faces)
for i, (n, f, t, g) in enumerate(boxes):
    dx, dy, dz = r(t[0]-f[0]), r(t[1]-f[1]), r(t[2]-f[2])
    if n.startswith('eye'):   # both tubes alike: one spot per face direction
        continue
    rects.append((dx, dy, i, ['north', 'south']))   # both sides painted alike: one shared, mirrored spot
    for face, (w, h) in {'east': (dz, dy), 'west': (dz, dy), 'up': (dx, dz), 'down': (dx, dz)}.items():
        rects.append((w, h, i, [face]))
# the two tube eyes share every spot (eye_n's faces; eye_s points at the same uvs)
f, t = boxes[0][1], boxes[0][2]
dx, dy, dz = r(t[0]-f[0]), r(t[1]-f[1]), r(t[2]-f[2])
rects.append((dx, dy, 0, ['north', 'south']))
for face, (w, h) in {'east': (dz, dy), 'west': (dz, dy), 'up': (dx, dz), 'down': (dx, dz)}.items():
    rects.append((w, h, 0, [face]))
for j, (n, f, t, g, ax) in enumerate(planes):
    k = len(boxes) + j
    if ax == 'z': rects.append((r(t[0]-f[0]), r(t[1]-f[1]), k, ['north', 'south']))
    else: rects.append((r(t[0]-f[0]), r(t[2]-f[2]), k, ['up', 'down']))
rects.sort(key=lambda q: (-q[0] * q[1], -q[1]))
grid = [[False] * 32 for _ in range(32)]; uv = {}
def free(x, y, w, h):
    return x + w <= 32 and y + h <= 32 and all(not grid[yy][xx] for yy in range(y, y + h) for xx in range(x, x + w))
for w, h, i, faces in rects:
    W, H = int(w * 2), int(h * 2)
    spot = next(((x, y) for y in range(32) for x in range(32) if free(x, y, W, H)), None)
    assert spot, ('no room', i)
    x, y = spot
    for yy in range(y, y + H):
        for xx in range(x, x + W): grid[yy][xx] = True
    for fc in faces: uv[(i, fc)] = (x / 2, y / 2, w, h)
for fc in ('north', 'south', 'east', 'west', 'up', 'down'):
    uv[(1, fc)] = uv[(0, fc)]
print('texels used:', sum(map(sum, grid)), 'of 1024', file=sys.stderr)
els = []
items = [(n, f, t, g, None) for n, f, t, g in boxes] + planes
for i, (n, f, t, g, ax) in enumerate(items):
    e = {'name': n, 'from': f, 'to': t, 'faces': {}}
    faces = ['north', 'south', 'east', 'west', 'up', 'down'] if ax is None else (['north', 'south'] if ax == 'z' else ['up', 'down'])
    for fc in faces:
        u, v, w, h = uv[(i, fc)]
        e['faces'][fc] = {'uv': [u, v, u + w, v + h] if fc != 'north' else [u + w, v, u, v + h], 'texture': '#t'}
    els.append(e)
groups = []
for g, origin in (('front', [10.8, 8, 8]), ('body', [10.8, 8, 8]), ('tail', [2.8, 7.25, 8])):
    groups.append({'name': g, 'origin': origin, 'color': 0, 'children': [k for k, q in enumerate(items) if q[3] == g]})
m = {'credit': 'Ore Fish Farm: one fish shape. Groups front / body / tail become fish_category/<shape>[_front|_tail].json at build time; the body group\'s pivot is where the body swings, the tail group\'s pivot where the tail wags.',
     'texture_size': [32, 32], 'textures': {'t': 'orefishfarm:item/fish/pearl_eye', 'particle': 'orefishfarm:item/fish/pearl_eye'},
     'elements': els, 'groups': groups}
json.dump(m, open(OUT, 'w'), indent=1)
