"""RealityCraft Materials: original realistic replacements for vanilla block textures, plus the coverage report."""
import json, math, os, sys
from tex import *
N = 128
DYE = dict(white=0xDEDBD3, orange=0xC8641B, magenta=0xA8428F, light_blue=0x5C9CC4, yellow=0xDDB02C, lime=0x6FA32A, pink=0xD58DA0, gray=0x474B4F, light_gray=0x96958E, cyan=0x1F7E86, purple=0x6C3492, blue=0x2F3E8E, brown=0x6B4529, green=0x4B6126, red=0x9A2622, black=0x1B1C20)
WOOD = dict(  # dark to light heartwood, bark dark to light
    oak=((0x6F5030, 0x9C7848, 0xBE9A64), (0x33271A, 0x5E4B33, 0x85704F)), spruce=((0x4A3118, 0x6F4D29, 0x8E6A3E), (0x20160D, 0x3D2A18, 0x5C4329)), birch=((0xA08A5E, 0xC6B17F, 0xDCCB9E), None),
    jungle=((0x7E5638, 0xA87A53, 0xC79A6F), (0x3A2E18, 0x5C4A28, 0x7D683C)), acacia=((0x8A4320, 0xAE5F33, 0xC97B49), (0x4A443E, 0x6B645B, 0x8B8378)), dark_oak=((0x26160A, 0x412913, 0x5B3D20), (0x1C140B, 0x35281A, 0x514030)),
    mangrove=((0x542422, 0x783635, 0x934C48), (0x3A2A1D, 0x5A4430, 0x7A6248)), cherry=((0xC08C86, 0xDFB0A8, 0xEDC9C0), (0x2A1820, 0x46303A, 0x634B55)), pale_oak=((0xC2B4AE, 0xDDD2CC, 0xEDE5E0), (0x4B4542, 0x6E6763, 0x928A85)),
    poplar=((0x9A8657, 0xBDA977, 0xD6C598), (0x5A594A, 0x86856F, 0xACAA92)), crimson=((0x4A2035, 0x6D3149, 0x85445C), (0x3C1118, 0x631F28, 0x8A3036)), warped=((0x1D4C4A, 0x2D6E69, 0x3F8A83), (0x173B3E, 0x226158, 0x31877C)), bamboo=((0x9C8236, 0xC2A750, 0xD8C172), None))
STONE = (0x5C5B5A, 0x7A7977, 0x8C8B88, 0xA5A3A0)
ROCKS = dict(stone=(STONE, 1.6, .7, .012), andesite=((0x6A6C6C, 0x858887, 0x9DA09F), 1, .15, .05), diorite=((0x9A9A9B, 0xC2C2C3, 0xE0E0DF), 1, .1, .09), granite=((0x74493A, 0x99664F, 0xB88570), 1, .15, .07),
    deepslate=((0x2F2F33, 0x47474C, 0x5D5D62), 3.4, .7, .01), tuff=((0x4F514A, 0x696C64, 0x84877D), 1.3, .2, .05), calcite=((0xC6C8C6, 0xDCDDDA, 0xEDEDEA), 1.5, .4, .01), dripstone_block=((0x5F4A40, 0x836A5C, 0xA08777), 2.2, .5, .02),
    blackstone=((0x18161B, 0x2A272F, 0x403C45), 1.4, .8, .012), end_stone=((0xBFBE88, 0xDADBA3, 0xEBECC0), 1, .5, .03), netherrack=((0x3E1717, 0x672727, 0x8A3B38), 1.2, .9, .02), smooth_basalt=((0x35353A, 0x494A4F, 0x5D5E63), 1.1, .35, .015),
    bedrock=((0x1E1E1E, 0x505050, 0x8E8E8E), 1, 1.0, .02), cinnabar=((0x5E1D17, 0x8E2F25, 0xB04A39), 1.4, .6, .02), sulfur=((0xA79332, 0xCDBB49, 0xE3D777), 1.2, .5, .03), obsidian=((0x07050D, 0x130E20, 0x2C2145), 1, .3, 0))
G = {}; MCMETA = {}; KIND = {}
def put(name, c, a=None, kind='procedural', meta=None):
    G[name] = out(c, a); KIND[name] = kind
    if meta: MCMETA[name] = meta

def wood():
    for w, (cols, bk) in WOOD.items():
        P = planks(N, w, cols); put(w + '_planks', P, kind='custom')
        if w == 'bamboo':
            yy, xx = np.mgrid[0:N, 0:N] / N; st = np.sin((xx * 8 % 1) * math.pi) ** .5; g = ramp(.5 + .1 * noise(N, 'bam', 4, 60, .8, 1, 9), *cols) * (.55 + .5 * st)[..., None]; node = np.abs((yy * 1 + (np.floor(xx * 8) * .37)) % 1 - .5) < .012; g[node] *= .7
            put('stripped_bamboo_block', g); put('bamboo_block', g * rgb(0x9FBF62) * 1.35); r = rings(N, 'bamt', cols, g); put('bamboo_block_top', r); put('stripped_bamboo_block_top', r)
            m = planks(N, 'bmos', cols, 8); mm = np.swapaxes(m, 0, 1).copy(); h = N // 2; mo = m.copy(); mo[:h, h:] = mm[:h, h:]; mo[h:, :h] = mm[h:, :h]; put('bamboo_mosaic', mo); continue
        if w == 'birch':
            b = ramp(pct(noise(N, 'bi', 1, 40, 1.1, 3, 1)), 0xC9C5BA, 0xE2DED4, 0xF1EEE7); mk = noise(N, 'bi2', 2, 40, .75, 6, 1); b = lerp(b, rgb(0x2B2622), (sm(1.35, 1.9, mk) * .92)[..., None]); b *= shade(-sm(1.2, 2, mk) + .1 * noise(N, 'bi3', 8, 60, .5, 6, 1), .25)[..., None]
        else: b = bark(N, w + 'bark', bk, .7 if w in ('cherry', 'poplar') else 1, 4 if w == 'cherry' else 6)
        nether = w in ('crimson', 'warped'); L = w + ('_stem' if nether else '_log'); sg = np.swapaxes(grain(N, w + 'str', cols, 6, False, 1, .85), 0, 1)
        put(L, b, kind='custom'); put(L + '_top', rings(N, w, cols, b), kind='custom'); put('stripped_' + L, sg); put('stripped_' + L + '_top', rings(N, w + 's', cols, sg))

