"""Redraws bucket-of-fish sprites from the fish's tank model pieces (front + body + tail), with gen_fish_buckets.
   python tools/split_fish_models.py /tmp/split
   python tools/redraw_buckets.py <vanilla ref folder> <fish> [<fish> ...]
The ref folder holds vanilla's bucket sprites (see gen_fish_buckets.bucket)."""
import sys, os, json
sys.path.insert(0, os.path.dirname(__file__))
from gen_fish_buckets import side, shrink, bucket
OFF = 'forge/src/main/resources/assets/orefishfarm'; SPLIT = '/tmp/split/assets/orefishfarm'
DATA = 'forge/src/main/resources/data/orefishfarm/orefishfarm_fish'

def resolve(kind, rid):
    ns, path = rid.split(':')
    if kind == 'model':
        p = f'{OFF}/models/{path}.json'
        return p if os.path.exists(p) else f'{SPLIT}/models/{path}.json'
    return f'{OFF}/textures/{path}.png'

if __name__ == '__main__':
    ref = sys.argv[1]
    for name in sys.argv[2:]:
        fp = f'{DATA}/{name}.json'
        hab = (json.load(open(fp)).get('habitat') or 'orefishfarm:water').split(':')[1] if os.path.exists(fp) else 'water'
        paths = []
        for part in ('_front', '', '_tail'):   # a piece may live in models/ or only in the split output
            p = f'{OFF}/models/fish/{name}{part}.json'
            paths.append(p if os.path.exists(p) else f'{SPLIT}/models/fish/{name}{part}.json')
        bucket(ref, shrink(side(paths, resolve)), hab).save(f'{OFF}/textures/item/fish_bucket/{name}.png')
        print(name, hab)
