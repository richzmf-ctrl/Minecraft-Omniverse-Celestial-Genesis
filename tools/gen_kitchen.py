#!/usr/bin/env python3
"""Generates World Kitchen + Vehicles content: Java catalog, lang, models, blockstates, loot tables,
recipes and ORIGINAL procedural pixel-art textures. Run: python3 tools/gen_kitchen.py"""
import json, os, math, random, hashlib
from PIL import Image
import kitchen_data as K

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
RES = os.path.join(ROOT, 'src/main/resources')
NS = 'zmf_omniverse'
A = f'{RES}/assets/{NS}'
D = f'{RES}/data/{NS}'

def w(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(obj, f, indent=2, ensure_ascii=False); f.write('\n')

def rid(x):
    return 'minecraft:' + x[3:] if x.startswith('mc:') else f'{NS}:{x}'

def parse(ing):
    i, _, c = ing.partition('*')
    return rid(i), int(c or 1)

def rng(seed):
    return random.Random(int(hashlib.md5(seed.encode()).hexdigest()[:8], 16))

def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + (255,)

def mix(a, b, t):
    return tuple(int(a[i] * (1 - t) + b[i] * t) for i in range(3)) + (255,)

# ------------------------------------------------------------------ textures
def canvas():
    return Image.new('RGBA', (16, 16), (0, 0, 0, 0))

def disc(p, cx, cy, r, col, rx=None):
    rx = rx or r
    for y in range(16):
        for x in range(16):
            if ((x + .5 - cx) / rx) ** 2 + ((y + .5 - cy) / r) ** 2 <= 1: p[x, y] = col

def rect(p, x0, y0, x1, y1, col):
    for y in range(max(0, y0), min(16, y1)):
        for x in range(max(0, x0), min(16, x1)): p[x, y] = col

def outline(img):
    p = img.load(); out = img.copy(); q = out.load()
    for y in range(16):
        for x in range(16):
            if p[x, y][3] == 0:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    xx, yy = x + dx, y + dy
                    if 0 <= xx < 16 and 0 <= yy < 16 and p[xx, yy][3] and p[xx, yy] != (0, 0, 0, 0):
                        q[x, y] = shade(p[xx, yy], 0.35); break
    return out

def speckle(p, r, base, k=0.15, n=12, area=None):
    for _ in range(n):
        x, y = r.randrange(16), r.randrange(16)
        if p[x, y][3] and (area is None or area(x, y)):
            p[x, y] = shade(p[x, y], 1 + k * (1 if r.random() < .5 else -1))

def tex_item(shape, col, seed):
    r = rng(seed); col = tuple(col) + (255,); img = canvas(); p = img.load()
    plate, bowl = (235, 235, 240, 255), (200, 160, 110, 255)
    if shape in ('bowl', 'pot', 'ramekin'):
        rimc = (90, 90, 100, 255) if shape == 'pot' else (bowl if shape == 'bowl' else (240, 240, 245, 255))
        disc(p, 8, 9, 6, rimc, 7); disc(p, 8, 8, 4, col, 6)
        rect(p, 3, 9, 13, 13, shade(rimc, .85)); speckle(p, r, col, .2, 14, lambda x, y: y < 10)
    elif shape in ('plate', 'pan', 'flat', 'pizza', 'waffle', 'stack'):
        disc(p, 8, 9, 6, plate if shape != 'pan' else (60, 60, 70, 255), 7.5)
        if shape == 'pizza':
            disc(p, 8, 9, 5, (220, 170, 90, 255), 6.5); disc(p, 8, 9, 4, col, 5.5)
            for _ in range(5): p[r.randrange(4, 12), r.randrange(6, 12)] = (250, 220, 120, 255)
        elif shape == 'waffle':
            rect(p, 4, 5, 12, 13, col)
            for i in range(4, 12, 2): rect(p, i, 5, i + 1, 13, shade(col, .75)); rect(p, 4, i + 1, 12, i + 2, shade(col, .75))
        elif shape == 'stack':
            for k in range(4): rect(p, 3, 11 - k * 2, 13, 13 - k * 2, shade(col, 1 - k * .05))
            rect(p, 5, 4, 11, 5, (240, 190, 60, 255))
        else:
            disc(p, 8, 9, 4, col, 5.5); speckle(p, r, col, .25, 18)
    elif shape in ('slab', 'cake', 'pie', 'tart'):
        rect(p, 2, 7, 14, 13, shade(col, .85)); rect(p, 2, 5, 14, 7, col if shape != 'pie' else (215, 160, 80, 255))
        if shape == 'cake': rect(p, 2, 9, 14, 10, (250, 245, 240, 255))
        if shape == 'tart': disc(p, 8, 7, 3, col, 5)
        speckle(p, r, col, .2, 10)
    elif shape in ('toast', 'bun', 'baguette', 'croissant', 'pretzel', 'cookie', 'macaron', 'truffle', 'balls', 'onigiri', 'dumplings', 'pastry'):
        if shape == 'baguette':
            for i in range(11): disc(p, 3 + i, 12 - i, 2, col)
            for i in range(2, 10, 3): p[4 + i, 10 - i] = shade(col, 1.25)
        elif shape == 'croissant':
            for a in range(0, 180, 12):
                x = 8 + 5 * math.cos(math.radians(a)); y = 10 - 4 * math.sin(math.radians(a)); disc(p, x, y, 2 - abs(a - 90) / 120, col)
        elif shape == 'pretzel':
            for a in range(0, 360, 15):
                for cx in (6, 10): p[int(cx + 3 * math.cos(math.radians(a))) % 16, int(8 + 3 * math.sin(math.radians(a)))] = col
            for _ in range(6): p[r.randrange(4, 13), r.randrange(5, 12)] = (250, 250, 250, 255)
        elif shape in ('balls', 'truffle', 'dumplings'):
            for (x, y) in ((5, 9), (11, 9), (8, 5)) if shape != 'truffle' else ((8, 8),):
                disc(p, x, y, 3 if shape != 'truffle' else 5, col)
            if shape == 'dumplings':
                for (x, y) in ((5, 9), (11, 9), (8, 5)): p[x, y - 2] = shade(col, .8)
        elif shape == 'onigiri':
            for y in range(3, 14):
                hw = (y - 2) * .6
                rect(p, int(8 - hw), y, int(8 + hw) + 1, y + 1, col)
            rect(p, 5, 10, 11, 14, (30, 50, 30, 255))
        elif shape == 'macaron':
            disc(p, 8, 6, 3, col, 5); rect(p, 3, 7, 13, 9, (250, 245, 235, 255)); disc(p, 8, 10, 3, col, 5)
        elif shape == 'cookie':
            disc(p, 8, 8, 6, col)
            for _ in range(6): p[r.randrange(4, 12), r.randrange(4, 12)] = (70, 40, 25, 255)
        else:
            disc(p, 8, 9, 5, col, 6); rect(p, 3, 9, 13, 12, shade(col, .85))
            if shape == 'toast': rect(p, 4, 6, 12, 9, (220, 60, 40, 255))
    elif shape in ('wrap', 'taco', 'burger', 'hotdog', 'sausage'):
        if shape == 'burger':
            disc(p, 8, 5, 4, (210, 150, 70, 255), 6); rect(p, 2, 7, 14, 8, (100, 200, 70, 255)); rect(p, 2, 8, 14, 9, (250, 200, 60, 255))
            rect(p, 2, 9, 14, 11, (110, 60, 35, 255)); rect(p, 3, 11, 13, 13, (210, 150, 70, 255))
        elif shape in ('hotdog', 'sausage'):
            for i in range(10): disc(p, 3 + i, 9, 2.5, (220, 170, 100, 255) if shape == 'hotdog' else col)
            for i in range(10): p[3 + i, 8] = col if shape == 'hotdog' else shade(col, 1.2)
        elif shape == 'taco':
            for y in range(6, 13):
                rect(p, 2 + (12 - y) // 2, y, 14 - (12 - y) // 2, y + 1, col)
            rect(p, 4, 5, 12, 7, (200, 70, 40, 255)); p[6, 5] = (100, 200, 70, 255); p[9, 5] = (100, 200, 70, 255)
        else:
            for i in range(9): disc(p, 4 + i, 11 - i * .7, 2.5, col)
            disc(p, 12, 5, 2, (200, 90, 50, 255))
    elif shape in ('skewer', 'sticks', 'ribs', 'wings', 'drumstick', 'steak', 'cob', 'sushi', 'cone'):
        if shape == 'skewer':
            for i in range(14): p[1 + i, 14 - i] = (180, 160, 120, 255)
            for k in range(4): disc(p, 4 + k * 3, 11 - k * 3, 1.6, col if k % 2 else shade(col, .8))
        elif shape == 'sticks':
            for k in range(3):
                for i in range(10): p[3 + k * 3 + (1 if i % 3 == 0 else 0), 3 + i] = col; p[4 + k * 3, 3 + i] = shade(col, .85)
        elif shape == 'ribs':
            rect(p, 2, 5, 14, 11, col)
            for x in range(3, 14, 3): rect(p, x, 4, x + 1, 12, (240, 230, 210, 255))
        elif shape in ('wings', 'drumstick'):
            disc(p, 7, 7, 4, col, 5); rect(p, 10, 10, 14, 12, (240, 230, 210, 255)); disc(p, 14, 11, 1.4, (240, 230, 210, 255))
            if shape == 'wings': disc(p, 5, 11, 3, shade(col, .9))
        elif shape == 'steak':
            disc(p, 8, 8, 5, col, 6.5); rect(p, 4, 6, 12, 7, shade(col, .7)); rect(p, 4, 9, 12, 10, shade(col, .7))
        elif shape == 'cob':
            for i in range(10): disc(p, 4 + i, 12 - i, 2.2, col)
            for i in range(0, 10, 2): p[4 + i, 12 - i] = shade(col, .8)
            rect(p, 12, 2, 15, 4, (100, 160, 60, 255))
        elif shape == 'sushi':
            for (x, y) in ((5, 7), (11, 7), (8, 11)):
                disc(p, x, y, 3, (30, 50, 30, 255)); disc(p, x, y, 2, (250, 250, 245, 255)); p[x, y] = col
        elif shape == 'cone':
            for y in range(8, 15): rect(p, 8 - (15 - y) // 2, y, 8 + (15 - y) // 2 + 1, y + 1, (210, 160, 90, 255))
            disc(p, 8, 6, 4, col)
    elif shape in ('jar', 'bottle'):
        if shape == 'jar':
            rect(p, 4, 4, 12, 14, (210, 230, 240, 200)); rect(p, 5, 6, 11, 13, col); rect(p, 4, 3, 12, 5, (120, 120, 130, 255))
        else:
            rect(p, 6, 2, 10, 5, (210, 230, 240, 200)); rect(p, 4, 5, 12, 14, (210, 230, 240, 200)); rect(p, 5, 7, 11, 13, col); rect(p, 6, 1, 10, 2, (150, 110, 70, 255))
    elif shape in ('sack', 'lump', 'noodle', 'block', 'wedge', 'beans', 'bar'):
        if shape == 'sack':
            disc(p, 8, 10, 5, (200, 180, 140, 255), 5); rect(p, 6, 3, 10, 6, (200, 180, 140, 255)); disc(p, 8, 9, 3, col, 4)
        elif shape == 'lump': disc(p, 8, 9, 5, col, 6); speckle(p, r, col, .1, 10)
        elif shape == 'noodle':
            for k in range(5):
                for x in range(3, 14): p[x, 5 + k * 2 + (1 if (x + k) % 4 < 2 else 0)] = col
        elif shape == 'block': rect(p, 3, 5, 13, 12, col); rect(p, 3, 5, 13, 6, shade(col, 1.1))
        elif shape == 'wedge':
            for y in range(4, 13): rect(p, 2, y, 2 + (y - 3) * 1.3 + 1 if False else int(2 + (y - 3) * 1.3), y + 1, col)
            for _ in range(3): p[r.randrange(3, 9), r.randrange(8, 12)] = shade(col, .7)
        elif shape == 'beans':
            for _ in range(7): disc(p, r.randrange(4, 12), r.randrange(4, 12), 1.6, col, 2.2)
        elif shape == 'bar':
            rect(p, 2, 4, 14, 12, col)
            for x in range(2, 14, 3): rect(p, x, 4, x + 1, 12, shade(col, .75))
    return outline(img)

def tex_drink(col, seed):
    col = tuple(col) + (255,); img = canvas(); p = img.load()
    glass = (220, 235, 245, 170)
    rect(p, 4, 2, 12, 15, glass)
    rect(p, 5, 5, 11, 14, col)
    rect(p, 5, 5, 11, 6, shade(col, 1.2))
    rect(p, 4, 14, 12, 15, (200, 215, 225, 220))
    rect(p, 9, 1, 10, 6, (240, 240, 240, 255))  # straw
    return outline(img)

def tex_produce(cid, col):
    r = rng(cid); col = tuple(col) + (255,); img = canvas(); p = img.load()
    leaf = (60, 150, 50, 255)
    if cid in ('rice', 'coffee', 'soybean', 'chickpea'):
        for _ in range(9): disc(p, r.randrange(4, 12), r.randrange(4, 12), 1.5, col, 1.1 if cid == 'rice' else 1.6)
    elif cid in ('tea', 'basil', 'mint', 'lettuce'):
        for k in range(3):
            a = math.radians(-30 + k * 50)
            for t in range(9): disc(p, 8 + math.cos(a) * t * .6, 13 - math.sin(a) * t * .9 - t * .3, 2 - t / 8, col)
    elif cid in ('grapes',):
        for (x, y) in ((6, 5), (10, 5), (8, 7), (5, 8), (11, 8), (7, 10), (9, 10), (8, 12)): disc(p, x, y, 1.8, col)
        rect(p, 8, 2, 9, 4, leaf)
    elif cid in ('corn', 'cucumber', 'banana', 'chili_pepper', 'vanilla', 'ginger'):
        for i in range(9):
            x = 4 + i; y = 12 - i + (int(2 * math.sin(i / 3)) if cid == 'banana' else 0)
            disc(p, x, y, 2.3 if cid not in ('chili_pepper', 'vanilla') else 1.5, col)
        if cid == 'corn':
            for i in range(0, 9, 2): p[4 + i, 12 - i] = shade(col, .8)
            rect(p, 12, 2, 15, 5, leaf)
        elif cid != 'ginger': rect(p, 12, 3, 14, 5, leaf)
    elif cid == 'pineapple':
        disc(p, 8, 10, 4.5, col, 3.8)
        for y in range(7, 14, 2):
            for x in range(5, 12, 2): p[x, y] = shade(col, .7)
        for k in range(-2, 3): rect(p, 8 + k, 1 + abs(k), 9 + k, 6, leaf)
    elif cid in ('garlic', 'onion'):
        disc(p, 8, 10, 5, col); rect(p, 7, 2, 9, 6, shade(col, .9) if cid == 'garlic' else leaf)
        for x in (6, 8, 10): rect(p, x, 7, x + 1, 13, shade(col, .85))
    elif cid == 'cabbage':
        disc(p, 8, 9, 6, col); disc(p, 8, 9, 3, shade(col, 1.15))
    elif cid == 'strawberry':
        for y in range(5, 14): rect(p, 8 - (14 - y) // 2, y, 8 + (14 - y) // 2 + 1, y + 1, col)
        for _ in range(6): p[r.randrange(5, 11), r.randrange(6, 11)] = (250, 230, 120, 255)
        rect(p, 5, 3, 11, 5, leaf)
    else:  # round fruit
        disc(p, 8, 9, 5.5, col); disc(p, 6, 7, 1.5, shade(col, 1.25)); rect(p, 8, 2, 9, 4, (90, 60, 30, 255)); rect(p, 9, 2, 12, 3, leaf)
        if cid == 'avocado': disc(p, 8, 10, 2.5, (230, 220, 120, 255))
    speckle(p, r, col, .12, 8)
    return outline(img)

def tex_seeds(cid, col):
    r = rng('s' + cid); img = canvas(); p = img.load(); col = tuple(col) + (255,)
    rect(p, 3, 3, 13, 14, (225, 205, 160, 255)); rect(p, 3, 3, 13, 5, (180, 150, 100, 255))
    disc(p, 8, 9, 3, col)
    for _ in range(4): p[r.randrange(4, 12), r.randrange(11, 13)] = (110, 80, 50, 255)
    return outline(img)

def tex_crop_stage(cid, col, stage):
    r = rng(f'c{cid}{stage}'); img = canvas(); p = img.load()
    h = [4, 8, 12, 14][stage]
    stem = (70, 150, 50, 255) if stage < 3 else (60, 140, 45, 255)
    for x in (3, 7, 11, 14):
        top = 16 - h + r.randrange(0, 2)
        for y in range(top, 16): p[x, y] = stem
        for y in range(top, 16, 3):
            if x + 1 < 16: p[x + 1, y] = shade(stem, 1.15)
            if x - 1 >= 0: p[x - 1, y + 1 if y + 1 < 16 else y] = shade(stem, .9)
    if stage == 3:
        c = tuple(col) + (255,)
        for x in (2, 6, 10, 13):
            y = 16 - h + 2 + r.randrange(0, 4)
            disc(p, x + .5, y + .5, 1.6, c)
    return img

def tex_flat(col, seed, kind='metal'):
    r = rng(seed); img = Image.new('RGBA', (16, 16), tuple(col) + (255,)); p = img.load()
    for y in range(16):
        for x in range(16):
            k = 1 + (r.random() - .5) * (.08 if kind == 'metal' else .18)
            p[x, y] = shade(p[x, y], k)
    return img

# ------------------------------------------------------------------ models
APPLIANCE_COLORS = {
    'cutting_board': ((170, 120, 70), (140, 95, 55)), 'blender': ((200, 210, 220), (60, 60, 70)),
    'stove': ((220, 220, 225), (40, 40, 45)), 'oven': ((60, 60, 66), (180, 180, 190)),
    'juicer': ((250, 160, 40), (230, 230, 230)), 'coffee_machine': ((50, 50, 55), (190, 190, 200)),
    'tea_kettle': ((200, 60, 50), (230, 230, 230)), 'stand_mixer': ((210, 40, 60), (220, 220, 230)),
    'grill': ((40, 40, 45), (120, 120, 125)), 'deep_fryer': ((180, 180, 190), (230, 190, 80)),
}

def box(fr, to, tex='#a', uvs=None):
    faces = {}
    for f in ('north', 'south', 'east', 'west', 'up', 'down'):
        faces[f] = {'texture': tex}
    return {'from': fr, 'to': to, 'faces': faces}

APPLIANCE_SHAPES = {
    'cutting_board': [box([1, 0, 3], [15, 1.5, 13], '#a'), box([3, 1.5, 6], [9, 2.5, 9], '#b')],
    'blender': [box([4, 0, 4], [12, 4, 12], '#b'), box([5, 4, 5], [11, 13, 11], '#a'), box([5.5, 13, 5.5], [10.5, 14.5, 10.5], '#b')],
    'stove': [box([0, 0, 0], [16, 14, 16], '#a'), box([2, 14, 2], [7, 14.5, 7], '#b'), box([9, 14, 2], [14, 14.5, 7], '#b'), box([2, 14, 9], [7, 14.5, 14], '#b'), box([9, 14, 9], [14, 14.5, 14], '#b'), box([2, 4, 15.9], [14, 12, 16.2], '#b')],
    'oven': [box([0, 0, 0], [16, 16, 16], '#a'), box([2, 3, 15.9], [14, 11, 16.3], '#b'), box([3, 12.5, 15.9], [13, 13.5, 16.6], '#b')],
    'juicer': [box([4, 0, 4], [12, 6, 12], '#a'), box([5, 6, 5], [11, 9, 11], '#b'), box([7, 9, 7], [9, 11, 9], '#a')],
    'coffee_machine': [box([3, 0, 4], [13, 2, 13], '#a'), box([3, 2, 4], [13, 13, 8], '#a'), box([3, 13, 4], [13, 15, 13], '#a'), box([6, 2, 9], [10, 6, 12], '#b')],
    'tea_kettle': [box([4, 0, 4], [12, 7, 12], '#a'), box([6, 7, 6], [10, 9, 10], '#a'), box([12, 3, 7], [15, 5, 9], '#a'), box([6, 9, 7.5], [10, 11, 8.5], '#b')],
    'stand_mixer': [box([3, 0, 3], [13, 2, 13], '#a'), box([10, 2, 6], [13, 13, 10], '#a'), box([3, 10, 6], [13, 13, 10], '#a'), box([4, 2, 4], [10, 7, 12], '#b')],
    'grill': [box([1, 8, 1], [15, 11, 15], '#a'), box([2, 11, 2], [14, 11.5, 14], '#b'), box([2, 0, 2], [3, 8, 3], '#a'), box([13, 0, 2], [14, 8, 3], '#a'), box([2, 0, 13], [3, 8, 14], '#a'), box([13, 0, 13], [14, 8, 14], '#a')],
    'deep_fryer': [box([2, 0, 3], [14, 9, 13], '#a'), box([3, 9, 4], [13, 9.5, 12], '#b'), box([5, 9, 6], [11, 12, 10], '#a')],
}

# Vehicles: model elements in item-model space; patches are 4x4 colour cells on a 16x16 palette texture.
VEHICLES = {
    'sedan': {'name': 'Sedan', 'kind': 'CAR', 'palette': [(30, 80, 170), (20, 20, 22), (150, 200, 230), (230, 230, 230), (250, 240, 180), (200, 30, 30), (60, 60, 65), (240, 240, 240)], 'len': 4.7},
    'taxi': {'name': 'Taxi', 'kind': 'CAR', 'palette': [(250, 200, 20), (20, 20, 22), (150, 200, 230), (230, 230, 230), (250, 240, 180), (200, 30, 30), (60, 60, 65), (30, 30, 30)], 'len': 4.8},
    'suv': {'name': 'SUV', 'kind': 'CAR', 'palette': [(30, 32, 36), (20, 20, 22), (120, 160, 190), (200, 200, 205), (250, 240, 180), (200, 30, 30), (60, 60, 65), (90, 90, 95)], 'len': 4.9},
    'sports_car': {'name': 'Sports Car', 'kind': 'CAR', 'palette': [(210, 20, 25), (20, 20, 22), (60, 70, 80), (210, 210, 215), (250, 240, 180), (255, 60, 40), (40, 40, 45), (20, 20, 20)], 'len': 4.5},
    'airliner': {'name': 'Airliner', 'kind': 'PLANE', 'palette': [(240, 242, 245), (30, 60, 140), (40, 50, 60), (180, 185, 195), (200, 30, 40), (90, 95, 105), (250, 250, 250), (20, 20, 25)], 'len': 37.6},
    'private_jet': {'name': 'Private Jet', 'kind': 'PLANE', 'palette': [(245, 245, 248), (150, 120, 60), (40, 50, 60), (180, 185, 195), (40, 40, 45), (90, 95, 105), (250, 250, 250), (20, 20, 25)], 'len': 20.4},
}

def patch(k):
    return [(k % 4) * 4, (k // 4) * 4, (k % 4) * 4 + 4, (k // 4) * 4 + 4]

def vbox(fr, to, k, rot=None):
    faces = {f: {'texture': '#p', 'uv': patch(k)} for f in ('north', 'south', 'east', 'west', 'up', 'down')}
    e = {'from': [round(v, 2) for v in fr], 'to': [round(v, 2) for v in to], 'faces': faces}
    if rot: e['rotation'] = rot
    return e

def car_elements(kind):
    # front = +Z (south). Model spans z -15..31, x 0..16 centred at 8.
    E = []
    h = 1.0 if kind != 'suv' else 1.25
    E.append(vbox([0.5, 2, -14], [15.5, 2 + 5 * h, 30], 0))              # lower body
    E.append(vbox([1, 2 + 5 * h, -6 if kind != 'sports_car' else -2], [15, 2 + 10 * h if kind != 'sports_car' else 2 + 8, 19], 0))  # cabin
    E.append(vbox([1.6, 2 + 5.4 * h, 19], [14.4, 2 + 9.4 * h if kind != 'sports_car' else 9.6, 19.4], 2))    # windscreen
    E.append(vbox([1.6, 2 + 5.4 * h, -6.4 if kind != 'sports_car' else -2.4], [14.4, 2 + 9.4 * h if kind != 'sports_car' else 9.6, -6], 2))  # rear window
    E.append(vbox([0.9, 2 + 5.6 * h, -4], [1.1, 2 + 9.4 * h if kind != 'sports_car' else 9.4, 17], 2))       # side windows
    E.append(vbox([14.9, 2 + 5.6 * h, -4], [15.1, 2 + 9.4 * h if kind != 'sports_car' else 9.4, 17], 2))
    for x in (0, 13.5):
        for z in (-9, 23):
            E.append(vbox([x - 0.5, 0, z - 3], [x + 3, 4.5, z + 3], 1))       # wheels
            E.append(vbox([x + (0 if x else 2.6), 1.2, z - 1.2], [x + (0.2 if x == 0 else 3.1), 3.3, z + 1.2], 3))  # hubs
    E.append(vbox([2, 4, 30], [5, 5.5, 30.3], 4)); E.append(vbox([11, 4, 30], [14, 5.5, 30.3], 4))      # headlights
    E.append(vbox([2, 4.5, -14.3], [5, 5.5, -14], 5)); E.append(vbox([11, 4.5, -14.3], [14, 5.5, -14], 5))  # tail lights
    E.append(vbox([0.3, 1.5, 29.5], [15.7, 3, 31], 6)); E.append(vbox([0.3, 1.5, -15], [15.7, 3, -13.5], 6))  # bumpers
    if kind == 'taxi':
        E.append(vbox([5, 12, 4], [11, 13.6, 8], 7))  # roof sign
    return E

def plane_elements(kind):
    # Fuselage along Z (front +Z), centred x=8. Spans z -15..31.
    E = []
    jet = kind == 'private_jet'
    w = 3.2 if not jet else 2.6
    E.append(vbox([8 - w, 6, -12], [8 + w, 6 + 2 * w, 27], 0))                    # fuselage
    E.append(vbox([8 - w * .8, 6.6, 27], [8 + w * .8, 6 + 2 * w * .85, 30], 0))   # nose
    E.append(vbox([8 - w * .5, 7.5, 30], [8 + w * .5, 6 + 2 * w * .65, 31], 0))
    E.append(vbox([8 - w * .7, 9 + w * .7, 27.2], [8 + w * .7, 10 + w * .9, 29.5], 2))  # cockpit windows
    E.append(vbox([8 - w * .9, 6.8, -15], [8 + w * .9, 6 + 2 * w * .9, -12], 0))    # tail cone
    E.append(vbox([8 - w - .05, 6 + w * 1.25, -9], [8 + w + .05, 6 + w * 1.45, 25], 2))  # window strip
    E.append(vbox([8 - w - .06, 6 + w * .55, -12], [8 + w + .06, 6 + w * .85, 27], 1))  # livery stripe
    span = 22 if not jet else 14
    E.append(vbox([8 - span, 7, 2], [8 + span, 8, 12], 3))                         # wings
    E.append(vbox([8 - span, 7.4, 2], [8 - span + 1, 11, 5], 1)); E.append(vbox([8 + span - 1, 7.4, 2], [8 + span, 11, 5], 1))  # winglets
    if not jet:
        for x in (-11, 11):
            E.append(vbox([8 + x - 2, 3, 6], [8 + x + 2, 7, 15], 5))               # engines under wings
            E.append(vbox([8 + x - 1.5, 3.5, 15], [8 + x + 1.5, 6.5, 15.2], 7))
    else:
        for x in (-w - 2.2, w + .2):
            E.append(vbox([8 + x, 9, -10], [8 + x + 2, 11.5, -3], 5))               # rear-mounted engines
    E.append(vbox([7.5, 6 + 2 * w, -15], [8.5, 6 + 2 * w + (10 if not jet else 8), -8], 1))  # vertical tail
    E.append(vbox([8 - 8, 7 + 2 * w * (0.4 if not jet else 1.05), -15], [8 + 8, 8 + 2 * w * (0.4 if not jet else 1.05), -10], 3))  # stabiliser
    E.append(vbox([7, 0, 22], [9, 6, 24], 7)); E.append(vbox([3, 0, 4], [5, 6.5, 7], 7)); E.append(vbox([11, 0, 4], [13, 6.5, 7], 7))  # gear
    return E

# ------------------------------------------------------------------ generate
def main():
    lang = json.load(open(f'{A}/lang/en_us.json'))
    crop_ids = [c[0] for c in K.CROPS]

    # crops
    for cid, name, col, nut in K.CROPS:
        lang[f'item.{NS}.{cid}'] = name
        lang[f'item.{NS}.{cid}_seeds'] = f'{name} Seeds' if not name.endswith('s') or cid in ('grapes',) else f'{name[:-1] if cid in ("soybean","chickpea") else name} Seeds'
        lang[f'block.{NS}.{cid}_crop'] = f'{name} Crop'
        tex_produce(cid, col).save(f'{A}/textures/item/{cid}.png') if os.makedirs(f'{A}/textures/item', exist_ok=True) is None else None
        tex_seeds(cid, col).save(f'{A}/textures/item/{cid}_seeds.png')
        os.makedirs(f'{A}/textures/block', exist_ok=True)
        for s in range(4):
            tex_crop_stage(cid, col, s).save(f'{A}/textures/block/{cid}_stage{s}.png')
            w(f'{A}/models/block/{cid}_stage{s}.json', {'parent': 'minecraft:block/crop', 'textures': {'crop': f'{NS}:block/{cid}_stage{s}'}})
        stage_of = [0, 0, 1, 1, 2, 2, 2, 3]
        w(f'{A}/blockstates/{cid}_crop.json', {'variants': {f'age={a}': {'model': f'{NS}:block/{cid}_stage{stage_of[a]}'} for a in range(8)}})
        for it in (cid, f'{cid}_seeds'):
            w(f'{A}/items/{it}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{it}'}})
            w(f'{A}/models/item/{it}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{it}'}})
        mature = {'type': 'minecraft:match_block', 'blocks': f'{NS}:{cid}_crop', 'state': {'age': '7'}}
        w(f'{D}/loot_table/blocks/{cid}_crop.json', {'type': 'minecraft:block', 'pools': [
            {'rolls': 1, 'entries': [{'type': 'minecraft:alternatives', 'children': [
                {'type': 'minecraft:item', 'name': f'{NS}:{cid}', 'condition': mature,
                 'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 2, 'max': 4}}]},
                {'type': 'minecraft:item', 'name': f'{NS}:{cid}_seeds'}]}]},
            {'rolls': 1, 'condition': mature, 'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{cid}_seeds',
                'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 0, 'max': 2}}]}]}],
            'random_sequence': f'{NS}:blocks/{cid}_crop'})
        w(f'{D}/recipe/{cid}_seeds_from_produce.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc',
            'ingredients': [f'{NS}:{cid}'], 'result': {'id': f'{NS}:{cid}_seeds', 'count': 2}})

    for iid, name, col, shape in K.INTERMEDIATES:
        lang[f'item.{NS}.{iid}'] = name
        tex_item(shape, col, iid).save(f'{A}/textures/item/{iid}.png')
    for fid, name, country, app, ings, nut, sat, shape, col in K.FOODS:
        lang[f'item.{NS}.{fid}'] = name
        tex_item(shape, col, fid).save(f'{A}/textures/item/{fid}.png')
    for did, name, country, app, ings, nut, sat, col in K.DRINKS:
        lang[f'item.{NS}.{did}'] = name
        tex_drink(col, did).save(f'{A}/textures/item/{did}.png')
    for it in [i[0] for i in K.INTERMEDIATES] + [f[0] for f in K.FOODS] + [d[0] for d in K.DRINKS]:
        w(f'{A}/items/{it}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{it}'}})
        w(f'{A}/models/item/{it}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{it}'}})

    # appliances
    for aid, name in K.APPLIANCES:
        lang[f'block.{NS}.{aid}'] = name
        c1, c2 = APPLIANCE_COLORS[aid]
        tex_flat(c1, aid + 'a').save(f'{A}/textures/block/{aid}_a.png')
        tex_flat(c2, aid + 'b').save(f'{A}/textures/block/{aid}_b.png')
        w(f'{A}/models/block/{aid}.json', {'textures': {'a': f'{NS}:block/{aid}_a', 'b': f'{NS}:block/{aid}_b', 'particle': f'{NS}:block/{aid}_a'},
                                         'elements': APPLIANCE_SHAPES[aid]})
        w(f'{A}/blockstates/{aid}.json', {'variants': {'': {'model': f'{NS}:block/{aid}'}}})
        w(f'{A}/items/{aid}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:block/{aid}'}})
        w(f'{D}/loot_table/blocks/{aid}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{aid}'}],
            'conditions': [{'condition': 'minecraft:survives_explosion'}]}], 'random_sequence': f'{NS}:blocks/{aid}'})
    APPLIANCE_RECIPES = {
        'cutting_board': (['PP'], {'P': 'minecraft:oak_planks'}),
        'blender': (['G', 'I', 'R'], {'G': 'minecraft:glass', 'I': 'minecraft:iron_ingot', 'R': 'minecraft:redstone'}),
        'stove': (['III', 'IFI', 'III'], {'I': 'minecraft:iron_ingot', 'F': 'minecraft:furnace'}),
        'oven': (['SSS', 'SFS', 'SGS'], {'S': 'minecraft:smooth_stone', 'F': 'minecraft:furnace', 'G': 'minecraft:glass'}),
        'juicer': (['I', 'O', 'R'], {'I': 'minecraft:iron_ingot', 'O': 'minecraft:orange_dye', 'R': 'minecraft:redstone'}),
        'coffee_machine': (['III', 'GBR'], {'I': 'minecraft:iron_ingot', 'G': 'minecraft:glass', 'B': 'minecraft:bucket', 'R': 'minecraft:redstone'}),
        'tea_kettle': (['I I', 'IBI'], {'I': 'minecraft:iron_ingot', 'B': 'minecraft:bucket'}),
        'stand_mixer': (['II', 'RB'], {'I': 'minecraft:iron_ingot', 'R': 'minecraft:redstone', 'B': 'minecraft:bowl'}),
        'grill': (['B', 'C', 'I'], {'B': 'minecraft:iron_bars', 'C': 'minecraft:campfire', 'I': 'minecraft:iron_ingot'}),
        'deep_fryer': (['I I', 'IFI'], {'I': 'minecraft:iron_ingot', 'F': 'minecraft:furnace'}),
    }
    for aid, (pat, key) in APPLIANCE_RECIPES.items():
        w(f'{D}/recipe/{aid}.json', {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': pat, 'key': key, 'result': {'id': f'{NS}:{aid}'}})

    # seed pouch
    lang[f'item.{NS}.world_seed_pouch'] = 'World Seed Pouch'
    tex_seeds('pouch', (200, 160, 60)).save(f'{A}/textures/item/world_seed_pouch.png')
    for it in ['world_seed_pouch']:
        w(f'{A}/items/{it}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{it}'}})
        w(f'{A}/models/item/{it}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{it}'}})
    w(f'{D}/recipe/world_seed_pouch.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc',
        'ingredients': ['minecraft:wheat_seeds', 'minecraft:wheat_seeds', 'minecraft:bone_meal', 'minecraft:leather'], 'result': {'id': f'{NS}:world_seed_pouch'}})

    # vehicles
    for vid, v in VEHICLES.items():
        pal = Image.new('RGBA', (16, 16), (255, 255, 255, 255)); pp = pal.load()
        for k, c in enumerate(v['palette']):
            for y in range(4):
                for x in range(4):
                    r = rng(f'{vid}{k}{x}{y}')
                    pp[(k % 4) * 4 + x, (k // 4) * 4 + y] = shade(c, 1 + (r.random() - .5) * .06)
        os.makedirs(f'{A}/textures/vehicle', exist_ok=True)
        pal.save(f'{A}/textures/vehicle/{vid}.png')
        els = car_elements(vid) if v['kind'] == 'CAR' else plane_elements(vid)
        w(f'{A}/models/vehicle/{vid}.json', {'textures': {'p': f'{NS}:vehicle/{vid}', 'particle': f'{NS}:vehicle/{vid}'}, 'elements': els,
            'display': {'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]}}})
        w(f'{A}/items/{vid}_model.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:vehicle/{vid}'}})
        lang[f'item.{NS}.{vid}_model'] = v['name'] + ' (model)'
        key = f'{vid}_keys'
        lang[f'item.{NS}.{key}'] = f"{v['name']} Keys" if v['kind'] == 'CAR' else f"{v['name']} Pilot Key"
        kt = canvas(); kp = kt.load(); c = tuple(v['palette'][0]) + (255,)
        disc(kp, 5, 6, 3.5, c); disc(kp, 5, 6, 1.4, (0, 0, 0, 0))
        for i in range(7): kp[7 + i, 7 + i // 2] = (200, 200, 210, 255); kp[7 + i, 8 + i // 2] = (170, 170, 180, 255)
        kp[12, 10] = kp[13, 11] = (170, 170, 180, 255)
        outline(kt).save(f'{A}/textures/item/{key}.png')
        w(f'{A}/items/{key}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{key}'}})
        w(f'{A}/models/item/{key}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{key}'}})
    VEHICLE_RECIPES = {
        'sedan_keys': ['minecraft:iron_ingot', 'minecraft:iron_ingot', 'minecraft:blue_dye', 'minecraft:redstone'],
        'taxi_keys': ['minecraft:iron_ingot', 'minecraft:iron_ingot', 'minecraft:yellow_dye', 'minecraft:redstone'],
        'suv_keys': ['minecraft:iron_ingot', 'minecraft:iron_ingot', 'minecraft:black_dye', 'minecraft:redstone'],
        'sports_car_keys': ['minecraft:iron_ingot', 'minecraft:gold_ingot', 'minecraft:red_dye', 'minecraft:redstone'],
        'private_jet_keys': ['minecraft:iron_block', 'minecraft:elytra', 'minecraft:redstone_block'],
        'airliner_keys': ['minecraft:iron_block', 'minecraft:iron_block', 'minecraft:elytra', 'minecraft:redstone_block'],
    }
    for k, ings in VEHICLE_RECIPES.items():
        w(f'{D}/recipe/{k}.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc', 'ingredients': ings, 'result': {'id': f'{NS}:{k}'}})
    lang['itemGroup.zmf_omniverse.kitchen'] = 'ZMF World Kitchen'
    lang['itemGroup.zmf_omniverse.vehicles'] = 'ZMF Vehicles'
    w(f'{A}/lang/en_us.json', lang)

    # ------------------------------------------------------------- Java catalog
    def jstr(s): return '"' + s.replace('\\', '\\\\').replace('"', '\\"') + '"'
    def jing(lst): return 'List.of(' + ', '.join(f'new Ing({jstr(parse(i)[0])}, {parse(i)[1]})' for i in lst) + ')'
    out = ['package com.zmftech.omniverse.core.food;', '', 'import java.util.List;', '',
           '/** GENERATED by tools/gen_kitchen.py from tools/kitchen_data.py — do not edit by hand. */',
           'public final class KitchenCatalog {', '\tprivate KitchenCatalog() {', '\t}', '',
           '\tpublic record Ing(String id, int count) {', '\t}', '',
           '\tpublic record Crop(String id, String name, int nutrition) {', '\t}', '',
           '\t/** kind: PREP (ingredient), FOOD, DRINK. */',
           '\tpublic record Recipe(String output, int count, String appliance, List<Ing> ingredients, String kind, String name, String country, int nutrition, float saturation) {', '\t}', '',
           '\tpublic static final List<String> APPLIANCES = List.of(' + ', '.join(jstr(a[0]) for a in K.APPLIANCES) + ');',
           '\tpublic static final List<String> INTERMEDIATES = List.of(' + ', '.join(jstr(i[0]) for i in K.INTERMEDIATES) + ');',
           '\tpublic static final List<Crop> CROPS = List.of(']
    out.append(',\n'.join(f'\t\t\tnew Crop({jstr(c[0])}, {jstr(c[1])}, {c[3]})' for c in K.CROPS) + ');')
    out.append('\tpublic static final List<Recipe> RECIPES = List.of(')
    rows = []
    names = {i[0]: i[1] for i in K.INTERMEDIATES}
    for o, n, app, ings in K.PREP:
        rows.append(f'\t\t\tnew Recipe({jstr(rid(o))}, {n}, {jstr(app)}, {jing(ings)}, "PREP", {jstr(names[o])}, "", 0, 0f)')
    for fid, name, country, app, ings, nut, sat, shape, col in K.FOODS:
        rows.append(f'\t\t\tnew Recipe({jstr(rid(fid))}, 1, {jstr(app)}, {jing(ings)}, "FOOD", {jstr(name)}, {jstr(country)}, {nut}, {sat}f)')
    for did, name, country, app, ings, nut, sat, col in K.DRINKS:
        rows.append(f'\t\t\tnew Recipe({jstr(rid(did))}, 1, {jstr(app)}, {jing(ings)}, "DRINK", {jstr(name)}, {jstr(country)}, {nut}, {sat}f)')
    out.append(',\n'.join(rows) + ');')
    out.append('}')
    jp = f'{ROOT}/src/main/java/com/zmftech/omniverse/core/food/KitchenCatalog.java'
    os.makedirs(os.path.dirname(jp), exist_ok=True)
    open(jp, 'w').write('\n'.join(out) + '\n')

    # vehicle catalog (Java)
    vout = ['package com.zmftech.omniverse.core.vehicle;', '', 'import java.util.List;', '',
            '/** GENERATED by tools/gen_kitchen.py — vehicle models live in assets/zmf_omniverse/models/vehicle. */',
            'public final class VehicleCatalog {', '\tprivate VehicleCatalog() {', '\t}', '',
            '\tpublic enum Kind { CAR, PLANE }', '',
            '\t/** realLength in metres; modelLength = 46 model units (2.875 blocks) for every model. */',
            '\tpublic record Vehicle(String id, String name, Kind kind, double realLength) {',
            '\t\tpublic float modelScale() {', '\t\t\treturn (float) (realLength / (46.0 / 16.0));', '\t\t}', '\t}', '',
            '\tpublic static final List<Vehicle> ALL = List.of(']
    vout.append(',\n'.join(f'\t\t\tnew Vehicle({jstr(k)}, {jstr(v["name"])}, Kind.{v["kind"]}, {v["len"]})' for k, v in VEHICLES.items()) + ');')
    vout += ['', '\tpublic static Vehicle byId(String id) {', '\t\tfor (Vehicle v : ALL) if (v.id().equals(id)) return v;', '\t\treturn null;', '\t}', '}']
    vp = f'{ROOT}/src/main/java/com/zmftech/omniverse/core/vehicle/VehicleCatalog.java'
    os.makedirs(os.path.dirname(vp), exist_ok=True)
    open(vp, 'w').write('\n'.join(vout) + '\n')
    print('crops', len(K.CROPS), 'foods', len(K.FOODS), 'drinks', len(K.DRINKS), 'appliances', len(K.APPLIANCES), 'vehicles', len(VEHICLES))

if __name__ == '__main__':
    main()
