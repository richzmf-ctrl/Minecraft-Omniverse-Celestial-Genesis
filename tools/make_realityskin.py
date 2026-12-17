#!/usr/bin/env python3
"""RealitySkin V1 texture packs: ORIGINAL, procedurally generated, seamlessly tiling higher-resolution textures
(64 px 'Low', 128 px 'High') for the most common Earth blocks. numpy FFT-filtered noise, no third-party art."""
import numpy as np, os, json
from PIL import Image
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src/main/resources/resourcepacks')

def noise(n, scale, seed):
    """Tileable band-limited noise; 'scale' = feature size in pixels at this resolution (relative to n)."""
    rng = np.random.default_rng(seed)
    w = rng.standard_normal((n, n))
    fy = np.fft.fftfreq(n)[:, None]; fx = np.fft.fftfreq(n)[None, :]
    size = max(0.6, n / max(scale, 1e-6) / 64.0 * n / 16)  # feature size in px
    sigma = 1.0 / (2.5 * size)
    f = np.exp(-(fx ** 2 + fy ** 2) / (2 * sigma ** 2))
    r = np.real(np.fft.ifft2(np.fft.fft2(w) * f))
    return (r - r.min()) / (r.max() - r.min() + 1e-9)

def fbm(n, seed, octaves=((1.5, .5), (5, .3), (14, .2))):
    return sum(noise(n, n / s, seed + i) * wgt for i, (s, wgt) in enumerate(octaves)) / sum(w for _, w in octaves)

def rgb(base, var, field, contrast=1.0):
    b = np.array(base, float)[None, None, :]
    v = np.array(var, float)[None, None, :]
    img = b + (field[..., None] - .5) * 2 * v * contrast
    return np.clip(img, 0, 255).astype(np.uint8)

def save(img, pack, name):
    p = f'{ROOT}/{pack}/assets/minecraft/textures/block/{name}.png'
    os.makedirs(os.path.dirname(p), exist_ok=True)
    Image.fromarray(img).save(p)

