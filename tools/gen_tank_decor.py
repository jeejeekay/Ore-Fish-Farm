import json, os, sys, itertools
root = sys.argv[1]  # .../assets/orefishfarm
mdir = os.path.join(root, 'models/block/tank')
ddir = os.path.join(mdir, 'decor'); os.makedirs(ddir, exist_ok=True)
FLOOR_Y = 3.01

LOOKS = {
    'water': dict(floor='minecraft:block/sand', rock=['minecraft:block/cobblestone', 'minecraft:block/mossy_cobblestone', 'minecraft:block/stone'],
                  pebble='minecraft:block/gravel', short='minecraft:block/seagrass', tall='minecraft:block/kelp_plant'),
    'lava': dict(floor='minecraft:block/soul_soil', rock=['minecraft:block/blackstone', 'minecraft:block/basalt_side', 'minecraft:block/polished_blackstone'],
                 pebble='minecraft:block/magma', short='minecraft:block/crimson_roots', tall='minecraft:block/weeping_vines_plant'),
    'void': dict(floor='minecraft:block/end_stone', rock=['minecraft:block/end_stone', 'minecraft:block/chorus_plant', 'minecraft:block/chorus_flower'],
                 pebble='minecraft:block/end_stone', short='minecraft:block/chorus_flower', tall='minecraft:block/chorus_plant'),  # only VOID below uses these
}

def box(x, z, w, d, h, tex, y=FLOOR_Y - 0.01):
    faces = {f: {'texture': tex} for f in ('north', 'south', 'east', 'west', 'up')}
    return {'from': [x, y, z], 'to': [x + w, y + h, z + d], 'faces': faces}

def plant(x, z, size, h, tex):
    out = []
    for ang in (45, -45):
        out.append({'from': [x - size / 2, FLOOR_Y, z], 'to': [x + size / 2, FLOOR_Y + h, z],
                    'faces': {'north': {'texture': tex, 'uv': [0, 0, 16, 16]}, 'south': {'texture': tex, 'uv': [0, 0, 16, 16]}},
                    'rotation': {'origin': [x, FLOOR_Y, z], 'axis': 'y', 'angle': ang}, 'shade': False})
    return out

# Arrangements per size tier: lists of ('rock', x, z, w, d, h, rockIndex) / ('peb', x, z, s) / ('short'|'tall', x, z, size, h)
# Rocks and pebbles stay in the corner squares of the block (x and z both within 1.5-5.5 or 10.5-14.5), so a
# clear cross-shaped lane runs through the middle for bottom feeders (AquariumRenderer); plants may stand anywhere.
TIERS = {
    'small': [
        [('peb', 3, 12.5, 2), ('peb', 12.5, 3.5, 1.5), ('short', 8, 12, 4, 6)],
        [('rock', 2.5, 10.5, 3, 3, 2.5, 0), ('short', 12, 4, 4, 7)],
        [('short', 4, 11, 4, 6), ('short', 11.5, 4.5, 3, 4.5)],
        [('peb', 3, 3, 1.5), ('peb', 4.5, 4, 2), ('peb', 3.5, 4.6, 1.5), ('short', 12, 12, 3, 5)],
        [('rock', 11, 2.5, 3.5, 3, 2, 1), ('peb', 3.5, 12.5, 1.5)],
    ],
    'medium': [
        [('rock', 2, 2, 3.5, 3.5, 3.5, 0), ('peb', 12.5, 3.5, 2), ('short', 12, 12, 4, 8)],
        [('short', 4, 12, 5, 9), ('short', 5.5, 13.5, 4, 7), ('peb', 12.5, 3.5, 2)],
        [('rock', 10.5, 10.5, 3.5, 3.5, 3, 1), ('rock', 11, 11, 2.5, 2.5, 5, 0), ('short', 4, 4, 4, 6)],
        [('tall', 3.5, 3.5, 4, 10), ('short', 8, 4, 4, 7), ('tall', 12.5, 12.5, 4, 9)],
        [('rock', 2, 10.5, 3.5, 3.5, 3, 2), ('peb', 12.5, 3.5, 2), ('peb', 13, 4.6, 1.5)],
    ],
    'large': [
        [('rock', 1.8, 1.8, 3.7, 3.7, 5, 0), ('rock', 2.3, 2.3, 2.7, 2.7, 7, 1), ('rock', 10.7, 10.7, 3.3, 3.3, 3, 2), ('peb', 12.5, 3.5, 2)],
        [('tall', 3.5, 3.5, 5, 13), ('tall', 12.5, 3.5, 5, 11), ('tall', 3.5, 12.5, 4, 12), ('short', 12.5, 12.5, 4, 7)],
        [('rock', 1.8, 10.5, 3.7, 3.7, 4, 2), ('rock', 10.5, 1.8, 3.7, 3.7, 6, 0), ('rock', 10.8, 10.8, 3, 3, 3, 1), ('short', 4, 4, 4, 7)],
        [('rock', 10.5, 10.5, 3.8, 3.8, 5, 1), ('tall', 3.5, 3.5, 5, 12), ('short', 3.5, 12.5, 4, 8)],
        [('tall', 3.5, 3.5, 6, 13), ('peb', 12.5, 3.5, 2), ('peb', 12.5, 12.5, 2), ('peb', 3.5, 12.5, 1.5)],
    ],
}

