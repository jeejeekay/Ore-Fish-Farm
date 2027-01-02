"""Minecraft 26.1+ only: cuts every face of the pipes (glass and water) along the same lines, 5, 6, 10 and 11.

Where a face in one piece meets one in three pieces, the corners in the middle of the edge make a dotted hairline. With
the same lines everywhere every corner meets a corner. Run from the repository's top folder after
pipe_water_with_glass.py; running it again changes nothing (the results are committed).
"""
import glob, json
P = 'common/src/main/resources/assets/orefishfarm/models/block/pipe/'
LINES = (5, 6, 10, 11)
NORMAL = {'west': 0, 'east': 0, 'down': 1, 'up': 1, 'north': 2, 'south': 2}
# which way the picture runs on each face: (axis, 1 or -1) for u and v
UV = {'up': ((0, 1), (2, 1)), 'down': ((0, 1), (2, -1)), 'north': ((0, -1), (1, -1)), 'south': ((0, 1), (1, -1)),
      'west': ((2, 1), (1, -1)), 'east': ((2, -1), (1, -1))}

def num(x): return int(x) if x == int(x) else x

def cut(e):
    (d, face), = e['faces'].items()
    f, t = e['from'], e['to']
    a, b = (i for i in range(3) if i != NORMAL[d])
    steps = {i: sorted({f[i], t[i], *(x for x in LINES if f[i] < x < t[i])}) for i in (a, b)}
    for a0, a1 in zip(steps[a], steps[a][1:]):
        for b0, b1 in zip(steps[b], steps[b][1:]):
            lo, hi, new = list(f), list(t), dict(face)
            lo[a], hi[a], lo[b], hi[b] = a0, a1, b0, b1
            if 'uv' in face:    # the same part of the picture as before
                uv = list(face['uv'])
                for k, (i, way) in enumerate(UV[d]):
                    at = lambda x: face['uv'][k] + (face['uv'][k + 2] - face['uv'][k]) * ((x - f[i]) if way > 0 else (t[i] - x)) / (t[i] - f[i])
                    uv[k], uv[k + 2] = num(at(lo[i] if way > 0 else hi[i])), num(at(hi[i] if way > 0 else lo[i]))
                new['uv'] = uv
            yield {**e, 'from': lo, 'to': hi, 'faces': {d: new}}

for p in glob.glob(P + '*.json'):
    if p.split('/')[-1].split('_')[0] not in ('core', 'arm'): continue
    m = json.load(open(p))
    m['elements'] = [c for e in m['elements'] for c in cut(e)]
    json.dump(m, open(p, 'w'), indent=1); open(p, 'a').write('\n')