def bricks(n, seed, base, mortar):
    f = fbm(n, seed); img = rgb(base, (30, 18, 14), f)
    bh = n // 4; bw = n // 2
    for row in range(4):
        y0 = row * bh
        img[y0:y0 + max(1, n // 32), :] = mortar
        off = (bw // 2) * (row % 2)
        for x in range(off, n + bw, bw):
            img[y0:y0 + bh, (x % n):(x % n) + max(1, n // 32)] = mortar
        rng = np.random.default_rng(seed + row)
        for x in range(off - bw, n, bw):
            k = rng.uniform(.85, 1.15)
            sl = slice(max(0, x + 1), min(n, x + bw))
            img[y0 + 1:y0 + bh, sl] = np.clip(img[y0 + 1:y0 + bh, sl] * k, 0, 255)
    return img

def make(pack, n):
    g = fbm(n, 1, ((2, .2), (8, .3), (30, .5)))  # grass top: fine blades, grayscale (biome tinted)
    blades = np.clip(g * 1.3 - .15, 0, 1)
    gray = (110 + blades * 120).astype(np.uint8)
    save(np.stack([gray] * 3, -1), pack, 'grass_block_top')
    d = fbm(n, 2); dirt = rgb((118, 86, 58), (34, 26, 20), d)
    peb = noise(n, n / 30, 9) > .78; dirt[peb] = (dirt[peb] * .7).astype(np.uint8)
    save(dirt, pack, 'dirt')
    side = dirt.copy(); save(side, pack, 'grass_block_side')
    ov = np.zeros((n, n, 4), np.uint8)
    edge = (n * (.22 + .12 * noise(n, n / 10, 4)[0])).astype(int)
    for x in range(n):
        ov[:edge[x], x, :3] = (140 + 90 * g[:edge[x], x])[:, None].astype(np.uint8)
        ov[:edge[x], x, 3] = 255
    save(ov, pack, 'grass_block_side_overlay')
    s = fbm(n, 3, ((1.5, .4), (6, .35), (20, .25))); stone = rgb((128, 128, 126), (36, 36, 36), s)
    cracks = noise(n, n / 18, 11); stone[(cracks > .48) & (cracks < .5)] = (stone[(cracks > .48) & (cracks < .5)] * .65).astype(np.uint8)
    save(stone, pack, 'stone')
    save(rgb((219, 207, 163), (22, 20, 16), fbm(n, 5, ((4, .3), (30, .7)))), pack, 'sand')
    gr = rgb((130, 124, 118), (50, 48, 46), noise(n, n / 22, 6)); save(gr, pack, 'gravel')
    for name, base, var in (('gray_concrete', (62, 64, 67), (18, 18, 18)), ('black_concrete', (34, 35, 37), (14, 14, 14)), ('light_gray_concrete', (150, 150, 146), (14, 14, 14))):
        a = fbm(n, 7, ((30, .8), (3, .2))); img = rgb(base, var, a)
        agg = noise(n, n / 40, 8) > .8; img[agg] = np.clip(img[agg].astype(int) + 28, 0, 255).astype(np.uint8)
        save(img, pack, name)
    save(bricks(n, 12, (150, 74, 56), (170, 165, 155)), pack, 'bricks')
    save(bricks(n, 13, (122, 122, 120), (90, 90, 88)), pack, 'stone_bricks')
    pl = noise(n, n / 3, 14); grain = np.tile(np.linspace(0, 1, n)[:, None] * 0, (1, n)) + noise(n, n / 40, 15) * .5 + pl * .5
    planks = rgb((168, 132, 84), (26, 20, 14), grain)
    for y in range(0, n, n // 4): planks[y:y + max(1, n // 64), :] = (90, 66, 40)
    save(planks, pack, 'oak_planks')
    bark = rgb((92, 72, 46), (30, 22, 14), np.abs(np.sin(np.arange(n)[None, :] / n * np.pi * 14 + noise(n, n / 6, 16) * 6)) * .6 + noise(n, n / 30, 17) * .4)
    save(bark, pack, 'oak_log')
    yy, xx = np.mgrid[0:n, 0:n]; rr = np.hypot(xx - n / 2, yy - n / 2)
    rings = (np.sin(rr / n * np.pi * 18) + 1) / 2 * .6 + noise(n, n / 20, 18) * .4
    top = rgb((176, 140, 92), (24, 18, 12), rings); top[rr > n * .46] = bark[rr > n * .46]
    save(top, pack, 'oak_log_top')
    for name, seed in (('oak_leaves', 20), ('spruce_leaves', 21), ('birch_leaves', 22)):
        lf = noise(n, n / 14, seed); a = (lf > .42).astype(np.uint8) * 255
        g2 = (90 + noise(n, n / 30, seed + 1) * 130).astype(np.uint8)
        save(np.dstack([g2, g2, g2, a]), pack, name)
    save(rgb((240, 244, 250), (10, 10, 12), fbm(n, 23)), pack, 'snow')
    sm = rgb((160, 160, 158), (10, 10, 10), fbm(n, 24)); sm[:max(1, n // 32), :] = (120, 120, 118); sm[-max(1, n // 32):, :] = (120, 120, 118)
    save(sm, pack, 'smooth_stone')
    save(rgb((74, 74, 80), (22, 22, 24), fbm(n, 25, ((2, .3), (10, .4), (30, .3)))), pack, 'deepslate')
    gl = np.zeros((n, n, 4), np.uint8); gl[..., :3] = 225; gl[..., 3] = 18
    w = max(1, n // 32); gl[:w, :, 3] = gl[-w:, :, 3] = gl[:, :w, 3] = gl[:, -w:, 3] = 200; gl[:w, :, :3] = gl[-w:, :, :3] = gl[:, :w, :3] = gl[:, -w:, :3] = 200
    save(gl, pack, 'glass')
    meta = {'pack': {'description': {'text': f'ZMF RealitySkin V1 - {pack.split("_")[1].title()} ({n}px original procedural textures)'}, 'min_format': 104, 'max_format': 2048}}
    json.dump(meta, open(f'{ROOT}/{pack}/pack.mcmeta', 'w'), indent=2)
    Image.fromarray(stone[:64, :64] if n >= 64 else stone).resize((64, 64)).save(f'{ROOT}/{pack}/pack.png')

make('realityskin_low', 64)
make('realityskin_high', 128)
print('done')