# ---- The void's decor is its own: a chorus garden, little chorus plants built like the real ones, and end stone rocks.
# Vanilla textures (a resource pack's chorus shows here too). Everything stays 1.5 px off the glass, and plants stand
# in the corners with their arms no further in than 6.6, over the lanes.
def part(x, y, z, w, h, d, tex, uv=None, down=True):
    faces = {}
    for f in ('north', 'south', 'east', 'west', 'up', 'down'):
        if f == 'down' and not down: continue
        faces[f] = {'texture': tex}
        if uv: faces[f]['uv'] = [round(min(16, v), 2) for v in uv]
    r = lambda v: round(v, 3)
    return {'from': [r(x), r(y), r(z)], 'to': [r(x + w), r(y + h), r(z + d)], 'faces': faces}

def bloom(x, y, z, s):
    return [part(x - s / 2 + .4, y, z - s / 2 + .4, s - .8, .8, s - .8, '#stem', (2, 2, 2 + 2 * (s - .8), 4)),
            part(x - s / 2, y + .7, z - s / 2, s, s - .4, s, '#flower', (4.5, 3, 11.5, 10))]

def chorus(x, z, h, w, s, arms=()):
    """A chorus plant h high with a bloom of size s; arms: (height, side, reach, rise, bloom size)."""
    top = FLOOR_Y + h
    out = [part(x - w / 2, FLOOR_Y - .01, z - w / 2, w, h + .01, w, '#stem', (1, 0, 1 + w * 2, h * 2), down=False)] + bloom(x, top, z, s)
    for ah, side, reach, rise, size in arms:
        dx, dz = {'n': (0, -1), 's': (0, 1), 'e': (1, 0), 'w': (-1, 0)}[side]
        y, a, cx, cz = FLOOR_Y + ah, 1.0, x + dx * reach, z + dz * reach
        near, far = .4, reach - a / 2  # from inside the stem to the upright's side: no two faces share a plane
        x0, x1 = (sorted((x + dx * near, x + dx * far)) if dx else (x - a / 2, x + a / 2))
        z0, z1 = (sorted((z + dz * near, z + dz * far)) if dz else (z - a / 2, z + a / 2))
        out += [part(x0, y, z0, x1 - x0, a, z1 - z0, '#stem', (3, 8, 3 + reach * 2, 10)),
                part(cx - a / 2, y, cz - a / 2, a, a + rise, a, '#stem', (8, 1, 10, 1 + (a + rise) * 2))] + bloom(cx, y + a + rise, cz, size)
    return out

def stones(x, z, s=1.0, flip=False):
    x, z = (min(v, 14.4 - r * s) for v, r in ((x, 3.4), (z, 3.2)))  # off the glass
    a, b = ((x, z, 2.6, 2.3), (x + 1.5 * s, z + 1.4 * s, 1.9, 1.8)) if not flip else ((x + .8 * s, z, 2.6, 2.3), (x, z + 1.3 * s, 1.9, 1.9))
    return [part(px, FLOOR_Y - .01, pz, pw * s, ph * s, pd * s, '#stone', down=False) for (px, pz, pw, pd), ph in ((a, 1.8), (b, 1.0))]

