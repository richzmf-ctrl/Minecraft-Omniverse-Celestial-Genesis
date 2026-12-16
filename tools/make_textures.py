#!/usr/bin/env python3
"""Original pixel-art textures for ZMF Omniverse items and the mod icon (no third-party art)."""
import os, math
from PIL import Image
R = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/zmf_omniverse')
os.makedirs(R + '/textures/item', exist_ok=True)

def save(img, path): img.save(os.path.join(R, path))

# Earth Atlas: leather book with a real-ish globe emblem
a = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); p = a.load()
for y in range(2, 15):
    for x in range(3, 14):
        p[x, y] = (110, 62, 30, 255) if x > 3 else (70, 38, 18, 255)
for y in range(2, 15): p[13, y] = (232, 222, 196, 255)
for y in range(4, 12):
    for x in range(5, 13):
        dx, dy = x - 8.5, y - 7.5
        if dx * dx + dy * dy <= 12:
            land = (x + y) % 5 in (0, 1) or (x == 7 and y in (5, 6)) or (x == 10 and y in (8, 9))
            p[x, y] = (70, 160, 70, 255) if land else (40, 100, 200, 255)
save(a, 'textures/item/earth_atlas.png')

# Celestial Speed Controller: dark armoured orb with six glowing eyes
c = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); p = c.load()
for y in range(16):
    for x in range(16):
        dx, dy = x - 7.5, y - 7.5; d = math.hypot(dx, dy)
        if d <= 7: p[x, y] = (30 + int(20 * (1 - d / 7)), 30 + int(20 * (1 - d / 7)), 48 + int(24 * (1 - d / 7)), 255)
        elif d <= 7.6: p[x, y] = (90, 90, 120, 255)
for ex in (5, 10):
    for ey in (4, 7, 10): p[ex, ey] = (255, 140, 40, 255); p[ex + (1 if ex == 10 else -1), ey] = (255, 90, 20, 200)
p[7, 12] = p[8, 12] = (255, 110, 30, 255)
save(c, 'textures/item/celestial_controller.png')

# Geographic Data Manager: data crystal with contour map
d = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); p = d.load()
for y in range(1, 15):
    w = 7 - abs(y - 7.5) * 0.9
    for x in range(16):
        if abs(x - 7.5) <= w:
            p[x, y] = (30, 120, 90, 255) if (x + 2 * y) % 6 else (120, 240, 170, 255)
for y in range(1, 15):
    for x in range(16):
        if p[x, y][3] and (abs(x - 7.5) > 7 - abs(y - 7.5) * 0.9 - 1): p[x, y] = (200, 255, 230, 255)
save(d, 'textures/item/geographic_data_manager.png')

# Mod icon 128x128
I = Image.new('RGBA', (128, 128), (5, 6, 16, 255)); p = I.load()
import random; random.seed(7)
for _ in range(140): p[random.randrange(128), random.randrange(128)] = (220, 225, 255, 255)
for y in range(128):
    for x in range(128):
        dx, dy = (x - 64) / 34, (y - 86) / 34
        if dx * dx + dy * dy <= 1:
            land = math.sin(x * 0.21) + math.cos(y * 0.17 + x * 0.05) > 0.6
            k = max(0.25, 0.8 - dx * 0.5 - dy * 0.3)
            col = (60, 150, 70) if land else (30, 90, 190)
            p[x, y] = tuple(min(255, int(v * k)) for v in col) + (255,)
for y in range(6, 50):
    half = 10 if y < 30 else 10 + (y - 30)
    for x in range(64 - half, 64 + half):
        if 0 <= x < 128: p[x, y] = (24, 24, 36, 255)
for ex in (57, 71):
    for ey in (14, 22, 30):
        for oy in (0, 1):
            for ox in (-2, -1, 0, 1, 2): p[ex + ox, ey + oy] = (255, 130, 40, 255)
I.save(os.path.join(R, 'icon.png'))
print('textures written')
