"""Hand-drawn 16x16 item sprites for the 1.10.0 fish (run after fish_new.py --sprites; it draws over some of those)."""
from PIL import Image
A = 'common/src/main/resources/assets/orefishfarm/textures/item'
rgb = lambda h: tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)
SNAIL = """
................
......oooooo....
k..k.olhhhlmo...
f..f.olmooolmbo.
.f..folmohhomlbo
.f..folmomhomlbo
.ffffolmoommolbo
fFFFFolmmooolmbo
fFFFFfolmmmmlmo.
ffffFfnoooooonn.
.fFFfNNnNNnNNnNn
.nnnnnnnnnnnnnnn
"""
OAR = """
.............dd.
............rSd.
...........rsSd.
..........rsSd..
.........rsSd...
..R.....rsSd....
.Rr..R.rsSd.....
..r.Rr.rsSd.....
..rr.rrssd......
...rrrrsSd......
...dssssSd......
..dskssSd..r....
..dsssSd...rR...
..dSSSd....RR...
...ddd..........
"""
def draw(name, art, pal, top=0):
    im = Image.new('RGBA', (16, 16)); rows = art.strip('\n').split('\n')
    for y, row in enumerate(rows):
        assert len(row) == 16, (name, y, len(row))
        for x, c in enumerate(row):
            if c != '.': im.putpixel((x, y + top), rgb(pal[c]))
    im.save(f'{A}/{name}.png')
draw('debris_snail', SNAIL, dict(o='#2b1d1c', b='#553a33', m='#6d4c42', l='#866354', h='#a98470', n='#2b2529', N='#635c60', f='#7a3a2b', F='#c66c46', w='#fff0d2', k='#1a1622'), 2)
draw('slime_snail', SNAIL, dict(o='#3f8a38', b='#549f49', m='#7cc76a', l='#94db80', h='#b9f0a4', n='#2f6d2a', N='#86d174', f='#3f8a38', F='#86d174', w='#f6fcec', k='#1a2616'), 2)
draw('oarstrum', OAR, dict(d='#553e4b', S='#925e64', s='#d9c0c8', r='#b23a50', R='#e47a80', k='#22121c'), 1)
# Sturganium: the Sturgzinc's sprite in uranium
src = Image.open(f'{A}/sturgzinc.png').convert('RGBA'); out = src.copy()
px = [p for p in src.get_flattened_data() if p[3]]; ls = sorted(sum(p[:3]) for p in px); lo, hi = ls[0], ls[-1]
ramp = ['#0f1a14', '#1a2e1f', '#26472e', '#35653a', '#5b9150', '#8fc872']
for y in range(16):
    for x in range(16):
        p = src.getpixel((x, y))
        if not p[3]: continue
        t = (sum(p[:3]) - lo) / (hi - lo); out.putpixel((x, y), rgb('#1fe01f') if t > .93 else rgb(ramp[min(5, int(t * 6))]))
out.save(f'{A}/sturganium.png')
im = Image.open(f'{A}/calorcanth.png').convert('RGBA')
for x, y, c in ((2, 11, '#6e1430'), (3, 10, '#6e1430'), (3, 11, '#e8be6e'), (4, 11, '#6e1430'), (3, 12, '#8a1a3a')): im.putpixel((x, y), rgb(c))
im.save(f'{A}/calorcanth.png')
ANGLER = """
.yY.............
.YW...oooo......
..o.oobbbboo.oo.
...obbbbbbbbogGo
..obbbbbbbbbogGo
..obkbbbbbbbbgo.
.obbbbbbbbbbbgGo
.occcbbbbgGbbogo
.obbbbbbbbGbb.oo
.ommbbbbbbbmo...
..ommmmbbmmmo...
...ommmmmmmo....
....ooommoo.....
.......ogo......
"""
draw('anglowfish', ANGLER, dict(y='#f0bd5e', Y='#ffe7a0', W='#fff5cf', o='#15131c', G='#4a445c', g='#6a5f78', b='#393449', m='#615a75', c='#1f1c29', k='#e8be6e', w='#d6d0c4'), 1)
