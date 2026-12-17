#!/usr/bin/env python3
"""Icons + lang for V0.1.1 items (original pixel art)."""
import json, os, math
from PIL import Image
A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/assets/zmf_omniverse'); NS = 'zmf_omniverse'
def mk(name, title, draw):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); p = img.load(); draw(p)
    img.save(f'{A}/textures/item/{name}.png')
    json.dump({'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}}, open(f'{A}/items/{name}.json', 'w'), indent=2)
    json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{name}'}}, open(f'{A}/models/item/{name}.json', 'w'), indent=2)
    return name, title
def disc(p, cx, cy, r, c):
    for y in range(16):
        for x in range(16):
            if (x + .5 - cx) ** 2 + (y + .5 - cy) ** 2 <= r * r: p[x, y] = c
def crystal(p):
    for y in range(2, 15):
        w = 5 - abs(y - 8) * .7
        for x in range(16):
            if abs(x - 7.5) <= w: p[x, y] = (120 + y * 6, 200, 255, 255) if x < 8 else (80, 150, 230, 255)
    disc(p, 8, 7, 1.5, (255, 255, 255, 255))
def population(p):
    for i, (cx, c) in enumerate(((4, (230, 180, 140, 255)), (8, (170, 120, 90, 255)), (12, (110, 80, 60, 255)))):
        disc(p, cx, 6, 2, c)
        for y in range(9, 15):
            for x in range(cx - 2, cx + 3): p[x, y] = (60 + i * 50, 90, 160, 255)
def comm(p):
    for y in range(2, 15):
        for x in range(5, 11): p[x, y] = (40, 40, 48, 255)
    for y in range(4, 9):
        for x in range(6, 10): p[x, y] = (120, 220, 255, 255)
    for x in range(6, 10): p[x, 11] = (200, 200, 210, 255)
    p[10, 1] = p[10, 2] = (200, 200, 210, 255)
def idview(p):
    for y in range(3, 13):
        for x in range(2, 14): p[x, y] = (235, 230, 215, 255)
    disc(p, 5.5, 7, 2, (170, 120, 90, 255))
    for y in (6, 8, 10):
        for x in range(8, 13): p[x, y] = (90, 90, 110, 255)
def aimgr(p):
    for y in range(3, 13):
        for x in range(3, 13): p[x, y] = (50, 60, 70, 255)
    for x in range(4, 12, 2):
        p[x, 2] = p[x, 13] = (210, 170, 60, 255)
    for y in range(4, 12, 2):
        p[2, y] = p[13, y] = (210, 170, 60, 255)
    disc(p, 8, 8, 2.5, (120, 255, 170, 255))
def skin(p):
    for y in range(2, 14):
        for x in range(2, 14): p[x, y] = (80 + x * 8, 150 + y * 4, 90, 255) if y > 8 else (120, 180, 240, 255)
    disc(p, 11, 5, 1.6, (255, 230, 120, 255))
items = [mk('human_creation_crystal', 'Human Creation Crystal', crystal), mk('population_controller', 'Population Controller', population),
         mk('communication_device', 'Communication Device', comm), mk('human_identity_viewer', 'Human Identity Viewer', idview),
         mk('local_ai_manager', 'Local AI Manager', aimgr), mk('realityskin_controller', 'RealitySkin Controller', skin)]
lp = f'{A}/lang/en_us.json'; lang = json.load(open(lp))
for n, t in items: lang[f'item.{NS}.{n}'] = t
lang['itemGroup.zmf_omniverse.humans'] = 'ZMF Living Earth'
json.dump(lang, open(lp, 'w'), indent=2, ensure_ascii=False)
print(len(items))