def leaves():
    """Foliage is grey where the game tints it by biome."""
    grey = dict(oak=(230, .115, .036, .6), jungle=(200, .15, .042, .6), acacia=(300, .085, .018, .58), dark_oak=(230, .12, .04, .56), mangrove=(230, .115, .038, .6), birch=(270, .085, .036, .64))
    tinted = dict(cherry=(330, .06, .03, (0xC9809A, 0xE3A5BA, 0xF6CFDB)), azalea=(230, .1, .032, (0x3E5A24, 0x5D7E33, 0x7C9C49)), flowering_azalea=(230, .1, .032, (0x3E5A24, 0x5D7E33, 0x7C9C49)), pale_oak=(230, .11, .036, (0x5B625B, 0x7B837A, 0x9BA299)),
        orange_poplar=(260, .085, .05, (0x9A4A12, 0xC66B1E, 0xE39338)), red_poplar=(260, .085, .05, (0x7E1F16, 0xA93324, 0xC9533A)), yellow_poplar=(260, .085, .05, (0xA87F16, 0xD1A82A, 0xEBCB55)))
    for w, v in list(grey.items()) + list(tinted.items()):
        r = seed('leaf' + w); p = Paint(N, True); cnt, L, W = v[:3]
        for i in range(cnt):
            d = i / cnt; k = lerp(.42, 1.0, d) * r.uniform(.86, 1.1); x, y = r.random(2); rot = r.uniform(0, 6.28)
            c = np.array([1, 1, 1], np.float32) * v[3] * k * 1.12 if w in grey else rgb(v[3][int(r.integers(3))]) * lerp(.5, 1.05, d)
            if d < .12: p.col(np.array([.32, .27, .2]) if w not in grey else np.array([.3, .3, .3])).line([(x, y), (x + math.cos(rot) * .22, y + math.sin(rot) * .22)], .012)
            p.leaf(x, y, L * r.uniform(.75, 1.2), W, rot, c)
        if w == 'flowering_azalea':
            for i in range(9):
                x, y = r.random(2)
                for k in range(5): p.leaf(x, y, .05, .02, k * 1.257 + i, rgb(0xC65FA6))
                p.col(0xF3D27A).oval(x, y, .009, .009)
        c, a = p.img(); a = (a > .5).astype(np.float32); put(w + '_leaves', bleed(c, a), a, 'custom', {'texture': {'mipmap_strategy': 'dark_cutout'}})
    r = seed('spr'); p = Paint(N, True)
    for i in range(95):
        x, y = r.random(2); rot = r.uniform(0, 6.28); d = i / 95; L = .26
        for k in range(26):
            t = k / 26; s = 1 if k % 2 else -1; q = rot + s * r.uniform(.6, 1.0); g = lerp(.2, .62, d) * r.uniform(.8, 1.2); bx, by = x + math.cos(rot) * L * t, y + math.sin(rot) * L * t
            p.col(np.array([g, g, g])).line([(bx, by), (bx + math.cos(q) * .055, by + math.sin(q) * .055)], .0085)
    c, a = p.img(); a = (a > .45).astype(np.float32); put('spruce_leaves', bleed(c, a), a, 'custom', {'texture': {'mipmap_strategy': 'dark_cutout'}})

def ground():
    n1, n2 = noise(N, 'd1', 1, 16, 1.2), noise(N, 'd2', 8, N / 2, .6); h = n1 * .6 + n2 * .5; dirt = ramp(pct(h), 0x3E2B1C, 0x5E432D, 0x7A5A3E, 0x8C6B4C) * shade(h, .16)[..., None]
    f1, f2, i = cells(N, 120, 'peb'); r = seed('pb'); rad = r.uniform(0, 4.2, 120)[i]; peb = (f1 < rad) & (rad > 2.7); pc = ramp(r.random(120)[i], 0x5C4C3E, 0x776756, 0x8C7D6B) * shade(np.maximum(0, 1 - (f1 / np.maximum(rad, .1)) ** 2), .5)[..., None]; dirt = np.where(peb[..., None], pc, dirt) * grit(N, 'dirt', .04); put('dirt', dirt, kind='custom')
    put('coarse_dirt', lerp(dirt * .95, cobbles(N, 'crs', 110, (0x5A4D42, 0x7E7060, 0x9B8D7B), 0x4A3524, .03), sm(-.1, .5, noise(N, 'cm', 2, 9, 1))[..., None]))
    p = Paint(N, True); r = seed('root')
    for k in range(26):
        x, y = r.random(2); q = r.uniform(0, 6.28); pts = [(x, y)]
        for j in range(9): q += r.uniform(-.5, .5); x += math.cos(q) * .035; y += math.sin(q) * .035; pts.append((x, y))
        p.col(rgb(0xA98A66) * r.uniform(.7, 1.1)).line(pts, r.uniform(.008, .018))
    c, a = p.img(); put('rooted_dirt', lerp(dirt * .9, c, a[..., None]))
    # turf: thousands of blades, grey because the biome colours it
    def turf(sd, cols, count=2600, tint=None):
        p = Paint(N, True); r = seed(sd); p.col(rgb(cols[0]) * .72); p._do(lambda c: (c.set_source_rgba(*p.rgba), c.paint()))
        for k in range(count):
            d = k / count; x, y = r.random(2); q = r.uniform(0, 6.28); L = r.uniform(.03, .085); b = r.uniform(-.6, .6); cc = rgb(cols[int(r.integers(len(cols)))]) * lerp(.68, 1.06, d ** .8) * r.uniform(.9, 1.08)
            p.col(cc).line([(x, y), (x + math.cos(q) * L * .5, y + math.sin(q) * L * .5), (x + math.cos(q + b) * L, y + math.sin(q + b) * L)], r.uniform(.006, .012))
        return p.img()[0]
    g = turf('turf', (0x9A9A9A, 0xB4B4B4, 0xCACACA, 0xA8A698)); g *= (1 + .025 * noise(N, 'patch', 2, 6, 1))[..., None]; put('grass_block_top', g, kind='custom')
    put('podzol_top', lerp(turf('pod', (0x6A4521, 0x8A5D2E, 0x4F3318, 0x9C7440), 1500), dirt, .15)); put('mycelium_top', lerp(turf('myc', (0x7A6B74, 0x91838A, 0x665760), 1500), dirt, .1)); put('moss_block', turf('moss', (0x4B6324, 0x5F7A2E, 0x74903C), 3200) * 1.02); put('pale_moss_block', turf('pmoss', (0x5F665F, 0x7A8179, 0x949B92), 3200))
    def side(sd, col, depth=.17, amt=170):
        p = Paint(N); r = seed(sd)
        for k in range(amt):
            x = r.random(); L = depth * r.uniform(.45, 1.35); cc = (np.array([1., 1., 1.]) * .72 if col is None else rgb(col)) * r.uniform(.6, 1.15); bx = r.uniform(-.03, .03)
            for dx in (-1, 0, 1): p.col(cc).poly([(x + dx - .013, -.01), (x + dx + .013, -.01), (x + dx + bx, L)])
        c, a = p.img(); a = np.maximum(a, (np.mgrid[0:N, 0:N][0] < N * depth * .33)); return bleed(c, a), (a > .5).astype(np.float32)
    c, a = side('gs', None); put('grass_block_side_overlay', c, a, 'custom'); put('grass_block_side', lerp(dirt, dirt * .8, a[..., None]), kind='custom')
    for nm, col in (('podzol_side', 0x7A5128), ('mycelium_side', 0x83757C), ('crimson_nylium_side', 0x8E2A2A), ('warped_nylium_side', 0x2C7C72)): cc, aa = side(nm, col, .15); b = dirt if 'nyl' not in nm else rock(N, 'netherrack', ROCKS['netherrack'][0], 1.2, .9); put(nm, lerp(b, cc, aa[..., None]))
    put('crimson_nylium', turf('cny', (0x7E2222, 0x9C3030, 0x5D1A1A), 1500)); put('warped_nylium', turf('wny', (0x245F58, 0x34877C, 0x1B4744), 1500))
    h = noise(N, 'sn', 3, 12, .9) * .45 + noise(N, 'sn2', 12, N / 2, .3) * .22; snow = ramp(pct(h), 0xE2EAF1, 0xECF1F6, 0xF7F9FB) * shade(h, .055)[..., None]; sp = seed('spk').random((N, N)); snow = np.where((sp > .994)[..., None], 1, snow); put('snow', snow, kind='custom'); put('powder_snow', snow * .985, kind='shared')
    y = np.mgrid[0:N, 0:N][0] / N; e = .19 + .035 * noise(N, 'sne', 1, 9, 1)[0]; m = sm(.012, -.006, y - e[None, :]); put('grass_block_snow', lerp(dirt * (1 - .3 * sm(.09, 0, y - e[None, :]))[..., None], snow, m[..., None]), kind='custom')
    for nm, cols in (('sand', (0xC2AC7C, 0xD9C697, 0xE8D9B0)), ('red_sand', (0x9A5220, 0xB8692F, 0xCD8448))):
        yy, xx = np.mgrid[0:N, 0:N] / N; w = np.sin((yy * 5 + .16 * noise(N, nm + 'w', 1, 4, 1.4)) * 2 * math.pi); h = w * .5 + .2 * noise(N, nm, 10, N / 2, .1); s = ramp(.5 + .1 * w + .16 * noise(N, nm + '2', 1, N / 2, .8), *cols) * shade(h, .11)[..., None] * grit(N, nm, .045); put(nm, s, kind='custom')
        for k in range(4 if nm == 'sand' else 0): put(f'suspicious_sand_{k}', s * (1 - .07 * (k + 1) * sm(.3, 1, noise(N, 'ss', 1, 6, 1)))[..., None])
    gr = cobbles(N, 'grv', 210, (0x5D5A57, 0x7F7B77, 0x9D9791, 0xB0A79C), 0x3D3A37, .016, 1.15, .9); put('gravel', gr, kind='custom')
    for k in range(4): put(f'suspicious_gravel_{k}', gr * (1 - .07 * (k + 1) * sm(.3, 1, noise(N, 'sg', 1, 6, 1)))[..., None])
    h = noise(N, 'mud', 1, 30, 1.5); put('mud', ramp(pct(h), 0x2C2726, 0x3C3636, 0x504948) * shade(h, .12)[..., None] * (1 + .35 * sm(1.1, 2.2, h))[..., None]); put('clay', ramp(pct(noise(N, 'cl', 1, 40, 1.4)), 0x8F96A3, 0xA1A8B4, 0xB1B7C2) * grit(N, 'cl', .015)); put('packed_mud', ramp(pct(noise(N, 'pm', 2, 50, .9, 2)), 0x77563F, 0x8E6B50, 0xA58063) * shade(noise(N, 'pm', 2, 50, .9, 2), .1)[..., None])
    put('soul_sand', cobbles(N, 'sos', 60, (0x3A2C22, 0x54412F, 0x6A5340), 0x2C2018, .06, 1, .8)); put('soul_soil', ramp(pct(noise(N, 'soi', 1, 40, .9)), 0x35271E, 0x4C3A2C, 0x604A3A) * shade(noise(N, 'soi', 1, 40, .9), .12)[..., None])
    p = turf('path', (0x8A7443, 0x9C8752, 0xAD9862), 700); put('dirt_path_top', lerp(p, ramp(pct(noise(N, 'pt', 1, 40, 1)), 0x84683F, 0xA08355, 0xB39969), .75)); put('dirt_path_side', dirt * .96, kind='shared')
    yy, xx = np.mgrid[0:N, 0:N] / N; fur = np.cos(yy * 4 * 2 * math.pi)
    for nm, k in (('farmland', 1.0), ('farmland_moist', .58)): put(nm, dirt * k * (.86 + .24 * fur)[..., None] * shade(fur, .5)[..., None])
    return dirt