VOID = {
    'small': [
        stones(2, 10.8) + chorus(12, 4, 4.2, 1.2, 2.4, [(1.4, 'w', 2.4, 1, 2), (2.6, 's', 2, .6, 1.8)]),
        chorus(4, 12, 3.2, 1.2, 2.3, [(1.2, 'e', 2.1, .6, 1.8)]) + chorus(12.2, 3.8, 1.6, 1.1, 2),
        stones(10.9, 2, flip=True) + chorus(12, 12, 5, 1.2, 2.4, [(2, 'n', 2.4, 1.2, 2)]),
        chorus(4, 4, 4.6, 1.2, 2.4, [(1.6, 's', 2.4, 1, 2), (3, 'w', 1.5, .5, 1.7)]) + stones(11, 11.2, .85),
        stones(2, 2, 1.1) + stones(11.2, 11.4, .8, True) + chorus(4, 12.2, 1.8, 1.1, 2),
    ],
    'medium': [
        stones(10.8, 2) + chorus(4, 12, 7, 1.3, 2.5, [(1.8, 'e', 2.5, 1.4, 2.1), (3.6, 'n', 2.5, 1.6, 2.1), (5.2, 'w', 1.5, .5, 1.8)])
            + chorus(12.2, 12.2, 1.6, 1.1, 2, [(.5, 'n', 1.9, .1, 1.7)]),
        chorus(4, 4, 6, 1.3, 2.4, [(1.5, 's', 2.4, 1.2, 2), (3.2, 'e', 2.5, 1.2, 2)]) + chorus(12, 12, 3.6, 1.2, 2.2, [(1.3, 'w', 2.2, .6, 1.8)]),
        stones(2, 2, 1.15, True) + chorus(12, 4, 7.4, 1.3, 2.5, [(2.4, 'w', 2.5, 1.8, 2.1), (4.4, 's', 2.4, 1.2, 2), (5.6, 'e', 1.5, .5, 1.7)]),
        chorus(4, 12, 5, 1.2, 2.3, [(2, 'n', 2.3, 1, 2)]) + chorus(12, 4, 4, 1.2, 2.3, [(1.2, 's', 2.4, 1.2, 2), (2.6, 'w', 2, .4, 1.8)]) + stones(11, 11, .9),
        stones(10.7, 10.8, 1.2) + stones(2.2, 2.2, .8, True) + chorus(4, 12.2, 4.6, 1.2, 2.3, [(1.6, 'e', 2.3, 1, 2)]),
    ],
    'large': [
        stones(10.6, 10.8, 1.15) + chorus(4, 4, 8.6, 1.4, 2.6, [(1.6, 's', 2.5, 1.6, 2.1), (3.6, 'e', 2.5, 1.8, 2.1), (5.6, 'w', 1.5, .8, 1.8), (6.4, 'n', 1.5, .6, 1.8)])
            + chorus(12, 4, 4, 1.2, 2.3, [(1.4, 's', 2.4, 1.2, 2), (2.6, 'w', 2.2, .4, 1.8)]) + chorus(3.8, 12.4, 1.4, 1.1, 2),
        chorus(12, 12, 9, 1.4, 2.6, [(2, 'n', 2.5, 1.8, 2.1), (4.2, 'w', 2.5, 1.8, 2.1), (6.4, 'e', 1.5, .6, 1.8)])
            + chorus(4, 4, 5.4, 1.3, 2.4, [(1.8, 'e', 2.4, 1.2, 2), (3.4, 's', 2.3, .8, 1.9)]) + stones(2, 10.9, 1.1, True),
        stones(2, 2, 1.25) + stones(11, 2.2, .9, True) + chorus(4, 12, 7.6, 1.3, 2.5, [(2.2, 'n', 2.5, 1.6, 2.1), (4.4, 'e', 2.5, 1.4, 2)]),
        chorus(12, 4, 8, 1.4, 2.6, [(1.8, 'w', 2.5, 1.6, 2.1), (3.8, 's', 2.5, 1.8, 2.1), (5.8, 'n', 1.5, .6, 1.8)])
            + chorus(12.2, 12.2, 2, 1.1, 2.1) + chorus(4, 12, 4.4, 1.2, 2.3, [(1.4, 'e', 2.4, 1.2, 2)]) + stones(2.1, 2.1),
        stones(10.8, 11, 1.1, True) + chorus(4, 4, 6.6, 1.3, 2.5, [(2, 'e', 2.5, 1.4, 2.1), (3.8, 's', 2.4, 1.2, 2), (4.8, 'w', 1.5, .5, 1.7)])
            + chorus(12, 4, 2.4, 1.1, 2.1, [(.8, 's', 2, .4, 1.8)]),
    ],
}

