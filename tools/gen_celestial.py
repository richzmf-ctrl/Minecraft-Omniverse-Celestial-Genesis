#!/usr/bin/env python3
"""Original 3D Celestial model (cuboid elements, emissive eyes and energy seams) + textures + lang.
Rendered in-world by an item display entity scaled to ~200 blocks tall."""
import json, os, random
from PIL import Image
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
A = f'{ROOT}/src/main/resources/assets/zmf_omniverse'
NS = 'zmf_omniverse'

def tex(name, base, var, seed, seams=None):
    r = random.Random(seed); img = Image.new('RGBA', (16, 16)); p = img.load()
    for y in range(16):
        for x in range(16):
            k = 1 + (r.random() - .5) * var
            p[x, y] = tuple(max(0, min(255, int(c * k))) for c in base) + (255,)
    if seams:
        for (x0, y0, x1, y1) in seams:
            for y in range(y0, y1):
                for x in range(x0, x1): p[x, y] = (255, 110, 30, 255)
    os.makedirs(f'{A}/textures/celestial', exist_ok=True)
    img.save(f'{A}/textures/celestial/{name}.png')

tex('armor', (32, 32, 46), .25, 1)
tex('plate', (52, 52, 74), .18, 2, seams=[(0, 7, 16, 8)])
tex('edge', (88, 86, 120), .12, 3)
tex('eye', (255, 140, 40), .08, 4)
tex('glow', (255, 90, 20), .10, 5)
tex('sigil', (40, 36, 52), .1, 6, seams=[(6, 2, 10, 3), (6, 13, 10, 14), (2, 6, 3, 10), (13, 6, 14, 10), (7, 7, 9, 9)])

def box(fr, to, t, light=0):
    e = {'from': fr, 'to': to, 'faces': {f: {'texture': '#' + t} for f in ('north', 'south', 'east', 'west', 'up', 'down')}}
    if light: e['light_emission'] = light
    return e

# Model space: x -16..32 (centre 8), y -16..32 (feet at -16), z -16..32 (front = +z, centre 8). Total height 48 units.
E = []
E += [box([3, -16, 5], [7, 4, 11], 'armor'), box([9, -16, 5], [13, 4, 11], 'armor')]                 # legs
E += [box([2.5, -16, 4], [7.5, -13, 12.5], 'edge'), box([8.5, -16, 4], [13.5, -13, 12.5], 'edge')]   # boots
E += [box([2.8, -6, 10.9], [7.2, -5.6, 11.2], 'glow', 12), box([8.8, -6, 10.9], [13.2, -5.6, 11.2], 'glow', 12)]
E += [box([1, 4, 3], [15, 10, 13], 'plate')]                                                           # waist
E += [box([-1, 10, 2], [17, 24, 14], 'armor'), box([0, 22, 1.5], [16, 25, 14.5], 'plate')]             # chest
E += [box([5, 13, 13.9], [11, 19, 14.4], 'sigil', 10)]                                                 # chest sigil
for z in (14.05,):
    E += [box([0.5, 16, z], [5, 16.4, z + .2], 'glow', 15), box([11, 18, z], [15.5, 18.4, z + .2], 'glow', 15), box([4, 12, z], [12, 12.3, z + .2], 'glow', 15)]
E += [box([-8, 20, 1], [0, 28, 15], 'edge'), box([16, 20, 1], [24, 28, 15], 'edge')]                  # pauldrons
E += [box([-7, 5, 4], [-1, 21, 12], 'armor'), box([17, 5, 4], [23, 21, 12], 'armor')]                 # arms
E += [box([-8, -1, 3], [0, 5, 13], 'plate'), box([16, -1, 3], [24, 5, 13], 'plate')]                  # gauntlets
E += [box([-6.5, 6, 11.9], [-1.5, 6.4, 12.2], 'glow', 13), box([17.5, 6, 11.9], [22.5, 6.4, 12.2], 'glow', 13)]
E += [box([5, 24, 5], [11, 26, 11], 'armor')]                                                          # neck
E += [box([3.5, 26, 3.5], [12.5, 32, 13], 'armor'), box([4, 30, 4], [12, 32, 12.5], 'edge')]          # helmet
E += [box([7.4, 32, 6], [8.6, 32, 12], 'edge')]                                                        # crest base (flat)
E += [box([7.6, 26.5, 12.9], [8.4, 31.5, 13.3], 'plate')]                                              # face ridge
for row, y in enumerate((30.2, 28.8, 27.4)):                                                           # six eyes: 3 per side, vertical
    E += [box([5.2 - row * .2, y, 12.95], [6.8 - row * .2, y + .7, 13.35], 'eye', 15)]
    E += [box([9.2 + row * .2, y, 12.95], [10.8 + row * .2, y + .7, 13.35], 'eye', 15)]

model = {'textures': {k: f'{NS}:celestial/{k}' for k in ('armor', 'plate', 'edge', 'eye', 'glow', 'sigil')}, 'elements': E}
model['textures']['particle'] = f'{NS}:celestial/armor'
os.makedirs(f'{A}/models/celestial', exist_ok=True)
json.dump(model, open(f'{A}/models/celestial/celestial.json', 'w'), indent=1)
for name, mdl in (('celestial_model', f'{NS}:celestial/celestial'),):
    json.dump({'model': {'type': 'minecraft:model', 'model': mdl}}, open(f'{A}/items/{name}.json', 'w'), indent=2)
# Celestial Beacon item (summons / dismisses the Celestial) + Observatory item
def icon(name, draw):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); p = img.load(); draw(p); img.save(f'{A}/textures/item/{name}.png')
    json.dump({'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}}, open(f'{A}/items/{name}.json', 'w'), indent=2)
    os.makedirs(f'{A}/models/item', exist_ok=True)
    json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{name}'}}, open(f'{A}/models/item/{name}.json', 'w'), indent=2)
def beacon(p):
    for y in range(3, 15):
        for x in range(5, 11): p[x, y] = (40, 38, 56, 255)
    for (x, y) in ((6, 5), (6, 7), (6, 9), (9, 5), (9, 7), (9, 9)): p[x, y] = (255, 140, 40, 255)
    for x in range(4, 12): p[x, 14] = (90, 88, 120, 255)
def scope(p):
    for i in range(10):
        for t in range(2): p[3 + i, 11 - i // 2 - t] = (180, 170, 140, 255)
    for (x, y) in ((12, 4), (13, 5), (12, 6)): p[x, y] = (230, 230, 255, 255)
    for y in range(11, 15): p[7, y] = (90, 70, 50, 255); p[5 + (y - 11), y] = (90, 70, 50, 255); p[9 - (y - 11), y] = (90, 70, 50, 255)
icon('celestial_beacon', beacon)
icon('observatory_lens', scope)
lp = f'{A}/lang/en_us.json'; lang = json.load(open(lp))
lang.update({f'item.{NS}.celestial_beacon': 'Celestial Beacon', f'item.{NS}.observatory_lens': 'Observatory Lens', f'item.{NS}.celestial_model': 'Celestial (model)'})
json.dump(lang, open(lp, 'w'), indent=2, ensure_ascii=False)
print('celestial elements', len(E))