def rocks(dirt):
    R = {k: rock(N, k, v[0], v[1], v[2], 2.2, v[3]) for k, v in ROCKS.items()}
    for k, c in R.items(): put(k, c, kind='custom' if k in ('stone', 'granite', 'andesite', 'diorite', 'deepslate') else 'procedural')
    put('deepslate_top', rock(N, 'dst', ROCKS['deepslate'][0], 1, .8)); put('infested', R['stone']); G.pop('infested'); KIND.pop('infested')
    cb = dict(cobblestone=(38, (0x62615F, 0x83817E, 0xA3A09B), 0x4B4A47), cobbled_deepslate=(46, (0x36363A, 0x4E4E53, 0x68686D), 0x222226))
    for k, (ct, cols, mo) in cb.items(): put(k, cobbles(N, k, ct, cols, mo, .028, 1.15), kind='custom')
    def moss(base, sd): m = noise(N, sd, 1, 26, 1.1); a = sm(.25, .75, m); g = ramp(pct(noise(N, sd + 'g', 6, N / 2, .4)), 0x33481C, 0x55702C, 0x7B9445) * shade(m, .2)[..., None]; return lerp(base, g, a[..., None])
    A = lambda k: arr(G[k])[0]
    put('mossy_cobblestone', moss(A('cobblestone'), 'mc'), kind='custom')
    def smooth(k, sd): v = ROCKS[k]; return lerp(ramp(pct(noise(N, sd, 1, 40, 1.5)), *v[0]), np.array(R[k]).mean((0, 1)), .55) * grit(N, sd, .015)
    B = dict(stone_bricks=('stone', 2, 1, 0x4E4D4B), deepslate_bricks=('deepslate', 4, 2, 0x1D1D20), deepslate_tiles=('deepslate', 4, 4, 0x18181B), polished_blackstone_bricks=('blackstone', 4, 2, 0x100E12), end_stone_bricks=('end_stone', 4, 2, 0xA9A872), tuff_bricks=('tuff', 4, 2, 0x3C3E38), cinnabar_bricks=('cinnabar', 4, 2, 0x3E120E), sulfur_bricks=('sulfur', 4, 2, 0x8A7A26))
    for k, (b, rw, cl, mo) in B.items(): put(k, bricks(N, k, rw, cl, lerp(smooth(b, k + 'x'), R[b], .45), mo, .05 if rw == 2 else .045), kind='custom' if k == 'stone_bricks' else 'procedural')
    put('mossy_stone_bricks', moss(A('stone_bricks'), 'msb'), kind='custom')
    def cracked(c, sd): f1, f2, i = cells(N, 7, sd); e = f2 - f1 + noise(N, sd + 'w', 3, 40, 1) * 2.4; return c * (1 - .62 * (1 - sm(.6, 2.4, np.abs(e))))[..., None]
    for k in ('stone_bricks', 'deepslate_bricks', 'deepslate_tiles', 'polished_blackstone_bricks'): put('cracked_' + k, cracked(A(k), 'cr' + k))
    for k, b in (('polished_andesite', 'andesite'), ('polished_diorite', 'diorite'), ('polished_granite', 'granite'), ('polished_deepslate', 'deepslate'), ('polished_blackstone', 'blackstone'), ('polished_tuff', 'tuff'), ('polished_calcite', 'calcite'), ('polished_cinnabar', 'cinnabar'), ('polished_sulfur', 'sulfur')): put(k, plate_edges(lerp(smooth(b, k), R[b], .5), N, .03, 1.18, .68))
    put('polished_calcite_bricks', bricks(N, 'pcb', 4, 2, smooth('calcite', 'pcb'), 0xA9AAA8)); ss = ramp(pct(noise(N, 'ss1', 1, 50, 1.3)), 0x8F8F8F, 0x9E9E9D, 0xAAAAA8) * grit(N, 'sms', .012); put('smooth_stone', plate_edges(ss, N, .03, 1.1, .75)); t = ss.copy(); t[N // 2 - 2:N // 2 + 1] *= .6; put('smooth_stone_slab_side', plate_edges(t, N, .03, 1.1, .75))
    yy, xx = np.mgrid[0:N, 0:N] / N
    for pre, cols in (('', (0xBBA06A, 0xD5BF8B, 0xE6D5A8)), ('red_', (0x9A4E1E, 0xB5652E, 0xCB8048))):
        lay = np.sin((yy * 7 + .1 * noise(N, pre + 'l', 1, 5, 1.4, 1, 1)) * 2 * math.pi) * .6 + noise(N, pre + 'l2', 2, 60, .7, 7, .6) * .7; s = ramp(pct(lay), *cols) * shade(lay, .09)[..., None] * grit(N, pre, .03); put(pre + 'sandstone', s, kind='custom'); tp = ramp(pct(noise(N, pre + 't', 1, 60, 1.1)), *cols) * grit(N, pre + 't', .03); put(pre + 'sandstone_top', tp); put(pre + 'sandstone_bottom', tp * .93)
        c = s * 1.0; e = np.minimum(yy % .5, .5 - yy % .5); put('cut_' + pre + 'sandstone', plate_edges(lerp(tp, s, .3), N, .05, 1.14, .7)); put('chiseled_' + pre + 'sandstone', plate_edges(lerp(tp, s, .3), N, .05, 1.14, .7) * (1 - .3 * ((np.abs(np.hypot(xx - .5, yy - .5) - .24) < .02) | (np.abs(np.hypot(xx - .5, yy - .5) - .1) < .02)))[..., None])
    # fired clay bricks and other masonry
    clay = ramp(pct(noise(N, 'cb', 2, N / 2, .8)), 0x7E3A2A, 0x9C4D39, 0xB4654D) * grit(N, 'cb', .05); put('bricks', bricks(N, 'br', 4, 2, clay, 0xA9A096, .075, .7, .13), kind='custom')
    put('mud_bricks', bricks(N, 'mb', 4, 2, arr(G['packed_mud'])[0], 0x5E4634, .05)); nb = ramp(pct(noise(N, 'nb', 2, 60, .9)), 0x23110F, 0x341A1C, 0x452428); put('nether_bricks', bricks(N, 'nb', 4, 2, nb, 0x150A0A, .05)); put('red_nether_bricks', bricks(N, 'rnb', 4, 2, ramp(pct(noise(N, 'rn', 2, 60, .9)), 0x450608, 0x5E0B0F, 0x761519), 0x260304, .05)); put('cracked_nether_bricks', cracked(A('nether_bricks'), 'cnb'))
    q = ramp(pct(noise(N, 'q', 1, 30, 1.6)), 0xDDD7CE, 0xEAE5DD, 0xF4F1EB)
    for k in ('quartz_block_side', 'quartz_block_top', 'quartz_block_bottom'): put(k, q, kind='shared' if k != 'quartz_block_side' else 'procedural')
    put('quartz_bricks', bricks(N, 'qb', 4, 2, q, 0xC9C1B6, .035)); pil = np.sin(xx * 8 * 2 * math.pi); put('quartz_pillar_side', q * shade(pil, .25)[..., None]); put('quartz_pillar_top', plate_edges(q, N, .06)); put('chiseled_quartz_block', plate_edges(q, N, .06)); put('chiseled_quartz_block_top', plate_edges(q, N, .06), kind='shared')
    pu = ramp(pct(noise(N, 'pu', 1, 50, 1)), 0x8E608E, 0xA87AA7, 0xBC92BB); put('purpur_block', bricks(N, 'pur', 4, 4, pu, 0x7B4F7B, .04)); put('purpur_pillar_side', pu * shade(pil, .25)[..., None]); put('purpur_pillar_top', plate_edges(pu, N, .06))
    for k, cols, mo in (('prismarine_bricks', (0x4F8F80, 0x68AC9B, 0x85C4B3), 0x3C6F64), ('dark_prismarine', (0x26483C, 0x335E4F, 0x437363), 0x1A332A)): put(k, bricks(N, k, 4, 4 if 'dark' in k else 2, ramp(pct(noise(N, k, 1, 50, 1)), *cols), mo))
    for k, cols in (('basalt_side', (0x3A3A40, 0x55555B, 0x707076)), ('polished_basalt_side', (0x4E4E53, 0x67676C, 0x808085))): put(k, bark(N, k, cols, .7, 9, .2)); put(k.replace('side', 'top'), rock(N, k + 't', cols, 1, .4))
    put('crying_obsidian', lerp(R['obsidian'], rgb(0x8A35E8), (sm(1.5, 2.3, noise(N, 'cry', 2, 14, .8)) * .85)[..., None])); put('gilded_blackstone', lerp(R['blackstone'], ramp(pct(noise(N, 'gb', 3, 40, .5)), 0xA06A14, 0xE0A32C, 0xFFD868), sm(1.1, 1.5, noise(N, 'gbl', 3, 20, .7))[..., None]))
    # ores: faceted mineral clusters set into the host rock
    ORE = dict(coal=(0x0E0E10, 0x232326, 0x48484E), iron=(0x8E6248, 0xC79A7C, 0xE8C6AC), copper=(0x8E4A2C, 0xC56F44, 0x4FA084), gold=(0xB07914, 0xF0BE2E, 0xFFE88A), diamond=(0x2FA3A0, 0x67DCD6, 0xD6FFFA), emerald=(0x0B7A34, 0x20C45A, 0xA8FFC4), lapis=(0x14307E, 0x2A54C0, 0x7D9BF0), redstone=(0x6E0808, 0xC91616, 0xFF6A58))
    f1, f2, i = cells(N, 330, 'orec', 1, 1); r = seed('orei')
    for k, cols in ORE.items():
        bl = noise(N, 'ob' + k, 2, 9, .5); m = sm(1.12, 1.34, bl); fac = ramp(np.clip(r.random(330)[i] * .9 + .1 * noise(N, 'of', 4, 40, 1), 0, 1), *cols) * (.72 + .28 * sm(0, 2, f2 - f1))[..., None]; hl = (r.random(330)[i] > .9); fac = np.where(hl[..., None], fac * 1.3, fac); rim = sm(.95, 1.12, bl) * (1 - m)
        for host, nm in (('stone', f'{k}_ore'), ('deepslate', f'deepslate_{k}_ore')): put(nm, lerp(R[host] * (1 - .38 * rim)[..., None], fac, m[..., None]), kind='custom')
    for nm, cols in (('nether_gold_ore', ORE['gold']), ('nether_quartz_ore', (0xB9ACA0, 0xE5DCD2, 0xFFFFFF))): m = sm(1.12, 1.34, noise(N, nm, 2, 9, .5)); put(nm, lerp(R['netherrack'], ramp(r.random(330)[i], *cols), m[..., None]))
    for nm, cols in (('raw_iron_block', (0x7E5F49, 0xB08D70, 0xDABCA2)), ('raw_gold_block', (0xB07B18, 0xE0AA30, 0xFCD968)), ('raw_copper_block', (0x7C3F28, 0xB0623F, 0x5C9478)), ('ancient_debris_side', (0x3E2B26, 0x5E443B, 0x7E6255)), ('ancient_debris_top', (0x3E2B26, 0x6A4F44, 0x957969))): put(nm, cobbles(N, nm, 46, cols, cols[0], .025, 1, .9))
    for nm, cols in (('amethyst_block', (0x5E3F93, 0x8A65C4, 0xC9A6F2)), ('budding_amethyst', (0x553787, 0x8059B8, 0xB18CE0)), ('glowstone', (0x9A6A32, 0xE0B061, 0xFFF0B8)), ('sea_lantern_x', (0, 0, 0))):
        if nm.endswith('_x'): continue
        f1, f2, j = cells(N, 90, nm); c = ramp(seed(nm).random(90)[j], *cols) * (.7 + .3 * sm(0, 5, f2 - f1))[..., None] * shade(f1 * .12 * np.where(seed(nm + 'z').random(90)[j] > .5, 1, -1), .3)[..., None]; put(nm, c)

def metals():
    M = dict(iron_block=0xD6D6D4, gold_block=0xE9B93A, copper_block=0xBE6D4B, exposed_copper=0xA27D67, weathered_copper=0x6C9270, oxidized_copper=0x53A184, netherite_block=0x444043, diamond_block=0x6CDCD4, emerald_block=0x35C762, lapis_block=0x2447A0, redstone_block=0xA81708, coal_block=0x17171A)
    for k, col in M.items():
        c = metal(N, k, rgb(col), .05, .5, .06)
        if k in ('lapis_block', 'coal_block', 'redstone_block'): f1, f2, i = cells(N, 60, k); c = rgb(col) * (.72 + .6 * seed(k).random(60)[i] * .7 + .1 * sm(0, 4, f2 - f1))[..., None]
        if 'copper' in k and k != 'copper_block': p = noise(N, k + 'p', 1, 30, 1.2); c = lerp(c, rgb(0x5DB395 if 'ox' in k else 0x7FA886), (sm(0, 1.3, p) * .55)[..., None]) * (1 + .05 * noise(N, k + 'q', 8, 60, .3))[..., None]
        yy, xx = np.mgrid[0:N, 0:N] / N; c = plate_edges(c, N, .045, 1.22, .62)
        if k in ('iron_block', 'gold_block'): c *= (1 - .32 * (np.minimum(np.abs(yy - 1 / 3), np.abs(yy - 2 / 3)) < .008))[..., None]
        if k in ('diamond_block', 'emerald_block'): d = np.abs(xx - .5) + np.abs(yy - .5); c = c * (1 + .2 * ((d * 4).astype(int) % 2) - .1)[..., None]
        put(k, c, kind='custom' if k in ('iron_block', 'gold_block') else 'procedural')
    for k, b in (('cut_copper', 'copper_block'), ('exposed_cut_copper', 'exposed_copper'), ('weathered_cut_copper', 'weathered_copper'), ('oxidized_cut_copper', 'oxidized_copper')):
        c = np.tile(arr(G[b].resize((N // 2, N // 2), Image.LANCZOS))[0], (2, 2, 1)); put(k, c)

def dyed():
    for d, h in DYE.items():
        col = rgb(h); put(d + '_wool', fabric(N, 'w' + d, col, 'wool'), kind='custom')
        cc = noise(N, 'c' + d, 1, 60, 1.3); por = seed('po' + d).random((N, N)); c = col * (1 + .035 * cc)[..., None] * grit(N, 'cc' + d, .012); c = np.where((por > .9965)[..., None], c * .72, c); put(d + '_concrete', c, kind='custom')
        put(d + '_concrete_powder', col * 1.06 * (1 + .05 * noise(N, 'cp' + d, 6, N / 2, .3))[..., None] * shade(noise(N, 'cp' + d, 6, N / 2, .3), .08)[..., None] * grit(N, 'cp' + d, .05))
        t = lerp(col, rgb(0x9A5B40), .52) * .9; put(d + '_terracotta', t * (1 + .05 * noise(N, 't' + d, 1, 50, 1.1))[..., None] * shade(noise(N, 't' + d, 2, 60, .8, 3, 1), .05)[..., None])
        yy, xx = np.mgrid[0:N, 0:N] / N; e = np.minimum(np.minimum(xx, 1 - xx), np.minimum(yy, 1 - yy)); streak = sm(.05, .0, np.abs((xx + yy) % 1 - .32)) * .16 + sm(.02, 0, np.abs((xx + yy) % 1 - .44)) * .12
        c = lerp(np.ones((N, N, 3)) * col, np.ones(3), streak[..., None]); a = .46 + .3 * sm(.03, 0, e) + streak * .6; put(d + '_stained_glass', c, a, kind='custom'); put(d + '_stained_glass_pane_top', np.ones((N, N, 3), np.float32) * col * .9, np.full((N, N), .8), kind='shared')
    put('terracotta', rgb(0x9A5E45) * (1 + .06 * noise(N, 'ter', 1, 50, 1.1))[..., None])
    yy, xx = np.mgrid[0:N, 0:N] / N; e = np.minimum(np.minimum(xx, 1 - xx), np.minimum(yy, 1 - yy)); s = (np.abs((xx + yy) % 1 - .3) < .035) & (e > .08) | (np.abs((xx + yy) % 1 - .39) < .01) & (e > .08)
    fr = e < .028; c = np.where(fr[..., None], rgb(0xC9D6D8) * (1.05 - .4 * (np.maximum(xx, yy) > .5))[..., None], rgb(0xF4FBFF)); put('glass', c, (fr | s).astype(np.float32), kind='custom', meta={'texture': {'mipmap_strategy': 'strict_cutout'}}); put('glass_pane_top', np.ones((N, N, 3), np.float32) * rgb(0xBFD3D4), kind='shared'); put('tinted_glass', np.ones((N, N, 3), np.float32) * rgb(0x2B2531) * (1 + .1 * s)[..., None], np.where(fr, .95, .72))

def liquids():
    n = 64; fr = 32; F = np.zeros((n * fr, n, 3), np.float32); A = np.zeros((n * fr, n), np.float32); r = seed('wat'); W = [(int(r.integers(-4, 5)), int(r.integers(-4, 5)), r.uniform(0, 6.28), int(r.choice([-2, -1, 1, 2]))) for _ in range(26)]
    yy, xx = np.mgrid[0:n, 0:n] / n
    for f in range(fr):
        h = sum(np.sin(2 * math.pi * (a * xx + b * yy + s * f / fr) + p) / (1 + .35 * math.hypot(a, b)) for a, b, p, s in W if (a or b)); h /= 3.2; g = (np.roll(h, -1, 1) - np.roll(h, 1, 1)) * .8 + (np.roll(h, -1, 0) - np.roll(h, 1, 0)); ca = np.exp(-(h / .16) ** 2)
        F[f * n:(f + 1) * n] = np.clip(.86 + .2 * g + .05 * ca + .12 * sm(.35, .6, g), 0, 1)[..., None]; F[f * n:(f + 1) * n] *= lerp(rgb(0x5CFF9A), rgb(0xE0FFC4), sm(.28, .6, g)[..., None] * .8); F[f * n:(f + 1) * n] += (.16 * sm(.55, 1, ca))[..., None] * rgb(0x9CFFC0); A[f * n:(f + 1) * n] = np.clip(.60 + .06 * ca + .3 * sm(.3, .6, g), 0, 1)
    G['water_still'] = out(F, A); KIND['water_still'] = 'custom'; MCMETA['water_still'] = {'animation': {'frametime': 2, 'interpolate': True}}
    m = 128; F = np.zeros((m * fr, m, 3), np.float32); A = np.zeros((m * fr, m), np.float32); base = noise(m, 'wf', 2, 40, .7, 1, 4); foam = noise(m, 'wf2', 4, 50, .5, 1, 5)
    for f in range(fr): s = f * m // fr; b = np.roll(base, s, 0); q = np.roll(foam, s, 0); F[f * m:(f + 1) * m] = np.clip(.84 + .06 * b + .3 * sm(1.2, 2.2, q), 0, 1)[..., None]; F[f * m:(f + 1) * m] *= lerp(rgb(0x6CFFA2), np.ones(3), sm(1.2, 2.2, q)[..., None]); A[f * m:(f + 1) * m] = np.clip(.64 + .06 * b + .3 * sm(1.2, 2.2, q), 0, 1)
    G['water_flow'] = out(F, A); KIND['water_flow'] = 'custom'; MCMETA['water_flow'] = {'animation': {'frametime': 1}}
    put('water_overlay', np.ones((N, N, 3), np.float32) * .75 * rgb(0x5CFF9A), np.full((N, N), .55), kind='shared')
    fr = 24; F = np.zeros((n * fr, n, 3), np.float32); f1, f2, i = cells(n, 26, 'lava'); e = (f2 - f1) / n; w1, w2 = noise(n, 'lv', 1, 12, 1), noise(n, 'lv2', 1, 12, 1)
    for f in range(fr): t = 2 * math.pi * f / fr; v = 1 - sm(0, .13 + .03 * (math.cos(t) * w1 + math.sin(t) * w2), e); heat = np.clip(.26 + .7 * v + .12 * (math.cos(t) * w2 - math.sin(t) * w1), 0, 1); F[f * n:(f + 1) * n] = ramp(heat, 0x4A0E03, 0xB53207, 0xF0780F, 0xFFD25A)
    G['lava_still'] = out(F); KIND['lava_still'] = 'custom'; MCMETA['lava_still'] = {'animation': {'frametime': 4, 'interpolate': True}}
    F = np.zeros((m * 16, m, 3), np.float32); b = noise(m, 'lf', 2, 24, .9, 1, 3)
    for f in range(16): F[f * m:(f + 1) * m] = ramp(np.clip(.45 + .22 * np.roll(b, f * 8, 0), 0, 1), 0x4A0E03, 0xB53207, 0xF0780F, 0xFFD25A)
    G['lava_flow'] = out(F); KIND['lava_flow'] = 'procedural'; MCMETA['lava_flow'] = {'animation': {'frametime': 4}}
    ic = ramp(pct(noise(N, 'ice', 1, 20, 1.6)), 0x8FB4DE, 0xA9CAEB, 0xCBE1F5); r1 = np.abs(noise(N, 'ice2', 1, 8, 1.3)); cr = 1 - sm(0, .035, r1); ic = lerp(ic, np.ones(3), (cr * .65)[..., None]); put('ice', ic, .72 + .22 * cr, kind='custom'); put('packed_ice', ic * .98, kind='custom'); put('blue_ice', lerp(ic, rgb(0x5E97EA), .55))
    for k in range(4): put(f'frosted_ice_{k}', ic, .72 + .22 * cr, kind='shared')

def plants():
    def blades(sd, cnt, hmax, cols, lean=.16, w=.022, top=False, off=0):
        p = Paint(N); r = seed(sd)
        for k in range(cnt):
            x = r.uniform(.12, .88); h = hmax * r.uniform(.5, 1); L = r.uniform(-lean, lean); c = rgb(cols[int(r.integers(len(cols)))]) * lerp(.62, 1.1, k / cnt); ww = w * r.uniform(.7, 1.2); pts = []; y0 = 1.02 + off
            for j in range(9): t = j / 8; pts.append((x + L * t * t, y0 - h * t, ww * (1 - t ** 1.6)))
            p.col(c).poly([(a - q / 2, b) for a, b, q in pts] + [(a + q / 2, b) for a, b, q in pts[::-1]])
        return p.img()
    def cut(nm, ca, kind='custom', meta=None): c, a = ca; a = (a > .42).astype(np.float32); put(nm, bleed(c, a), a, kind, meta)
    g = (0x8E8E8E, 0xA6A6A6, 0xBDBDBD); cut('short_grass', blades('sg', 46, .8, g, .24, .034)); c, a = blades('tg', 56, 1.75, g, .3, .04); cut('tall_grass_bottom', (c, a)); cut('tall_grass_top', blades('tg', 56, 1.75, g, .3, .04, off=1)); cut('short_dry_grass', blades('dg', 34, .55, (0xB49A5E, 0xC9AF72, 0xDCC58B), .28, .024)); cut('tall_dry_grass', blades('tdg', 44, .92, (0xB49A5E, 0xC9AF72, 0xDCC58B), .28, .024))
    def fern(nm, sc, off=0):
        p = Paint(N); r = seed('fern')
        for k in range(9):
            q = -math.pi / 2 + (k - 4) * .27 + r.uniform(-.08, .08); L = sc * r.uniform(.62, .95); x, y = .5, 1.0 + off; cc = lerp(.52, .76, k / 9); n = 17
            for j in range(n):
                t = j / n; bend = q + (k - 4) * .1 * t; px, py = x + math.cos(bend) * L * t, y + math.sin(bend) * L * t; s = .15 * sc * (1 - t) * (.4 + t * 1.8 if t < .33 else 1)
                for sg in (-1, 1): p.leaf(px, py, s, .014, bend + sg * 1.12, np.array([cc] * 3) * r.uniform(.85, 1.1))
        return p.img()
    cut('fern', fern('fern', .92)); cut('large_fern_bottom', fern('lf', 1.75)); cut('large_fern_top', fern('lf', 1.75, 1))
    def flower(nm, draw, stem=0x5C7C33, h=.62, leafs=2):
        p = Paint(N); r = seed(nm); x1 = .5 + r.uniform(-.04, .04); y1 = 1 - h; p.col(stem).line([(.5, 1), (.49, 1 - h * .5), (x1, y1)], .026)
        for k in range(leafs): p.leaf(.5, 1 - h * (.12 + .2 * k), .24, .035, -math.pi / 2 + (-1) ** k * .8, rgb(stem) * .95)
        draw(p, x1, y1, r); cut(nm, p.img())
    def petals(p, x, y, n, L, w, c0, c1=None, sq=.62, ph=0):
        for k in range(n): q = k * 2 * math.pi / n + ph; p.leaf(x, y, L * (abs(math.cos(q)) + sq * abs(math.sin(q))), w, math.atan2(math.sin(q) * sq, math.cos(q)), rgb(c0) * (.86 + .28 * ((k * 7 % 5) / 5)), None if c1 is None else rgb(c1))
    def poppy(p, x, y, r): petals(p, x, y, 5, .21, .13, 0xA9201A, 0xC93A2A); petals(p, x, y - .02, 4, .13, .09, 0xC02A20, 0xDD4C38, .62, .6); p.col(0x1D1714).oval(x, y - .01, .035, .025)
    def dandelion(p, x, y, r): [petals(p, x, y - .01 * k, 18, .16 - .035 * k, .02, (0xD49A12, 0xE5B21E, 0xF3CB3C)[k], None, .62, k * .3) for k in range(3)]
    def cornflower(p, x, y, r): petals(p, x, y, 9, .19, .04, 0x3A55B8, 0x5C7BDD); petals(p, x, y, 8, .1, .03, 0x4B2F8E, 0x6A4BB4)
    def daisy(p, x, y, r): petals(p, x, y, 14, .2, .028, 0xDAD8D0, 0xF6F4EE); p.col(0xD9A21B).oval(x, y, .055, .04); p.col(0xF0C23C).oval(x - .01, y - .01, .03, .022)
    def tulip(c0, c1):
        def f(p, x, y, r):
            for dx, q in ((-.05, -1.9), (.05, -1.24), (0, -1.571)): p.leaf(x + dx * .4, y + .09, .25, .085, q, rgb(c0), rgb(c1))
        return f
    def orchid(p, x, y, r): petals(p, x, y, 6, .19, .06, 0x2592B8, 0x4FBBDC); p.col(0xF0E6A0).oval(x, y, .03, .025)
    def allium(p, x, y, r):
        for k in range(150): q = r.uniform(0, 6.28); d = .17 * math.sqrt(r.random()); p.col(rgb(0xA86AD0) * r.uniform(.65, 1.2)).oval(x + math.cos(q) * d, y + math.sin(q) * d, .014, .014)
    def bluet(p, x, y, r):
        for dx, dy in ((-.16, .1), (.13, .03), (0, -.04), (.2, .2)): petals(p, x + dx, y + dy, 5, .075, .032, 0xD9DEE6, 0xF4F7FB); p.col(0xE3C04A).oval(x + dx, y + dy, .015, .012)
    def lily(p, x, y, r):
        for k in range(6): q = .5 + .13 * math.sin(k * .5) + .035 * k; yy = y + .02 + k * .065; p.col(0xF2F3EC).oval(q, yy, .038, .035); p.col(0xD5DACB).oval(q, yy + .02, .024, .012)
    for nm, f, h in (('poppy', poppy, .62), ('dandelion', dandelion, .5), ('cornflower', cornflower, .64), ('oxeye_daisy', daisy, .62), ('red_tulip', tulip(0xA81E1E, 0xCB3A34), .6), ('orange_tulip', tulip(0xC96A14, 0xE98B2C), .6), ('white_tulip', tulip(0xCFCFC6, 0xF2F1EA), .6), ('pink_tulip', tulip(0xC9809C, 0xE7A6BC), .6), ('blue_orchid', orchid, .6), ('allium', allium, .72), ('azure_bluet', bluet, .55), ('lily_of_the_valley', lily, .66)): flower(nm, f, h=h)
    p = Paint(N); r = seed('db')
    def twig(x, y, q, L, w, d):
        x2, y2 = x + math.cos(q) * L, y + math.sin(q) * L; p.col(rgb(0x7E5A32) * r.uniform(.7, 1.15)).line([(x, y), (x2, y2)], w)
        if d: [twig(x + (x2 - x) * t, y + (y2 - y) * t, q + s * r.uniform(.4, .9), L * .62, w * .7, d - 1) for t, s in ((.45, 1), (.7, -1), (1, .4))]
    for k in range(5): twig(.5, 1, -math.pi / 2 + (k - 2) * .38, .34, .024, 3)
    cut('dead_bush', p.img())
    p = Paint(N, True); r = seed('vine')
    for k in range(9):
        x = r.random(); pts = [(x + .03 * math.sin(j * .9 + k), j / 10) for j in range(12)]; p.col(np.array([.3, .3, .3])).line(pts, .012)
        for j in range(12): q = r.uniform(.2, 2.9); p.leaf(pts[j][0], pts[j][1], .12, .05, q, np.array([1, 1, 1]) * r.uniform(.42, .68))
    cut('vine', p.img()); p = Paint(N); r = seed('lit')

def workshop():
    """Workbenches, furnaces, storage."""
    oak = WOOD['oak'][0]; P = planks(N, 'ct', oak); yy, xx = np.mgrid[0:N, 0:N] / N; e = np.minimum(np.minimum(xx, 1 - xx), np.minimum(yy, 1 - yy)); top = planks(N, 'ctt', (0x5C3E22, 0x8A6238, 0xAD8450), 5); top = top * (1 - .35 * sm(.05, .035, e))[..., None]; pa = Paint(N); r = seed('ctm')
    for k in range(26): x, y = r.random(2); q = r.uniform(0, 3.1); L = r.uniform(.04, .16); pa.col(0x3A2614, .55).line([(x, y), (x + math.cos(q) * L, y + math.sin(q) * L)], .006)
    pa.col(0x9A9FA3).poly([(.2, .24), (.62, .2), (.63, .27), (.2, .29)]); pa.col(0x6B4022).poly([(.62, .17), (.8, .155), (.81, .3), (.63, .29)]); pa.col(0x7A5230).line([(.3, .8), (.72, .66)], .04); pa.col(0x5E6468).poly([(.69, .58), (.78, .56), (.83, .74), (.74, .77)]); c, a = pa.img(); put('crafting_table_top', lerp(top, c, a[..., None]), kind='custom')
    def bench(sd):
        c = planks(N, sd, oak) * .9; c = c * np.where(yy < .16, 1.12, 1)[..., None] * (1 - .5 * (np.abs(yy - .165) < .012))[..., None]; leg = (xx < .13) | (xx > .87); g = grain(N, sd + 'l', oak, 5, True); c = np.where((leg & (yy > .165))[..., None], g * 1.05, c); return c * (1 - .45 * (((np.abs(xx - .135) < .01) | (np.abs(xx - .865) < .01)) & (yy > .165)))[..., None]
    f = bench('ctf'); pa = Paint(N); pa.col(0x2D2D30).line([(.3, .3), (.3, .36)], .02); pa.col(0x6E4526).line([(.3, .5), (.3, .82)], .035); pa.col(0x8D9296).poly([(.2, .4), (.42, .4), (.42, .5), (.2, .5)]); pa.col(0xA4A9AD).poly([(.56, .4), (.78, .44), (.78, .5), (.56, .7)]); pa.col(0x6E4526).poly([(.54, .32), (.68, .32), (.68, .42), (.54, .42)]); c, a = pa.img(); put('crafting_table_front', lerp(f, c, a[..., None]), kind='custom'); put('crafting_table_side', bench('cts'), kind='custom')
    st = arr(G['stone_bricks'])[0] * .92; put('furnace_side', st); put('furnace_top', plate_edges(rock(N, 'ftop', STONE, 1, .2), N, .06)); 
    def furnace(on):
        c = st.copy(); pa = Paint(N); pa.col(0x141312); pa.poly([(.2, .9), (.2, .62), (.32, .5), (.68, .5), (.8, .62), (.8, .9)]); pa.col(0x1B1A19).poly([(.24, .18), (.76, .18), (.76, .32), (.24, .32)])
        if on:
            r = seed('ff')
            for k in range(60): x = r.uniform(.26, .74); h = r.uniform(.08, .3) * (1 - abs(x - .5) * 2.0); pa.col(ramp(np.array([[k / 60]]), 0x8E1F05, 0xE8650F, 0xFFC23A, 0xFFF0B0)[0, 0], .8).poly([(x - .03, .9), (x + .03, .9), (x + r.uniform(-.02, .02), .9 - h)])
        for k in range(5): pa.col(0x3B3B3E).line([(.28 + k * .11, .56), (.28 + k * .11, .9)], .014)
        c2, a = pa.img(); return lerp(c, c2, a[..., None])
    put('furnace_front', furnace(0), kind='custom'); put('furnace_front_on', furnace(1), kind='custom')
    sh = planks(N, 'bs', oak); pa = Paint(N); r = seed('books')
    for row in (0, 1):
        y0, y1 = .07 + row * .5, .48 + row * .5; pa.col(0x20150C).poly([(.0, y0), (1, y0), (1, y1), (0, y1)]); x = .015
        while x < .97:
            w = r.uniform(.045, .085); h = r.uniform(.28, .385); cc = rgb(int(r.choice([0x6E1F1F, 0x1F3A5C, 0x2F4B2B, 0x7A5A2A, 0x3B2A46, 0x8A8272, 0x4A3322, 0x5E2B3E]))); pa.col(cc).poly([(x, y1 - h), (x + w - .006, y1 - h), (x + w - .006, y1), (x, y1)]); pa.col(cc * 1.4, .6).line([(x + w * .25, y1 - h), (x + w * .25, y1)], .008); pa.col(0xC9A75A, .85).line([(x + .008, y1 - h * .8), (x + w - .014, y1 - h * .8)], .008); pa.col(0xC9A75A, .85).line([(x + .008, y1 - h * .2), (x + w - .014, y1 - h * .2)], .006); x += w
    c, a = pa.img(); put('bookshelf', lerp(sh, c, a[..., None]), kind='custom')
    sp = planks(N, 'brl', WOOD['spruce'][0], 4); v = np.swapaxes(sp, 0, 1) * 1.08; band = (np.abs(yy - .16) < .04) | (np.abs(yy - .84) < .04); put('barrel_side', np.where(band[..., None], metal(N, 'bb', rgb(0x55565A), .08) * shade(np.where(band, 1., 0.), .35)[..., None], v * (.8 + .2 * np.sin(xx * math.pi))[..., None]), kind='custom'); d = np.hypot(xx - .5, yy - .5)
    for nm, k in (('barrel_top', 1), ('barrel_bottom', .9), ('barrel_top_open', .35)): c = sp * k * np.where(e < .07, .7 / k, 1)[..., None]; c = np.where(((np.abs(d - .1) < .012) & (nm == 'barrel_top'))[..., None], rgb(0x2C2C2E), c); put(nm, c)
    hay = planks(N, 'hay', (0x9A7A1C, 0xC9A534, 0xE3C75E), 1, 1.6); hv = noise(N, 'hy', 6, N / 2, .2, 1, 12); hs = ramp(pct(hv), 0x8A6A18, 0xBE992E, 0xE2C65C) * shade(hv, .2)[..., None]; b = (np.abs(xx * 0 + yy - .24) < .035) | (np.abs(yy - .76) < .035); put('hay_block_side', np.where(b[..., None], rgb(0x8A3A22), hs)); hh = noise(N, 'ht', 10, N / 2, .1); put('hay_block_top', ramp(pct(hh), 0x7E6216, 0xBE992E, 0xE8D070) * shade(hh, .25)[..., None])
    w = noise(N, 'pmp', 2, 60, .9, 1, 4); rib = np.abs(np.sin(xx * 5 * math.pi)); pk = ramp(np.clip(.2 + .62 * rib + .06 * w, 0, 1), 0x8A3E08, 0xC96A14, 0xE8912E); put('pumpkin_side', pk); put('pumpkin_top', ramp(np.clip(.25 + .5 * np.abs(np.sin(np.arctan2(yy - .5, xx - .5) * 5)) + .1 * w, 0, 1), 0x8A3E08, 0xC96A14, 0xE8912E)); ml = ramp(np.clip(.5 + .42 * np.sin(xx * 6 * 2 * math.pi + .5 * noise(N, 'ml', 2, 9, 1)), 0, 1), 0x2F5A1C, 0x5B8A2E, 0x9DBB55); put('melon_side', ml); put('melon_top', ml * .95, kind='shared')
    tr = .5 + .5 * np.sin(yy * 2 * math.pi * 2); put('redstone_lamp', plate_edges(ramp(pct(noise(N, 'rl', 2, 30, 1)), 0x4A2412, 0x6E3A1E, 0x8E5430), N, .06)); put('redstone_lamp_on', plate_edges(ramp(pct(noise(N, 'rl', 2, 30, 1)), 0xC98A3C, 0xF0C070, 0xFFECC0), N, .06, 1.05, .8))

def write(dst, size, names):
    os.makedirs(f'{dst}/assets/minecraft/textures/block', exist_ok=True); tot = 0
    for k, im in G.items():
        if k not in names: print('not a vanilla texture:', k); continue
        s = im.width * size // N if im.width >= N else im.width * (1 if size == N else 1); s = max(32, s) if size == 64 and im.height > im.width else s
        if s != im.width:
            c, a = arr(im); hs = im.height * s // im.width; al = Image.fromarray((a * 255).astype(np.uint8)).resize((s, hs), Image.BOX); co = im.convert('RGB').resize((s, hs), Image.BOX); hard = set(np.unique((a * 255).astype(np.uint8))) <= {0, 255}
            if hard: al = al.point(lambda v: 255 if v > 110 else 0)
            im = co.convert('RGBA'); im.putalpha(al)
        if np.asarray(im)[..., 3].min() == 255: im = im.convert('RGB')
        f = f'{dst}/assets/minecraft/textures/block/{k}.png'; im.save(f); tot += os.path.getsize(f)
        if k in MCMETA: json.dump(MCMETA[k], open(f + '.mcmeta', 'w'))
    import vanilla_pack2 as P2
    os.makedirs(f'{dst}/assets/minecraft/textures/item', exist_ok=True); known = set(open(os.path.join(os.path.dirname(__file__), '../../asset-coverage/vanilla_item_textures.txt')).read().split())
    for k, im in P2.ITEMS.items():
        if k not in known: print('not a vanilla item:', k); continue
        f = f'{dst}/assets/minecraft/textures/item/{k}.png'; im.save(f); tot += os.path.getsize(f)
    # soft round sprites for snowflakes, smoke and breath
    os.makedirs(f'{dst}/assets/minecraft/textures/particle', exist_ok=True); yy, xx = np.mgrid[0:32, 0:32] / 32 + 1 / 64 - .5
    for k in range(8): r = .07 + .03 * k; d = np.hypot(xx, yy) / r; w = 1 + .16 * noise(32, ('pt', k), 2, 6, 1) * (k > 3); a = np.clip(1.25 - d * w, 0, 1) ** 1.3; out(np.ones((32, 32, 3)), a).save(f'{dst}/assets/minecraft/textures/particle/generic_{k}.png')
    json.dump({'pack': {'description': f'RealityCraft realistic materials, {size}x', 'min_format': 100, 'max_format': 9999}}, open(f'{dst}/pack.mcmeta', 'w'), indent=1); print(dst, len(G), 'textures', tot // 1024, 'KB')

def generate(): wood(); leaves(); rocks(ground()); metals(); dyed(); liquids(); plants(); workshop()
if __name__ == '__main__':
    sys.modules['vanilla_pack'] = sys.modules['__main__']; import vanilla_pack2
    root = os.path.abspath(os.path.join(os.path.dirname(__file__), '../..')); names = set(open(os.path.join(root, 'asset-coverage/vanilla_block_textures.txt')).read().split()); generate(); vanilla_pack2.generate()
    for s in (64, 128): write(f'{root}/src/main/resources/resourcepacks/realitycraft_materials_{s}', s, names)
    os.makedirs(root + '/build', exist_ok=True); json.dump(sorted(vanilla_pack2.ITEMS), open(root + '/asset-coverage/item_textures_done.json', 'w'), indent=0); json.dump(KIND, open(root + '/asset-coverage/block_texture_kinds.json', 'w'), indent=0, sort_keys=True)
    if len(sys.argv) > 1:
        want = sys.argv[2:] or list(G); cols = 12; S = 128; sh = Image.new('RGB', (cols * S, -(-len(want) // cols) * S), (120, 130, 140))
        for i, k in enumerate(want): im = G[k]; im = im.crop((0, 0, im.width, im.width)).resize((S, S)); sh.paste(im, (i % cols * S, i // cols * S), im)
        sh.save(sys.argv[1])
