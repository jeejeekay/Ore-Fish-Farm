"""Redraws bucket-of-fish sprites from the fish's tank model pieces (front + body + tail), with gen_fish_buckets,
and the fish-only part of each (fish_bucket_fish/<fish>.png) that is laid over another habitat's bucket.
   python tools/split_fish_models.py /tmp/split
   python tools/redraw_buckets.py <vanilla ref folder> <fish> [<fish> ...]
The ref folder holds vanilla's bucket sprites (see gen_fish_buckets.bucket)."""
import sys, os, json
sys.path.insert(0, os.path.dirname(__file__))
from gen_fish_buckets import side, shrink, bucket
OFF = 'common/src/main/resources/assets/orefishfarm'; SPLIT = '/tmp/split/assets/orefishfarm'
DATA = 'common/src/main/resources/data/orefishfarm/orefishfarm_fish'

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
        h = json.load(open(fp)).get('habitat') if os.path.exists(fp) else None
        if isinstance(h, list): h = h[0] if h else None   # several habitats: its own is first
        hab = (h or 'orefishfarm:water').split(':')[1]
        paths = []
        for part in ('_front', '', '_tail'):   # a piece may live in models/ or only in the split output; not every fish has a front
            for p in (f'{OFF}/models/fish/{name}{part}.json', f'{SPLIT}/models/fish/{name}{part}.json'):
                if os.path.exists(p): paths.append(p); break
        fish = shrink(side(paths, resolve))
        bucket(ref, fish, hab).save(f'{OFF}/textures/item/fish_bucket/{name}.png')
        # Just the fish, where it lies in that sprite: drawn over another habitat's bucket (a lava bucket) for a
        # fish that can live in more than one habitat (FishBucketRenderer, models/item/fish_bucket_fish/<fish>.json).
        from PIL import Image
        part = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); part.alpha_composite(fish, (3, 1))
        os.makedirs(f'{OFF}/textures/item/fish_bucket_fish', exist_ok=True); os.makedirs(f'{OFF}/models/item/fish_bucket_fish', exist_ok=True)
        part.save(f'{OFF}/textures/item/fish_bucket_fish/{name}.png')
        with open(f'{OFF}/models/item/fish_bucket_fish/{name}.json', 'w') as out:
            json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'orefishfarm:item/fish_bucket_fish/{name}'}}, out, indent=2); out.write('\n')
        print(name, hab)
