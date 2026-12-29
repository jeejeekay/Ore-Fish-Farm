"""Minecraft 26.1+ only: puts each pipe face's water into the same model as the glass over it, cut along the same lines.

Since 26.1 there is no layer that draws after the see-through one, so glass and water are both on it and Minecraft sorts
them by the middle of each quad. Glass and the water right behind it must then have the same middle, or the water goes
missing at some angles. Run once from the repository's top folder (the results are committed).
"""
import glob, json, os
R = 'common/src/main/resources/assets/orefishfarm/'
P = R + 'models/block/pipe/'
AX = {'west': (0, 0), 'east': (0, 1), 'down': (1, 0), 'up': (1, 1), 'north': (2, 0), 'south': (2, 1)}
G, W = (5, 11), (6, 10)  # glass and water, across the pipe
U = {'up': lambda p: (p[0], p[2]), 'down': lambda p: (p[0], 16 - p[2]), 'north': lambda p: (16 - p[0], 16 - p[1]),
     'south': lambda p: (p[0], 16 - p[1]), 'west': lambda p: (p[2], 16 - p[1]), 'east': lambda p: (16 - p[2], 16 - p[1])}

def box(d, depth, spans):
    """A flat face looking to d, `depth` = its (low, high) plane pair, spans = {axis: (from, to)}."""
    a, hi = AX[d]
    f, t = [0] * 3, [0] * 3
    f[a] = t[a] = depth[hi]
    for k, (x, y) in spans.items(): f[k], t[k] = x, y
    return f, t

def water(d, spans):
    f, t = box(d, W, spans)
    return {'from': f, 'to': t, 'faces': {d: {'texture': '#fill', 'tintindex': 0}}}

def save(p, m):
    m.pop('render_type', None)
    for k, v in m['textures'].items():
        if 'pipe_glass' in str(v) or 'water_still' in str(v): m['textures'][k] = {'sprite': v if isinstance(v, str) else v['sprite'], 'force_translucent': True}
    json.dump(m, open(p, 'w'), indent=1); open(p, 'a').write('\n')

state = json.load(open(R + 'blockstates/pipe_tank.json'))
keep = []
for part in state['multipart']:
    name = part['apply']['model'].split('/')[-1]
    if name.startswith('water_'): continue
    keep.append(part)
    bits = name.split('_')
    if bits[0] not in ('core', 'arm'): continue
    m = json.load(open(P + name + '.json'))
    m['textures']['fill'] = 'minecraft:block/water_still'
    if bits[0] == 'core':
        d, joined = bits[1], {s for s, v in part['when'].items() if v != 'none'}
        glass = m['elements'][0]['faces'][d]
        assert len(m['elements']) == 1 and glass['uv'] == [0, 0, 6, 6], name
        spans, cuts = {}, {}
        for a in range(3):
            if a == AX[d][0]: continue
            lo = next(s for s, x in AX.items() if x == (a, 0)); hi = next(s for s, x in AX.items() if x == (a, 1))
            spans[a] = (G[0] if lo in joined else W[0], G[1] if hi in joined else W[1])
            cuts[a] = sorted({G[0], *spans[a], G[1]})
        a, b = sorted(cuts)
        m['elements'] = []
        for i in range(len(cuts[a]) - 1):
            for j in range(len(cuts[b]) - 1):
                f, t = box(d, G, {a: (cuts[a][i], cuts[a][i + 1]), b: (cuts[b][j], cuts[b][j + 1])})
                base = min(U[d](x) for x in ([5] * 3, [11] * 3))
                c = [U[d](f), U[d](t)]
                corner = [min(U[d]([5] * 3)[k], U[d]([11] * 3)[k]) for k in (0, 1)]
                us, vs = sorted(x[0] - corner[0] for x in c), sorted(x[1] - corner[1] for x in c)
                m['elements'].append({'from': f, 'to': t, 'faces': {d: {'texture': glass['texture'], 'uv': [us[0], vs[0], us[1], vs[1]]}}})
        m['elements'].append(water(d, spans))
    else:
        arm, d, kind = bits[1:]
        a, hi = AX[arm]
        other = 3 - a - AX[d][0]
        m['elements'].append(water(d, {a: (11, 16) if hi else (0, 5), other: W}))
        if kind == 'inner': m['elements'].append(water(d, {a: (10, 11) if hi else (5, 6), other: W}))
    save(P + name + '.json', m)
state['multipart'] = keep
json.dump(state, open(R + 'blockstates/pipe_tank.json', 'w'), indent=1); open(R + 'blockstates/pipe_tank.json', 'a').write('\n')
for p in glob.glob(P + 'water_*.json'): os.remove(p)
for p in glob.glob(R + 'models/block/**/*.json', recursive=True):
    m = json.load(open(p))
    if 'render_type' in m: save(p, m)