def build_void(els):
    for e in els:
        for i in (0, 2): assert e['from'][i] >= 1.5 and e['to'][i] <= 14.5, e
        assert not (e['from'][0] < 9.4 and e['to'][0] > 6.6 and e['from'][2] < 9.4 and e['to'][2] > 6.6), e  # the middle stays free
        assert e['to'][1] <= 15
    return {'render_type': 'minecraft:cutout', 'ambientocclusion': False,
            'textures': {'particle': 'minecraft:block/end_stone', 'stone': 'minecraft:block/end_stone', 'stem': 'minecraft:block/chorus_plant', 'flower': 'minecraft:block/chorus_flower'}, 'elements': els}

def build(look, parts):
    t = LOOKS[look]
    textures = {'particle': t['floor'], 'pebble': t['pebble'], 'short': t['short'], 'tall': t['tall']}
    for i, r in enumerate(t['rock']): textures[f'rock{i}'] = r
    els = []
    for p in parts:
        k = p[0]
        if k == 'rock': els.append(box(p[1], p[2], p[3], p[4], p[5], f'#rock{p[6]}'))
        elif k == 'peb': els.append(box(p[1] - p[3] / 2, p[2] - p[3] / 2, p[3], p[3], p[3] * 0.7, '#pebble'))
        elif k in ('short', 'tall'): els += plant(p[1], p[2], p[3], p[4], '#' + k)
    return {'render_type': 'minecraft:cutout', 'ambientocclusion': False, 'textures': textures, 'elements': els}

written = []
for look in LOOKS:
    # The floor surface on its own (decor is separate now).
    t = LOOKS[look]
    floor = {'render_type': 'minecraft:cutout', 'ambientocclusion': False, 'textures': {'floor': t['floor'], 'particle': t['floor']},
             'elements': [{'from': [0, FLOOR_Y, 0], 'to': [16, FLOOR_Y, 16], 'faces': {'up': {'texture': '#floor'}}}]}
    json.dump(floor, open(os.path.join(mdir, f'floor_{look}.json'), 'w'), indent=2)
    for tier, sets in TIERS.items():
        for i, parts in enumerate(sets):
            name = f'{look}_{tier}_{i}'
            json.dump(build_void(VOID[tier][i]) if look == 'void' else build(look, parts), open(os.path.join(ddir, name + '.json'), 'w'), indent=2)
            written.append(name)
# (Same layer as the other picks: without one Embeddium draws another pick there, solid.)
json.dump({'render_type': 'minecraft:cutout', 'textures': {'particle': 'minecraft:block/sand'}, 'elements': []}, open(os.path.join(ddir, 'none.json'), 'w'), indent=2)

# Blockstate: decor entries for every look and tier, picked per position from a weighted list, in 4 rotations.
SIDES = ['north', 'east', 'south', 'west']
def tier_when(look, tier):
    base = {'look': look, 'down': 'false'}  # power tanks keep their decor too
    if tier == 'small':
        return dict(base, **{s: 'false' for s in SIDES})
    if tier == 'large':
        return dict(base, **{s: 'true' for s in SIDES})
    # medium: at least one side joined and at least one side glass
    return {'OR': [dict(base, **{a: 'true', b: 'false'}) for a, b in itertools.permutations(SIDES, 2)]}

def choices(look, tier):
    out = []
    for i in range(len(TIERS[tier])):
        for y in (0, 90, 180, 270):
            e = {'model': f'orefishfarm:block/tank/decor/{look}_{tier}_{i}', 'weight': 2}
            if y: e['y'] = y
            out.append(e)
    # some bare floor too, more often in the small tier (a lone tank shouldn't always be busy)
    out.append({'model': 'orefishfarm:block/tank/decor/none', 'weight': {'small': 6, 'medium': 4, 'large': 2}[tier]})
    return out

bs_path = os.path.join(root, 'blockstates/fish_tank.json')
bs = json.load(open(bs_path))
mp = [p for p in bs['multipart'] if 'decor/' not in json.dumps(p.get('apply'))]
idx = max(i for i, p in enumerate(mp) if 'floor_' in json.dumps(p.get('apply'))) + 1
new = [{'when': tier_when(look, tier), 'apply': choices(look, tier)} for look in LOOKS for tier in TIERS]
mp[idx:idx] = new
bs['multipart'] = mp
json.dump(bs, open(bs_path, 'w'), indent=2)
print(len(written), 'decor models,', len(new), 'blockstate entries')
