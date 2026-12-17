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
    # ---- V1.1 additions: more building, furniture and garden materials
    for name, base in (('spruce_planks', (112, 82, 52)), ('dark_oak_planks', (70, 48, 28))):
        pk = rgb(base, (18, 14, 10), noise(n, n / 40, 30) * .5 + noise(n, n / 3, 31) * .5)
        for y in range(0, n, n // 4): pk[y:y + max(1, n // 64), :] = (np.array(base) * .55).astype(np.uint8)
        save(pk, pack, name)
    save(rgb((226, 228, 228), (8, 8, 8), fbm(n, 32, ((30, .8), (3, .2)))), pack, 'white_concrete')
    for name, base in (('white_wool', (232, 232, 230)), ('red_wool', (170, 40, 38))):
        f = noise(n, n / 50, 33) * .6 + noise(n, n / 8, 34) * .4
        save(rgb(base, (16, 12, 12), f), pack, name)
    cob = noise(n, n / 5, 35); edges = np.abs(np.gradient(cob)[0]) + np.abs(np.gradient(cob)[1])
    c = rgb((118, 118, 116), (40, 40, 40), cob * .7 + fbm(n, 36) * .3); c[edges > np.percentile(edges, 82)] = (70, 70, 70)
    save(c, pack, 'cobblestone')
    save(rgb((136, 136, 138), (24, 24, 26), fbm(n, 37, ((3, .4), (16, .6)))), pack, 'andesite')
    pa = rgb((132, 134, 134), (10, 10, 10), fbm(n, 38)); pa[:max(1, n // 32), :] = (110, 112, 112); pa[:, :max(1, n // 32)] = (110, 112, 112)
    save(pa, pack, 'polished_andesite')
    st = rgb((216, 202, 154), (14, 12, 10), fbm(n, 39, ((2, .3), (24, .7))))
    for y in range(n // 3, n, n // 3): st[y:y + max(1, n // 48), :] = (190, 176, 130)
    save(st, pack, 'sandstone')
    save(rgb((218, 204, 158), (10, 10, 8), fbm(n, 40)), pack, 'sandstone_top')
    save(rgb((152, 94, 68), (16, 12, 10), fbm(n, 41)), pack, 'terracotta')
    dt = rgb((56, 56, 60), (14, 14, 16), fbm(n, 42))
    for y in range(0, n, n // 4): dt[y:y + max(1, n // 32), :] = (34, 34, 38)
    for row in range(4):
        for x in range((row % 2) * n // 8, n, n // 4): dt[row * n // 4:(row + 1) * n // 4, x:x + max(1, n // 32)] = (34, 34, 38)
    save(dt, pack, 'deepslate_tiles')
    fl = rgb((92, 62, 38), (24, 18, 12), fbm(n, 43))
    for y in range(0, n, n // 8): fl[y:y + max(1, n // 32), :] = (64, 42, 26)
    save(fl, pack, 'farmland'); save((fl * .72).astype(np.uint8), pack, 'farmland_moist')
    bs = rgb((150, 112, 70), (12, 10, 8), noise(n, n / 30, 44)); bk = n // 16 * 6
    rng = np.random.default_rng(45)
    for shelf in (0, n // 2):
        bs[shelf:shelf + max(1, n // 16), :] = (96, 70, 42)
        x = max(1, n // 16)
        while x < n - max(1, n // 16):
            wbk = max(1, int(rng.integers(n // 22 + 1, n // 9 + 2)))
            col = np.array(rng.choice([(140, 40, 40), (40, 70, 130), (50, 110, 60), (190, 160, 80), (90, 50, 110), (200, 200, 190)]))
            hb = int(n // 2 * rng.uniform(.6, .85))
            bs[shelf + n // 2 - hb:shelf + n // 2 - max(1, n // 32), x:x + wbk] = col
            x += wbk + 1
    save(bs, pack, 'bookshelf')
    gr2 = np.zeros((n, n, 4), np.uint8)
    for k in range(n // 3):
        x0 = int(np.random.default_rng(46 + k).integers(0, n)); h = int(n * np.random.default_rng(80 + k).uniform(.4, .95))
        for t in range(h):
            xx = min(n - 1, max(0, x0 + int(np.sin(t / n * 3 + k) * n / 20)))
            gr2[n - 1 - t, xx, :3] = 120 + int(100 * t / h); gr2[n - 1 - t, xx, 3] = 255
    save(gr2, pack, 'short_grass')
    meta = {'pack': {'description': {'text': f'ZMF RealitySkin V1.1 - {pack.split("_")[1].title()} ({n}px original procedural textures)'}, 'min_format': 104, 'max_format': 2048}}
    json.dump(meta, open(f'{ROOT}/{pack}/pack.mcmeta', 'w'), indent=2)
    Image.fromarray(stone[:64, :64] if n >= 64 else stone).resize((64, 64)).save(f'{ROOT}/{pack}/pack.png')

make('realityskin_low', 64)
make('realityskin_high', 128)
print('done')
