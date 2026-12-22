"""Makes the Fish Tank's item model from the placed tank's own parts, so the two can't drift apart: the base, floor and a
decor model, plus the glass and water that TankGeometry gives a lone tank. Run it again after changing how tanks look:
    python3 tools/tank-item/make.py          (from the repo root; needs a JDK)
Writes the item model of every loader project there is (Forge/NeoForge: a two-part composite; Fabric: one plain model)."""
import json, os, subprocess, tempfile
A = 'common/src/main/resources/assets/orefishfarm/models/block/tank/'
SRC = 'common/src/main/java/IGoByJake/orefishfarm/block/TankGeometry.java'
DUMP = '''import IGoByJake.orefishfarm.block.TankGeometry;
public class Dump { public static void main(String[] a) { for (var f : TankGeometry.faces(TankGeometry.KNOWN))
  System.out.println(f.dir + " " + f.glass + " " + f.cull + " " + f.fades + " " + f.from[0] + " " + f.from[1] + " " + f.from[2] + " " + f.to[0] + " " + f.to[1] + " " + f.to[2]); } }'''
with tempfile.TemporaryDirectory() as t:
    open(t + '/Dump.java', 'w').write(DUMP)
    subprocess.check_call(['javac', '-d', t, SRC, t + '/Dump.java'], stderr=subprocess.DEVNULL)
    faces = [l.split() for l in subprocess.check_output(['java', '-cp', t, 'Dump'], stderr=subprocess.DEVNULL, text=True).splitlines()]
DIRS = ['down', 'up', 'north', 'south', 'west', 'east']
EDGES = {'up': 'wens', 'down': 'wesn', 'north': 'ewud', 'south': 'weud', 'west': 'nsud', 'east': 'snud'}  # as TankExtrasModel.mask
INDEX = {'d': 0, 'u': 1, 'n': 2, 's': 3, 'w': 4, 'e': 5}

def uv(d, f, t):  # as TankExtrasModel.defaultUv
    return {'down': [f[0], 16 - t[2], t[0], 16 - f[2]], 'up': [f[0], f[2], t[0], t[2]], 'north': [16 - t[0], 16 - t[1], 16 - f[0], 16 - f[1]],
            'south': [f[0], 16 - t[1], t[0], 16 - f[1]], 'west': [f[2], 16 - t[1], t[2], 16 - f[1]], 'east': [16 - t[2], 16 - t[1], 16 - f[2], 16 - f[1]]}[d]

def window(u, mask):  # as TankExtrasModel.window
    for a in (0, 1):
        lo, hi = mask >> (a * 2) & 1, mask >> (a * 2 + 1) & 1
        n, flip = abs(u[a + 2] - u[a]), u[a + 2] < u[a]
        if lo and not hi: m = (0, n)
        elif hi and not lo: m = (16 - n, 16)
        elif lo: m = (0, 16)
        else: continue
        u[a], u[a + 2] = (m[1], m[0]) if flip else m
    return u

frame, ftex = [], {'particle': 'orefishfarm:block/fish_tank_frame'}
for part in ('fish_base', 'floor_water', 'decor/water_small_0'):
    m = json.load(open(A + part + '.json'))
    ftex.update({k: v for k, v in m['textures'].items() if k != 'particle'})
    frame += m['elements']
for e in frame:
    for f in e['faces'].values(): f.pop('cullface', None)
water, inner, outer, gtex = [], [], [], {'water': 'minecraft:block/water_still', 'particle': 'orefishfarm:block/fish_tank_frame'}
for d, glass, cull, fades, *p in faces:
    d, p, fades = DIRS[int(d)], [float(x) for x in p], int(fades)
    f, t = p[:3], p[3:]
    u = uv(d, f, t)
    if glass == 'true':
        mask = sum(1 << k for k, c in enumerate(EDGES[d]) if fades >> INDEX[c] & 1)
        gtex['glass_%d' % mask] = 'orefishfarm:block/tank_glass_%d' % mask
        el = {'from': f, 'to': t, 'faces': {d: {'uv': window(u, mask), 'texture': '#glass_%d' % mask}}}
        (outer if cull == 'true' else inner).append(el)
    else:
        water.append({'from': f, 'to': t, 'faces': {d: {'uv': u, 'texture': '#water', 'tintindex': 0}}})
clear = water + inner + outer
P = 'src/main/resources/assets/orefishfarm/models/item/fish_tank.json'
for loader in ('forge', 'neoforge', 'fabric'):
    if not os.path.isdir(loader): continue
    if loader == 'fabric': m = {'parent': 'minecraft:block/block', 'textures': {**ftex, **gtex}, 'elements': frame + clear}
    else: m = {'loader': loader + ':composite', 'parent': 'minecraft:block/block', 'textures': {'particle': ftex['particle']}, 'children': {
        'frame': {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'textures': ftex, 'elements': frame},
        'glass': {'parent': 'minecraft:block/block', 'render_type': 'minecraft:translucent', 'textures': gtex, 'elements': clear}},
        'item_render_order': ['frame', 'glass']}
    json.dump(m, open(os.path.join(loader, P), 'w'), indent=1)
    print(loader, len(frame), 'solid parts,', len(water), 'water,', len(inner), 'inner glass,', len(outer), 'outer glass')
