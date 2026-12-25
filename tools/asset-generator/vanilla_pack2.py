"""Second set of vanilla replacements: doors, crops, corals, rails, chiselled stone, tall plants, workstations, and item icons.
Drawn from scratch like everything else; no game file is read."""
import math
from tex import *
import vanilla_pack as V
from vanilla_pack import N, DYE, WOOD, STONE, ROCKS, G, put
ITEMS = {}; MASK = {}
yy, xx = (np.mgrid[0:N, 0:N] + .5) / N; EDGE = np.minimum(np.minimum(xx, 1 - xx), np.minimum(yy, 1 - yy)); RD = np.hypot(xx - .5, yy - .5)
def tone(h, k): return np.clip(rgb(h) * k, 0, 1) if isinstance(h, int) else np.clip(np.asarray(h) * k, 0, 1)
def cut(nm, p, kind='custom', th=.42): c, a = p.img(); a = (a > th).astype(np.float32); put(nm, bleed(c, a), a, kind)
def over(base, p): c, a = p.img(); return lerp(base, c, a[..., None])
def framed(c, w=.06): return plate_edges(c, N, w, 1.18, .62)
COPPER = dict(copper=(0x8E4A32, 0xC0704F, 0xE09A76), exposed_copper=(0x7A5A4A, 0xA47E68, 0xC2A088), weathered_copper=(0x3E6A58, 0x5F9478, 0x86B496), oxidized_copper=(0x2E7060, 0x4FA08A, 0x7CC4AA))

def doors():
    def leaf_door(w, cols, glass, metalc=None):
        P = np.swapaxes(planks(N, w + 'door', cols, 4), 0, 1) if metalc is None else metalc
        for half in ('top', 'bottom'):
            c = P * (.92 if half == 'bottom' else 1); a = np.ones((N, N), np.float32); fr = (xx < .13) | (xx > .87) | ((yy < .1) if half == 'top' else (yy > .88))
            g = grain(N, w + half, cols, 5, True) if metalc is None else metalc; c = np.where(fr[..., None], g * 1.08, c)
            panels = [(.22, .16, .78, .52), (.22, .62, .78, .94)] if half == 'top' else [(.22, .08, .78, .42), (.22, .52, .78, .82)]
            for i, (x0, y0, x1, y1) in enumerate(panels):
                d = np.minimum(np.minimum(xx - x0, x1 - xx), np.minimum(yy - y0, y1 - yy)); inn = d > 0; rim = inn & (d < .03)
                if glass and half == 'top' and i == 0:
                    bar = (np.abs(xx - .5) < .022) | (np.abs(yy - (y0 + y1) / 2) < .022); hole = inn & (d > .03) & ~bar; a[hole] = 0 if glass == 1 else a[hole]
                    if glass == 2: c = np.where(hole[..., None], rgb(0xE8E2D2) * (.95 + .05 * noise(N, w + 'pap', 4, 40, .8))[..., None], c)
                    c = np.where((inn & ~hole)[..., None], c * .82, c)
                else: c = np.where(inn[..., None], c * lerp(.86, 1.04, sm(.05, .09, d))[..., None], c); 
                c = np.where(rim[..., None], c * np.where((xx - x0 < .03) | (yy - y0 < .03), .55, 1.22)[..., None], c)
            p = Paint(N)
            if half == 'bottom': p.col(0x2A2826).oval(.8, .05, .035, .035); p.col(0xB9A46A if metalc is None else 0xDADDE0).oval(.795, .042, .026, .026); p.col(0xFFF6D8, .8).oval(.788, .034, .009, .009)
            for y in ((.2,) if half == 'top' else (.75,)): p.col(0x2C2A28).poly([(0, y - .035), (.16, y - .03), (.16, y + .03), (0, y + .035)]); p.col(0x5E5B57).oval(.05, y, .012, .012); p.col(0x5E5B57).oval(.12, y, .012, .012)
            put(f'{w}_door_{half}', over(c, p), a, 'custom')
    def trap(w, cols, metalc=None):
        P = planks(N, w + 'trap', cols, 4) if metalc is None else metalc; c = P * (.72 + .28 * sm(.0, .2, EDGE))[..., None]; a = np.ones((N, N), np.float32); fr = EDGE < .14; g = (grain(N, w + 'tf', cols, 5) if metalc is None else metalc) * 1.1; c = np.where(fr[..., None], g, c); cr = (np.abs(xx - .5) < .06) | (np.abs(yy - .5) < .06); c = np.where((cr & ~fr)[..., None], g * .98, c)
        if w in ('oak', 'jungle', 'acacia', 'cherry', 'iron', 'copper', 'exposed_copper', 'weathered_copper', 'oxidized_copper', 'warped', 'pale_oak'): a[~fr & ~cr & (np.minimum(np.abs(xx - .5) - .06, np.abs(yy - .5) - .06) > .03) & (EDGE > .19)] = 0
        c = c * (1 - .4 * ((np.abs(EDGE - .14) < .012)))[..., None]; p = Paint(N); [(p.col(0x2B2927).poly([(x - .05, .0), (x + .05, .0), (x + .05, .16), (x - .05, .16)]), p.col(0x6A6762).oval(x, .08, .014, .014)) for x in (.24, .76)]; put(f'{w}_trapdoor', over(c, p), a, 'custom')
    for w, (cols, _) in WOOD.items(): leaf_door(w, cols, {'dark_oak': 0, 'spruce': 0, 'cherry': 2, 'birch': 2, 'bamboo': 2, 'pale_oak': 2, 'crimson': 0}.get(w, 1)); trap(w, cols)
    for w, col in [('iron', (0x8E9296, 0xBFC4C8, 0xDDE1E4))] + list(COPPER.items()): m = metal(N, w + 'dr', rgb(col[1]), .05, .6, .09); leaf_door(w, col, 1, m); trap(w, col, m)

def glazed():
    r0 = dict(white=(0xF3F1EA, 0x5C9CC4, 0xDDB02C), orange=(0x4A8FA8, 0xD8782A, 0xF2EFE6), magenta=(0xA8428F, 0xE6B8DA, 0xF6EEF4), light_blue=(0x5C9CC4, 0xF2F6F9, 0x2B5F98), yellow=(0xE5BC3A, 0x9A5A1E, 0xFBF1CE), lime=(0x7DB332, 0xF2F6DE, 0x3E6A1E), pink=(0xE39DB4, 0xFBF0F3, 0xB0486E), gray=(0x54595E, 0xC7CBCE, 0x2B2E31), light_gray=(0xB6B5AE, 0x5C9CC4, 0xF2F1EC), cyan=(0x2A8C94, 0x1B3E48, 0xE8F2F1), purple=(0x6C3492, 0x1E1030, 0xD5B6E8), blue=(0x2F3E8E, 0xE8ECF6, 0x7FA0DA), brown=(0x7A5232, 0xCFA878, 0x2F6A70), green=(0x5B7A2C, 0xEFEBD2, 0x2C3F18), red=(0xB0322C, 0xF3D9C9, 0x5A1210), black=(0x24252A, 0xB0322C, 0x6A6C74))
    for d, (a, b_, c_) in r0.items():
        s = seed('gz' + d); k = int(s.integers(3)); q = np.hypot(xx, yy); v = np.arctan2(yy, xx); base = np.ones((N, N, 3), np.float32) * rgb(a); B, C = rgb(b_), rgb(c_)
        m1 = (np.abs(q - .92) < .06) | (np.abs(q - .36) < .035); m2 = (np.abs(q - .64) < .1 + .06 * np.sin(v * (6 + 2 * k))); m3 = (np.hypot(xx - 1, yy - 1) < .3 + .04 * np.sin(np.arctan2(yy - 1, xx - 1) * 16)); m4 = np.hypot(xx - .46, yy - .46) < .07; m5 = np.hypot(xx, yy) < .2; dm = np.abs(xx - .5) + np.abs(yy - .5)
        c = np.where(m2[..., None], B, base); c = np.where(m1[..., None], C, c); c = np.where(m3[..., None], C, c); c = np.where((np.hypot(xx - 1, yy - 1) < .17)[..., None], B, c); c = np.where(m4[..., None], rgb(a), c); c = np.where(m5[..., None], B, c); c = np.where((np.hypot(xx, yy) < .1)[..., None], C, c)
        if k == 1: c = np.where(((np.abs(dm - .5) < .03))[..., None], C, c)
        h = noise(N, 'gzh' + d, 1, 14, 1.4); gl = np.exp(-((xx + yy - .62) / .09) ** 2) * .13; crk = 1 - sm(0, .02, np.abs(noise(N, 'gzc' + d, 2, 14, 1.1))); c = c * (1 + .04 * h - .1 * crk)[..., None] + gl[..., None]; put(d + '_glazed_terracotta', c * (1 - .28 * sm(.018, .0, EDGE))[..., None], kind='custom')

def crops():
    def stalks(nm, n, h, cols, ear=None, w=.022):
        p = Paint(N); r = seed(nm[:5])
        for k in range(n):
            x = .06 + .88 * (k * .618 % 1); hh = h * r.uniform(.78, 1.05); L = r.uniform(-.07, .07); c = rgb(cols[k % len(cols)]) * r.uniform(.8, 1.12); p.col(c).line([(x, 1.02), (x + L * .4, 1 - hh * .6), (x + L, 1 - hh)], w * r.uniform(.6, 1))
            if h > .3: p.leaf(x + L * .3, 1 - hh * .5, .2 * h, .02, -math.pi / 2 + (1 if k % 2 else -1) * .7, c)
            if ear: ear(p, x + L, 1 - hh, r, k)
        cut(nm, p)
    def wheat_ear(c, s):
        def f(p, x, y, r, k):
            for j in range(7): [p.leaf(x, y + j * .03 * s, .075 * s, .02 * s, -math.pi / 2 + sg * .55, rgb(c) * r.uniform(.85, 1.15)) for sg in (-1, 1)]
            p.col(rgb(c) * 1.1).line([(x, y), (x + r.uniform(-.03, .03), y - .1 * s)], .006)
        return f
    gr, yl = (0x3F7A22, 0x57952E, 0x6FA83A), (0xB58F35, 0xCDA848, 0xDDBC62)
    for i in range(8): t = i / 7; stalks(f'wheat_stage{i}', 10 + i * 3, .14 + .74 * t, [lerp(rgb(a), rgb(b_), sm(.62, 1, t)) for a, b_ in zip(gr, yl)], wheat_ear(0x7FA83E if i < 7 else 0xD9B24E, .5 + .5 * t) if i > 4 else None)
    def rooty(name, leafc, root=None, wide=.05):
        for i in range(4):
            p = Paint(N); r = seed(name); t = (i + 1) / 4
            for q in range(4):
                bx = .15 + q * .235
                if i == 3 and root: root(p, bx, r)
                for k in range(6): p.leaf(bx, .95, (.12 + .34 * t) * r.uniform(.75, 1.1), wide * (.5 + .5 * t), -math.pi / 2 + (k - 2.5) * .28, rgb(leafc[k % len(leafc)]) * r.uniform(.8, 1.12))
            cut(f'{name}_stage{i}', p)
    rooty('carrots', (0x3E7E24, 0x5A9A32, 0x2F661C), lambda p, x, r: (p.col(0xD9741C).poly([(x - .05, .9), (x + .05, .9), (x + .02, 1.02), (x - .02, 1.02)]), p.col(0xF09A3C).line([(x - .02, .91), (x - .01, .99)], .012)), .022)
    rooty('potatoes', (0x44762C, 0x5B8E3A, 0x356022), lambda p, x, r: (p.col(0xB98F4E).oval(x, .97, .055, .04), p.col(0xD6B074).oval(x - .015, .955, .025, .015)))
    rooty('beetroots', (0x4C8030, 0x6A2434, 0x5E9238), lambda p, x, r: (p.col(0x7E1D36).oval(x, .96, .06, .055), p.col(0xB0405C).oval(x - .015, .94, .022, .018)), .036)
    for i in range(3):
        p = Paint(N); r = seed('wart')
        for k in range(5 + i * 4): x = .1 + .8 * (k * .618 % 1); h = (.18 + .22 * i) * r.uniform(.7, 1.1); p.col(0x5E1418).line([(x, 1.01), (x, 1 - h)], .03); [p.col(rgb(0x9A2226) * r.uniform(.7, 1.25)).oval(x + r.uniform(-.045, .045), 1 - h + r.uniform(-.04, .05), .035, .03) for _ in range(5 + 2 * i)]
        cut(f'nether_wart_stage{i}', p)
    for i in range(4):
        p = Paint(N, False); r = seed('sberry'); n = (14, 34, 60, 60)[i]; h = (.35, .62, .85, .85)[i]
        for k in range(n): x = .5 + r.uniform(-.42, .42) * (.5 + .5 * h); y = 1 - r.uniform(.02, h); p.leaf(x, y, .13, .045, r.uniform(-3, 0), rgb((0x2F5A24, 0x3F7030, 0x255019)[k % 3]) * r.uniform(.8, 1.15))
        if i > 1: [(p.col(0x9E1420).oval(*q, .032, .032), p.col(0xF06A6A).oval(q[0] - .009, q[1] - .01, .009, .009)) for q in [(.5 + r.uniform(-.36, .36), 1 - r.uniform(.15, .75)) for _ in range(6 if i == 2 else 15)]]
        cut(f'sweet_berry_bush_stage{i}', p)

def nature():
    def sap(w, leafc, kind='round'):
        p = Paint(N); r = seed('sap' + w); bk = WOOD[w][1][1] if w in WOOD and WOOD[w][1] else 0xCFC8BA; p.col(bk).line([(.5, 1.02), (.49, .7), (.52, .38)], .045); [p.col(bk).line([(.5, y), (.5 + s * .2, y - .17)], .022) for y, s in ((.78, 1), (.68, -1), (.55, 1))]
        for k in range(80):
            q = r.uniform(0, 6.28); d = math.sqrt(r.random()); x, y = (.5 + .36 * d * math.cos(q), .38 + .31 * d * math.sin(q)); c = rgb(leafc[k % len(leafc)]) * lerp(.68, 1.14, k / 80)
            if kind == 'pine': y = .06 + .72 * r.random(); x = .5 + r.uniform(-1, 1) * (.06 + .42 * (y - .06) / .72); [p.col(c * r.uniform(.8, 1.15)).line([(x, y), (x + math.cos(a) * .07, y + math.sin(a) * .07)], .012) for a in np.linspace(.2, 2.9, 5)]
            else: p.leaf(x, y, .15, .05, r.uniform(0, 6.28), c)
        cut(w + '_sapling', p)
    for w, c in dict(oak=(0x4A7A2A, 0x5F9438, 0x3A6420), birch=(0x6E9A3E, 0x86B152, 0x587F30), jungle=(0x3A7A1E, 0x4F9A2C, 0x2C6216), acacia=(0x6E8A2A, 0x86A23A, 0x586F20), dark_oak=(0x31591E, 0x42702A, 0x254716), cherry=(0xE3A5BA, 0xF2C6D4, 0xCC809A), pale_oak=(0x8A9388, 0xA3AB9F, 0x727B70), poplar=(0xC8A030, 0xDDB848, 0x9A8A2A)).items(): sap(w, c)
    sap('spruce', (0x2C4F30, 0x3A6640, 0x21402A), 'pine')
    def shroom(nm, cap, spots):
        p = Paint(N); p.col(0xD9CDB6).poly([(.44, 1.02), (.46, .62), (.55, .62), (.57, 1.02)]); p.col(0xB9A98C).line([(.55, .64), (.56, 1)], .02); p.col(tone(cap, .55)).oval(.5, .62, .25, .06); [p.col(tone(cap, .8 + .3 * t)).oval(.5 - .02 * t, .53 - .05 * t, .26 * (1 - .55 * t), .17 * (1 - .5 * t)) for t in (0, .35, .7)]
        if spots: [p.col(0xF4EEE2).oval(x, y, s, s * .75) for x, y, s in ((.38, .52, .035), (.55, .44, .04), (.64, .55, .03), (.47, .58, .025))]
        cut(nm, p)
    shroom('red_mushroom', 0xB3201C, 1); shroom('brown_mushroom', 0x94694A, 0)
    for nm, h in (('red_mushroom_block', 0xB3201C), ('brown_mushroom_block', 0x94694A)):
        c = np.ones((N, N, 3), np.float32) * rgb(h) * (1 + .07 * noise(N, nm, 1, 50, 1.1))[..., None]
        if 'red' in nm: f1, f2, i = cells(N, 9, nm); c = lerp(c, rgb(0xE9E1D2) * np.ones(3), sm(15, 12, f1)[..., None])
        put(nm, c * shade(noise(N, nm + 'h', 2, 40, .9), .05)[..., None], kind='custom')
    g = noise(N, 'stm', 4, 60, .7, 1, 9); put('mushroom_stem', ramp(pct(g), 0xC2B8A4, 0xD8D0BE, 0xE9E3D4) * shade(g, .07)[..., None]); g = noise(N, 'pore', 8, 64, .3); put('mushroom_block_inside', ramp(pct(g), 0xA88A62, 0xC6A97E, 0xDBC29A) * shade(g, .13)[..., None])
    CO = dict(tube=0x2F56C8, brain=0xC85A92, bubble=0x9A2C9A, fire=0xB3252E, horn=0xD0BC3C)
    for w, h in CO.items():
        for dead in (0, 1):
            pre = 'dead_' if dead else ''; col = rgb(0x837C77) if dead else rgb(h); r = seed('cor' + w)
            if w == 'brain': q = np.sin(noise(N, 'brn', 2, 12, 1.2) * 5.5); 
            elif w in ('tube', 'bubble'): f1, f2, _ = cells(N, 46 if w == 'tube' else 26, 'cb' + w); q = sm(0, 7, f1) * 2 - 1 if w == 'tube' else 1 - f1 / 11
            else: q = noise(N, 'cq' + w, 3, 30, .8, 1, 1.6) * .8
            put(f'{pre}{w}_coral_block', col * np.clip(.78 + .24 * q, .35, 1.4)[..., None] * shade(q, .22)[..., None] * grit(N, w, .04), kind='custom')
            for fan in ('', '_fan'):
                p = Paint(N); r = seed('co' + w + fan)
                def br(x, y, a, L, wd, d):
                    x2, y2 = x + math.cos(a) * L, y + math.sin(a) * L; p.col(tone(col, r.uniform(.72, 1.2))).line([(x, y), (x2, y2)], wd)
                    if w in ('bubble', 'tube') or d == 0: p.col(tone(col, 1.3)).oval(x2, y2, wd * .8, wd * .8)
                    if d: [br(x + (x2 - x) * t, y + (y2 - y) * t, a + s * r.uniform(.35, .75), L * .72, wd * .78, d - 1) for t, s in ((.6, 1), (.8, -1), (1, .2))]
                if fan: [br(.5, .5, k * math.pi / 5 + .2, .2, .035, 2) for k in range(10)]
                else: [br(.5 + (k - 1.5) * .09, 1.02, -math.pi / 2 + (k - 1.5) * .34, .3, .06 if w != 'fire' else .04, 3) for k in range(4)]
                cut(f'{pre}{w}_coral{fan}', p)
    def vine(nm, cols, n=5, leafc=None, dots=None, tip=False):
        p = Paint(N, not tip); r = seed(nm.replace('_plant', '').replace('_lit', ''))
        for k in range(n):
            x = .14 + .72 * k / max(1, n - 1); end = r.uniform(.55, .95) if tip else 1.0; pts = [(x + .035 * math.sin(j * math.pi / 5 + k * 2), end * j / 10) for j in range(11)]; p.col(cols[k % len(cols)]).line(pts, .028)
            for j in range(1, 10): [p.leaf(pts[j][0], pts[j][1], .11, .036, 1.57 + s * r.uniform(.6, 1.2), rgb((leafc or cols)[j % len(leafc or cols)]) * r.uniform(.8, 1.2)) for s in (-1, 1)]
            if dots: [(p.col(tone(dots, .8)).oval(pts[j][0] + r.uniform(-.05, .05), pts[j][1], .05, .055), p.col(tone(dots, 1.2)).oval(pts[j][0], pts[j][1] - .012, .024, .026)) for j in (3, 7)]
        cut(nm, p)
    red, teal, grn = (0x7E1418, 0x9E2226, 0x5E0E12), (0x146C62, 0x1F8C7E, 0x0F5048), (0x4C6E26, 0x60862F, 0x3B591C)
    for a, c in (('weeping_vines', red), ('twisting_vines', teal)): vine(a, c, 4, None, None, True); vine(a + '_plant', c, 4)
    vine('cave_vines', grn, 4, None, None, True); vine('cave_vines_plant', grn, 4); vine('cave_vines_lit', grn, 4, None, 0xE8962A, True); vine('cave_vines_plant_lit', grn, 4, None, 0xE8962A); vine('hanging_roots', (0x9A7458, 0xB48E70, 0x7E5C44), 7, None, None, True); vine('pale_hanging_moss', (0x8A9388, 0xA3AB9F), 6); vine('pale_hanging_moss_tip', (0x8A9388, 0xA3AB9F), 6, None, None, True)
    p = Paint(N); r = seed('cane')
    for x, h in ((.2, 1.0), (.44, 1.0), (.66, 1.0), (.86, 1.0)):
        p.col(0x6E9A48).line([(x, 1.01), (x, -.01)], .085); p.col(0x9CC26E).line([(x - .018, 1), (x - .018, 0)], .02); [p.col(0x4E7430).line([(x - .042, y), (x + .042, y)], .014) for y in (.16, .4, .64, .88)]; [p.leaf(x, y, .3, .03, -math.pi / 2 + s * .75, rgb(0x5E8C3A)) for y, s in ((.42, 1), (.9, -1))]
    cut('sugar_cane', p); p = Paint(N); p.col(0x3B6E2A); p.poly([(.5 + .44 * math.cos(t), .5 + .44 * math.sin(t)) for t in np.linspace(.35, 6.0, 50)] + [(.5, .5)]); [p.col(0x6E9E4C).line([(.5, .5), (.5 + .4 * math.cos(t), .5 + .4 * math.sin(t))], .01) for t in np.linspace(.5, 5.85, 13)]; c, a = p.img(); a = (a > .5).astype(np.float32); gy = c.mean(-1, keepdims=True); put('lily_pad', bleed(gy * 1.7 * np.ones(3), a), a, 'custom')
    p = Paint(N); r = seed('web'); [p.col(0xE8EBEE).line([(.5, .5), (.5 + .7 * math.cos(q), .5 + .7 * math.sin(q))], .012) for q in np.linspace(0, 6.28, 13)[:-1]]
    for k in range(1, 8): p.col(0xDDE2E6).line([(.5 + (k * .075 + (.0 if j % 2 else -.012)) * math.cos(j * math.pi / 12), .5 + (k * .075 + (.0 if j % 2 else -.012)) * math.sin(j * math.pi / 12)) for j in range(25)], .009)
    cut('cobweb', p, th=.3)
    def tall(nm, top, bot, extra=None):
        for half, off in (('bottom', 0), ('top', 1)):
            p = Paint(N); r = seed(nm); H = 1.72
            for k in range(6): x = .5 + (k - 2.5) * .06; p.col(0x4B6E2C).line([(x, 1.02 + off), (.5 + (k - 2.5) * .12, 1 - H * .85 + off)], .022)
            for k in range(70): t = r.random(); y = 1 - H * (.06 + .8 * t) + off; p.leaf(.5 + r.uniform(-.34, .34) * (1 - .25 * t), y, .15, .05, r.uniform(-3, 0), rgb((0x3E6E28, 0x528838, 0x2F5A1E)[k % 3]) * r.uniform(.82, 1.15))
            top(p, off, H, r); cut(f'{nm}_{half}', p)
    def rose(p, off, H, r):
        for k in range(9): x, y = .5 + .33 * math.sin(k * 2.4), 1 - H * (.35 + .062 * k) + off; [p.col(tone(0xB01A22, .7 + .16 * j)).oval(x - .006 * j, y - .006 * j, .085 * (1 - j * .22), .075 * (1 - j * .22)) for j in range(4)]
    def peony(p, off, H, r):
        for k in range(7): x, y = .5 + .3 * math.sin(k * 2.6), 1 - H * (.45 + .072 * k) + off; [p.leaf(x, y, .1, .045, q, rgb(0xE0A6C6) * r.uniform(.88, 1.12)) for q in np.linspace(0, 6.28, 12)[:-1]]; p.col(0xF4D9E6).oval(x, y, .035, .03)
    def lilac(p, off, H, r):
        for k in range(6):
            x, y = .5 + .28 * math.sin(k * 2.2), 1 - H * (.55 + .07 * k) + off
            for j in range(60): t = r.random(); p.col(rgb(0xB48ACB) * r.uniform(.75, 1.22)).oval(x + r.uniform(-.08, .08) * (1 - t), y + .1 - .26 * t, .016, .016)
    tall('rose_bush', rose, None); tall('peony', peony, None); tall('lilac', lilac, None)
    for half in ('bottom', 'top'):
        p = Paint(N); off = 0 if half == 'bottom' else 1; p.col(0x5B7E30).line([(.5, 1.02 + off), (.5, -.3 + off if off else -.02)], .05); r = seed('sunf'); [p.leaf(.5, y + off, .34, .09, -math.pi / 2 + s * 1.05, rgb(0x4E7E2C)) for y, s in ((.85, 1), (.62, -1), (.36, 1), (.1, -1), (-.14, 1))]; cut(f'sunflower_{half}', p)
    p = Paint(N); r = seed('sunface'); [p.leaf(.5, .5, .46, .07, q + .1 * (k % 2), rgb((0xE3A51C, 0xF2BE34)[k % 2]) * r.uniform(.9, 1.1)) for k, q in enumerate(np.linspace(0, 6.28, 27)[:-1])]; p.col(0x4A2E14).oval(.5, .5, .23, .23); [p.col(rgb(0x8A5E2C) * r.uniform(.7, 1.3)).oval(.5 + .22 * math.sqrt(k / 160) * math.cos(k * 2.4), .5 + .22 * math.sqrt(k / 160) * math.sin(k * 2.4), .009, .009) for k in range(160)]; cut('sunflower_front', p)
    p = Paint(N); [p.leaf(.5, .5, .46, .07, q, rgb(0xC98F18)) for q in np.linspace(0, 6.28, 27)[:-1]]; [p.leaf(.5, .5, .27, .07, q, rgb(0x4E7E2C)) for q in np.linspace(0, 6.28, 13)[:-1]]; cut('sunflower_back', p)
    def small(nm, stem, draw, h=.6):
        p = Paint(N); r = seed(nm); p.col(stem).line([(.5, 1.02), (.5, 1 - h)], .028); [p.leaf(.5, 1 - h * t, .2, .04, -math.pi / 2 + s * .9, rgb(stem) * 1.1) for t, s in ((.2, 1), (.42, -1))]; draw(p, .5, 1 - h, r); cut(nm, p)
    ring = lambda c, n, L, w, mid: lambda p, x, y, r: ([p.leaf(x, y, L, w, q, rgb(c) * r.uniform(.82, 1.15)) for q in np.linspace(0, 6.28, n + 1)[:-1]], p.col(mid).oval(x, y, .045, .04))
    small('wither_rose', 0x2F3A22, ring(0x241F22, 9, .17, .07, 0x4A4046)); small('torchflower', 0x3E6E4A, lambda p, x, y, r: [p.leaf(x, y + .06, .3 - .05 * k, .08 - .012 * k, -1.57 + s * .32 * (3 - k) / 3, rgb((0xB5401C, 0xE8801E, 0xF7C23C)[k])) for k in range(3) for s in (-1, 0, 1)])
    small('open_eyeblossom', 0x5E6A5E, ring(0xC9CCC6, 8, .19, .07, 0xF08A24)); small('closed_eyeblossom', 0x5E6A5E, lambda p, x, y, r: [p.leaf(x, y + .1, .24, .07, -1.57 + s * .22, rgb(0x8E948C)) for s in (-1, 0, 1)]); small('golden_dandelion', 0x5C7C33, ring(0xF0C63A, 20, .15, .025, 0xFFE78A), .5)
    def shrub(nm, cols, n=80, dots=None, rad=.4):
        p = Paint(N); r = seed(nm); [p.col(0x5A4630).line([(.5, 1.02), (.5 + s * .25, .55)], .018) for s in (-1, -.3, .4, 1)]
        for k in range(n): q = r.uniform(0, 6.28); d = math.sqrt(r.random()); p.leaf(.5 + rad * d * math.cos(q), .66 + .3 * d * math.sin(q), .12, .04, r.uniform(0, 6.28), rgb(cols[k % len(cols)]) * lerp(.65, 1.15, k / n))
        if dots: [p.col(dots).oval(.5 + r.uniform(-.36, .36), .62 + r.uniform(-.24, .24), .018, .018) for _ in range(12)]
        cut(nm, p)
    shrub('firefly_bush', (0x4E6A2C, 0x64823A, 0x3C5422), dots=0xF6E27A); shrub('red_shrub', (0x9A2E22, 0xB8462E, 0x7A2018)); p = Paint(N); r = seed('bush'); [p.leaf(.5 + r.uniform(-.38, .38), .7 + r.uniform(-.24, .28), .13, .045, r.uniform(0, 6.28), np.ones(3) * lerp(.4, .72, k / 90)) for k in range(90)]; cut('bush', p)
    def rootsy(nm, cols):
        p = Paint(N); r = seed(nm); [p.leaf(.5 + r.uniform(-.3, .3), 1.0, r.uniform(.3, .75), .035, -1.57 + r.uniform(-.5, .5), rgb(cols[k % len(cols)]) * r.uniform(.75, 1.15)) for k in range(26)]; cut(nm, p)
    rootsy('crimson_roots', (0x7E1016, 0x9E2428, 0xA8542E)); rootsy('warped_roots', (0x147A72, 0x1F968A, 0x0E5650)); p = Paint(N); r = seed('nsp'); [p.leaf(r.uniform(.08, .92), 1.0, r.uniform(.12, .3), .02, -1.57 + r.uniform(-.4, .4), rgb(0x1F968A) * r.uniform(.75, 1.2)) for _ in range(44)]; cut('nether_sprouts', p); shroom('crimson_fungus', 0x9A1E22, 0); shroom('warped_fungus', 0x168C80, 0)

def rails():
    def rail(nm, corner=False, third=None, lamp=None):
        p = Paint(N); r = seed('rail'); wood_, dark = 0x7A5A38, 0x4E3820
        if corner:
            for k in range(5): q = math.pi + (k + .5) * math.pi / 10; a, b_ = (1 + .13 * math.cos(q), 1 + .13 * math.sin(q)), (1 + .87 * math.cos(q), 1 + .87 * math.sin(q)); p.col(dark).line([a, b_], .11); p.col(wood_).line([a, b_], .085)
            for R in (.25, .75): pts = [(1 + R * math.cos(q), 1 + R * math.sin(q)) for q in np.linspace(math.pi, 1.5 * math.pi, 24)]; p.col(0x4C4E52).line(pts, .075); p.col(0xA9ADB2).line(pts, .045); p.col(0xE4E7EA).line(pts, .014)
        else:
            for y in (.12, .37, .62, .87): p.col(dark).poly([(.07, y - .055), (.93, y - .055), (.93, y + .06), (.07, y + .06)]); p.col(wood_).poly([(.08, y - .05), (.92, y - .05), (.92, y + .04), (.08, y + .04)]); p.col(0x9A7A52, .7).line([(.12, y - .02), (.88, y - .015)], .01)
            for x in (.22, .78): c = 0xD9A93F if third == 'gold' else 0xA9ADB2; p.col(tone(c, .5)).line([(x, -.02), (x, 1.02)], .09); p.col(c).line([(x, -.02), (x, 1.02)], .06); p.col(tone(c, 1.4)).line([(x - .012, -.02), (x - .012, 1.02)], .014)
            if third: p.col(0x33302E).line([(.5, -.02), (.5, 1.02)], .1); p.col(lamp).line([(.5, -.02), (.5, 1.02)], .055)
            if third == 'plate': p.col(0x55585C).poly([(.33, .28), (.67, .28), (.67, .72), (.33, .72)]); p.col(lamp).oval(.5, .5, .08, .08)
        cut(nm, p)
    rail('rail'); rail('rail_corner', True); rail('powered_rail', third='gold', lamp=0x5A1410); rail('powered_rail_on', third='gold', lamp=0xFF3A28); rail('activator_rail', third='act', lamp=0x5A1410); rail('activator_rail_on', third='act', lamp=0xFF3A28); rail('detector_rail', third='plate', lamp=0x5A1410); rail('detector_rail_on', third='plate', lamp=0xFF3A28)
    p = Paint(N); 
    for y in (.1, .35, .6, .85): p.col(0x5E4426).poly([(.1, y - .05), (.9, y - .05), (.9, y + .06), (.1, y + .06)]); p.col(0xA98350).poly([(.1, y - .05), (.9, y - .05), (.9, y + .03), (.1, y + .03)])
    for x in (.19, .81): p.col(0x5E4426).line([(x + .012, -.02), (x + .012, 1.02)], .12); p.col(0xB8915C).line([(x, -.02), (x, 1.02)], .095); p.col(0xD6B480, .7).line([(x - .025, -.02), (x - .025, 1.02)], .014)
    cut('ladder', p)

def stonework():
    def chis(nm, base, style=0, kind='custom'):
        c = np.asarray(base, np.float32).copy(); h = np.zeros((N, N), np.float32); d = np.maximum(np.abs(xx - .5), np.abs(yy - .5))
        if style == 0: h = sm(.44, .41, d) - 1.0 * sm(.36, .34, d) + 1.0 * sm(.27, .25, d) - 1.0 * sm(.15, .13, d)
        elif style == 1: h = sm(.44, .41, d) - sm(.025, .012, np.abs(RD - .3)) - sm(.025, .012, np.abs(RD - .16)) + sm(.08, .06, RD)
        elif style == 2: t = np.arctan2(yy - .5, xx - .5); h = sm(.44, .41, d) - sm(.03, .01, np.abs(RD - (.2 + .1 * np.cos(4 * t))))
        elif style == 3: h = sm(.03, .06, np.abs(yy - .12)) * sm(.03, .06, np.abs(yy - .88)) - .8 * sm(.07, .04, np.abs((xx * 4) % 1 - .5)) * (np.abs(yy - .5) < .28)
        else: h = sm(.44, .41, d) - sm(.05, .02, np.abs(np.abs(xx - .5) + np.abs(yy - .5) - .3)) + sm(.12, .1, np.abs(xx - .5) + np.abs(yy - .5))
        put(nm, c * shade(h * 2.6, .32)[..., None] * (.84 + .16 * np.clip(h, -.5, 1))[..., None], kind=kind)
    R = lambda k, s=1.0: rock(N, k, ROCKS[k][0], ROCKS[k][1], ROCKS[k][2] * .4, 1.0) * s
    chis('chiseled_stone_bricks', R('stone'), 1); chis('chiseled_deepslate', R('deepslate'), 2); chis('chiseled_tuff', R('tuff'), 3); chis('chiseled_tuff_top', R('tuff'), 0); chis('chiseled_tuff_bricks', R('tuff'), 4); chis('chiseled_tuff_bricks_top', R('tuff', 1.05), 0); chis('chiseled_polished_blackstone', R('blackstone'), 2); chis('chiseled_cinnabar', R('cinnabar'), 1); chis('chiseled_sulfur', R('sulfur'), 4)
    nb = bricks(N, 'nbr', 4, 2, rgb(0x34191D) * np.ones((N, N, 3)), 0x180B0E); chis('chiseled_nether_bricks', np.ones((N, N, 3)) * rgb(0x34191D) * (1 + .08 * noise(N, 'cnb', 2, 50, .9))[..., None], 1); ic = V.arr(G['packed_ice'])[0]; chis('chiseled_packed_ice', ic, 0)
    res = np.ones((N, N, 3), np.float32) * rgb(0xE0671C) * (1 + .1 * noise(N, 'resin', 1, 18, 1.4))[..., None] + (.1 * sm(1.2, 2.2, noise(N, 'res2', 2, 20, 1)))[..., None]; put('resin_block', res * shade(noise(N, 'resh', 1, 14, 1.4), .12)[..., None], kind='custom'); put('resin_bricks', bricks(N, 'resb', 4, 2, res, 0x7E2E0A)); chis('chiseled_resin_bricks', res, 2)
    put('packed_ice_bricks', bricks(N, 'pib', 4, 2, ic, 0x7FA6D6)); sn = V.arr(G['snow'])[0]; put('snow_bricks', bricks(N, 'snb', 4, 2, sn, 0xBFD0E0, bevel=.5))
    for w, col in COPPER.items():
        m = metal(N, w + 'ch', rgb(col[1]), .05, .5, .1); chis({'copper': 'chiseled_copper'}.get(w, w.replace('_copper', '_chiseled_copper')), m, 0)
        a = np.ones((N, N), np.float32); gx, gy = (xx * 4) % 1, (yy * 4) % 1; hole = (np.maximum(np.abs(gx - .5), np.abs(gy - .5)) < .27) & (EDGE > .06); a[hole] = 0; put(w + '_grate', m * shade(np.where(hole, 0., 1.), .3)[..., None] * (1 - .3 * sm(.05, .02, EDGE))[..., None], a, 'custom')
        for lit in (0, 1):
            for pw in (0, 1):
                c = framed(m, .08) * (.8 + .2 * sm(.1, .14, EDGE))[..., None]; p = Paint(N); p.col(tone(col[0], .55)).oval(.5, .5, .33, .33); 
                for t in (0, .3, .6, .85): p.col(lerp(rgb(0xC9731E), rgb(0xFFF2C0), t) if lit else lerp(rgb(0x3E2A20), rgb(0x7A5A48), t)).oval(.5 - .03 * t, .5 - .04 * t, .28 * (1 - .75 * t), .28 * (1 - .75 * t))
                [p.col(tone(col[2], .9)).line(q, .035) for q in ([(.5, .17), (.5, .83)], [(.17, .5), (.83, .5)])]; p.col(0xFF3A28 if pw else tone(col[0], .6)).oval(.5, .5, .055, .055); put(w + '_bulb' + ('_lit' if lit else '') + ('_powered' if pw else ''), over(c, p), kind='custom')
    pr = noise(N, 'prs', 2, 26, 1.1); f1, f2, i = cells(N, 26, 'prsc'); put('prismarine', ramp(pct(pr), 0x3E7E78, 0x5CA396, 0x86C4B2) * (.68 + .32 * sm(0, 5, f2 - f1))[..., None] * shade(pr, .1)[..., None], kind='custom')
    sl = framed(ramp(pct(noise(N, 'sl', 2, 30, 1.2)), 0xA9CFC8, 0xCFE6DE, 0xF0FAF4), .08); gl = np.exp(-(RD / .3) ** 2); put('sea_lantern', np.clip(sl + .22 * gl[..., None] - .16 * ((np.abs(xx - .5) < .015) | (np.abs(yy - .5) < .015))[..., None], 0, 1), kind='custom')
    f1, f2, i = cells(N, 34, 'hcb'); put('honeycomb_block', ramp(pct(noise(N, 'hc', 1, 30, 1)), 0xC9780F, 0xE59A22, 0xF6BE4C) * (.62 + .38 * sm(0, 6, f2 - f1))[..., None] * shade(sm(0, 9, f2 - f1), .4)[..., None], kind='custom')
    for nm, cols in (('nether_wart_block', (0x4E0A0C, 0x7A1416, 0x9E2A2A)), ('warped_wart_block', (0x0C4A48, 0x14706A, 0x28948A)), ('shroomlight', (0xD0701E, 0xF0A04A, 0xFFDFA0))): f1, f2, i = cells(N, 90, nm); put(nm, ramp(np.clip(1.05 - f1 / 9 + .1 * noise(N, nm, 4, 50, .7), 0, 1), *cols) * shade(-f1 / 5, .22)[..., None], kind='custom')
    for nm, cols in (('sponge', (0x9A8420, 0xC9B23C, 0xE3D266)), ('wet_sponge', (0x6E6E22, 0x9A9634, 0xB9B352))): q = noise(N, 'spg', 4, 24, .8); ho = sm(.7, 1.3, noise(N, 'spg2', 5, 22, .5)); put(nm, ramp(pct(q), *cols) * (1 - .55 * ho)[..., None] * shade(q - 1.5 * ho, .2)[..., None], kind='custom')
    g = noise(N, 'bone', 3, 60, .8, 1, 7); put('bone_block_side', ramp(pct(g), 0xC4BC9C, 0xDDD6BA, 0xF0EBD6) * shade(g, .08)[..., None] * (1 - .25 * ((yy < .05) | (yy > .95)))[..., None], kind='custom'); put('bone_block_top', ramp(np.clip(.6 + .25 * np.sin(RD * 46) - .5 * sm(.12, .04, RD), 0, 1), 0xB0A682, 0xDDD6BA, 0xF0EBD6) * (1 - .3 * sm(.06, .02, EDGE))[..., None], kind='custom')
    q = noise(N, 'sculk', 2, 30, 1.0); s = seed('skd').random((N, N)); c = ramp(pct(q), 0x04141A, 0x0A2830, 0x12404A) * shade(q, .15)[..., None]; f1, f2, i = cells(N, 40, 'skc'); c = lerp(c, rgb(0x2FD0D8) * np.ones(3), (sm(3.2, 1.2, f1) * .85)[..., None]); put('sculk', c, kind='custom')
    f1, f2, i = cells(N, 22, 'mag'); hot = sm(6.5, 0, f2 - f1); put('magma', lerp(rock(N, 'magr', (0x2A1410, 0x46221A, 0x5E3024), 1, .5), ramp(np.clip(hot, 0, 1), 0xA02A08, 0xE86A14, 0xFFC040), (hot * .95)[..., None]), kind='custom'); put('blackstone_top', R('blackstone', 1.06), kind='shared')
    for nm, cols in (('ochre', (0xD8A83E, 0xF3D27C, 0xFFF3C8)), ('verdant', (0x9CC48A, 0xCDE6BC, 0xF0FAE6)), ('pearlescent', (0xC8A0C4, 0xE8CCE2, 0xFBEFF8))): q = noise(N, nm, 1, 20, 1.3); f1, f2, i = cells(N, 40, nm); put(nm + '_froglight_side', framed(ramp(np.clip(.62 + .16 * q - .22 * sm(4, 0, f2 - f1), 0, 1), *cols), .05), kind='custom'); put(nm + '_froglight_top', framed(ramp(np.clip(.7 - .5 * np.abs(np.sin(RD * 13)) * sm(.45, .1, RD) + .1 * q, 0, 1), *cols), .05), kind='custom')
    p = Paint(N); st = np.arctan2(yy - .5, xx - .5)
    for nm, side in (('target_side', 1), ('target_top', 0)): t = np.floor(RD * 11).astype(int) % 2; c = np.where((t == 0)[..., None], rgb(0xEDE4D2), rgb(0xC03028)) * (1 + .06 * noise(N, 'tg', 3, 60, .5, 1, 4))[..., None]; hay = V.arr(G['hay_block_side'])[0]; c = np.where((RD > .455)[..., None], hay, c); c *= (1 - .3 * sm(.02, .0, np.abs(RD - .455)))[..., None]; put(nm, c, kind='custom')
    for nm, k in (('side', 0), ('top', 1), ('bottom', 1)): c = framed(R('deepslate', 1.25), .1); put('reinforced_deepslate_' + nm, over(c, (lambda q: ([q.col(0x9FA88C).line(l, .05) for l in ([(.2, .2), (.8, .8)], [(.8, .2), (.2, .8)])], q.col(0xC9D0B4).oval(.5, .5, .1, .1), q)[-1])(Paint(N))), kind='custom')
    chis('lodestone_side', R('stone', 1.12), 0); c = V.arr(G['lodestone_side'])[0]; q = Paint(N); q.col(0x3A3C40).oval(.5, .5, .26, .26); q.col(0x9BA0A6).oval(.5, .5, .21, .21); [q.col(0x2B2D30).poly([(.5 + .19 * math.cos(a), .5 + .19 * math.sin(a)), (.5 + .05 * math.cos(a + 1.57), .5 + .05 * math.sin(a + 1.57)), (.5 + .05 * math.cos(a - 1.57), .5 + .05 * math.sin(a - 1.57))]) for a in np.arange(4) * math.pi / 2]; put('lodestone_top', over(c, q), kind='custom')
    for s_, nm in ((1.0, 'amethyst_cluster'), (.75, 'large_amethyst_bud'), (.55, 'medium_amethyst_bud'), (.36, 'small_amethyst_bud')):
        q = Paint(N)
        for k in range(7): a = -math.pi / 2 + (k - 3) * .3; L = .9 * s_ * (1 - .13 * abs(k - 3)); x, y = .5 + (k - 3) * .055, 1.0; ux, uy = math.cos(a), math.sin(a); w_ = .06 * (.6 + .4 * s_); ex, ey = x + ux * L, y + uy * L; mx, my = x + ux * L * .8, y + uy * L * .8; q.col(0x6A46A8).poly([(x - uy * w_, y + ux * w_), (mx - uy * w_, my + ux * w_), (ex, ey), (x, y)]); q.col(0xB594E6).poly([(x + uy * w_, y - ux * w_), (mx + uy * w_, my - ux * w_), (ex, ey), (x, y)]); q.col(0xEBDCFF).line([(x, y), (ex, ey)], .01)
        cut(nm, q)

def stations():
    oak = WOOD['oak'][0]; dk = WOOD['dark_oak'][0]; sp = WOOD['spruce'][0]; st_ = V.arr(G['furnace_side'])[0]; iron = metal(N, 'stn', rgb(0x9DA2A7), .05, .5)
    def P(): return Paint(N)
    note = framed(planks(N, 'note', (0x4E2E1C, 0x6E4630, 0x8A5C42), 4), .08); q = P(); q.col(0x24130B).oval(.5, .5, .25, .25); [q.col(0x8A5C42).line([(.28, y), (.72, y)], .02) for y in (.38, .5, .62)]; put('note_block', over(note, q), kind='custom'); jb = framed(planks(N, 'juke', (0x46281A, 0x64402C, 0x7E543C), 3), .08); put('jukebox_side', jb, kind='custom'); put('jukebox_bottom', jb * .85, kind='shared'); q = P(); q.col(0x1A0E08).poly([(.2, .46), (.8, .46), (.8, .54), (.2, .54)]); q.col(0xC9A75A).line([(.17, .43), (.83, .43), (.83, .57), (.17, .57), (.17, .43)], .016); put('jukebox_top', over(jb, q), kind='custom')
    wool = np.ones((N, N, 3), np.float32) * rgb(0xB02A22); band = np.abs(yy - .5) < .19; c = wool * (.72 + .34 * np.abs(np.sin(xx * 4 * math.pi)))[..., None]; c = np.where(band[..., None], rgb(0xE9E2D2) * (1 + .03 * noise(N, 'tnt', 3, 50, .8))[..., None], c); q = P()
    for k, l in enumerate(([(.1, .4), (.3, .4)], [(.2, .4), (.2, .6)], [(.4, .6), (.4, .4), (.58, .6), (.58, .4)], [(.7, .4), (.9, .4)], [(.8, .4), (.8, .6)])): q.col(0x1E1C1B).line(l, .035)
    put('tnt_side', over(c, q), kind='custom'); f = P(); [(f.col(0x7A1814).oval(x, y, .12, .12), f.col(0xC8483C).oval(x, y, .1, .1), f.col(0xE9E2D2).oval(x, y, .035, .035)) for x in (.13, .38, .63, .88) for y in (.13, .38, .63, .88)]; bs = np.ones((N, N, 3), np.float32) * rgb(0x5E1410); put('tnt_bottom', over(bs, f), kind='custom'); f.col(0x2B2B2B).line([(.5, .5), (.58, .42), (.55, .34)], .03); put('tnt_top', over(bs, f), kind='custom')
    pk = V.arr(G['pumpkin_side'])[0]
    for nm, lit in (('carved_pumpkin', 0), ('jack_o_lantern', 1)): q = P(); q.col(0xFFC23A if lit else 0x2B1204); [q.poly(s) for s in ([(.16, .42), (.3, .2), (.42, .42)], [(.58, .42), (.7, .2), (.84, .42)], [(.45, .52), (.5, .42), (.55, .52)], [(.12, .58), (.26, .66), (.34, .6), (.42, .68), (.58, .68), (.66, .6), (.74, .66), (.88, .58), (.78, .82), (.62, .86), (.56, .78), (.44, .78), (.38, .86), (.22, .82)])]; put(nm, over(pk * (1.06 if lit else 1), q), kind='custom')
    cs = np.abs(np.sin(xx * 6 * math.pi)); cb = ramp(np.clip(.2 + .7 * cs, 0, 1), 0x2A4A1C, 0x4A7A2E, 0x6E9E46); q = P(); r = seed('cact'); [q.col(0xEDE6C8).line([(x + d, y), (x + d + .035 * s, y - .03)], .008) for x in (.083, .25, .417, .583, .75, .917) for y in np.arange(.05, 1, .15) for d, s in ((0, 1), (0, -1))]; put('cactus_side', over(cb, q), kind='custom'); ct = ramp(np.clip(.55 + .3 * np.sin(np.arctan2(yy - .5, xx - .5) * 12) - .2 * RD, 0, 1), 0x2A4A1C, 0x4A7A2E, 0x6E9E46); put('cactus_top', ct, kind='custom'); put('cactus_bottom', ct * rgb(0xE8E0B0) * 1.15)
    def mouth(base, x0, y0, x1, y1, lit, bars=4):
        q = P(); q.col(0x121110).poly([(x0, y0), (x1, y0), (x1, y1), (x0, y1)]); r = seed('mth')
        if lit: [q.col(ramp(np.array([[k / 50]]), 0x8E1F05, 0xE8650F, 0xFFC23A, 0xFFF0B0)[0, 0], .85).poly([(x - .03, y1), (x + .03, y1), (x, y1 - r.uniform(.06, (y1 - y0) * .9))]) for k in range(50) for x in [r.uniform(x0 + .03, x1 - .03)]]
        [q.col(0x4A4C50).line([(x0 + (x1 - x0) * (k + .5) / bars, y0), (x0 + (x1 - x0) * (k + .5) / bars, y1)], .016) for k in range(bars)]; return over(base, q)
    bf = np.where((yy < .5)[..., None], iron * .62, st_); bf = framed(bf * (1 - .4 * (np.abs(yy - .5) < .012))[..., None], .04); put('blast_furnace_side', bf, kind='custom'); top = framed(iron * .7, .08); q = P(); q.col(0x1B1C1E).oval(.5, .5, .2, .2); [q.col(0x3A3C40).line([(.33, y), (.67, y)], .02) for y in (.42, .5, .58)]; put('blast_furnace_top', over(top, q), kind='custom'); put('blast_furnace_front', mouth(bf, .24, .58, .76, .86, 0, 6), kind='custom'); put('blast_furnace_front_on', mouth(bf, .24, .58, .76, .86, 1, 6), kind='custom')
    lg = V.arr(G['spruce_log'])[0]; sm_ = np.where(((yy > .3) & (yy < .7))[..., None], st_ * .9, lg); sm_ = sm_ * (1 - .5 * ((np.abs(yy - .3) < .012) | (np.abs(yy - .7) < .012)))[..., None]; put('smoker_side', sm_, kind='custom'); put('smoker_front', mouth(sm_, .22, .42, .78, .88, 0), kind='custom'); put('smoker_front_on', mouth(sm_, .22, .42, .78, .88, 1), kind='custom'); tp = framed(st_ * .85, .1); q = P(); [q.col(0x1E1D1C).line([(.24, y), (.76, y)], .05) for y in (.3, .43, .57, .7)]; put('smoker_top', over(tp, q), kind='custom'); put('smoker_bottom', tp, kind='shared')
    do = planks(N, 'ctg', dk, 4); f = framed(do, .07); q = P(); q.col(0xE6DAB8).poly([(.12, .14), (.86, .1), (.9, .84), (.14, .88)]); [q.col(0x8A7A50, .8).line([(.2, .24 + k * .1), (.8, .22 + k * .1)], .008) for k in range(6)]; q.col(0x5E8AA8, .6).oval(.36, .58, .12, .08); q.col(0x7A9A50, .6).oval(.6, .4, .14, .1); q.col(0xB03028).line([(.3, .3), (.45, .45), (.6, .62)], .014); put('cartography_table_top', over(f, q), kind='custom'); put('cartography_table_side3', f, kind='custom')
    for i, x in ((1, .3), (2, .7)): q = P(); q.col(0xE6DAB8).poly([(x - .16, .2), (x + .16, .2), (x + .16, .62), (x - .16, .62)]); q.col(0x8A7A50).line([(x - .1, .3), (x + .1, .5)], .012); put(f'cartography_table_side{i}', over(f, q), kind='custom')
    bp = framed(planks(N, 'flt', WOOD['birch'][0], 4), .07); q = P(); q.col(0x6E4A28).oval(.5, .5, .32, .32); q.col(0xE9E2D2).oval(.5, .5, .27, .27); q.col(0xB03028).oval(.5, .5, .18, .18); q.col(0xE9E2D2).oval(.5, .5, .09, .09); put('fletching_table_top', over(bp, q), kind='custom')
    def arrow_(q, x, y, L): q.col(0x7A5A38).line([(x, y), (x, y + L)], .02); q.col(0x5E6266).poly([(x - .03, y + .02), (x, y - .05), (x + .03, y + .02)]); [q.col(0xEDEDE8).poly([(x, y + L - .1), (x + s * .045, y + L - .05), (x + s * .045, y + L + .02), (x, y + L)]) for s in (-1, 1)]
    q = P(); [arrow_(q, x, .3, .42) for x in (.26, .42, .58, .74)]; put('fletching_table_front', over(bp, q), kind='custom'); q = P(); arrow_(q, .36, .3, .42); q.col(0x7A5A38).line([(.72, .24), (.62, .5), (.72, .78)], .03); q.col(0xE8E4DA).line([(.72, .24), (.72, .78)], .01); put('fletching_table_side', over(bp, q), kind='custom')
    im = framed(metal(N, 'smt', rgb(0x3A3D44), .05, .6), .08); put('smithing_table_top', over(im, (lambda q: ([q.col(0x5C616A).line(l, .012) for l in ([(.2, .3), (.8, .3)], [(.2, .7), (.8, .7)])], q)[-1])(P())), kind='custom'); sd = framed(np.where((yy < .3)[..., None], im, planks(N, 'sms', dk, 4)), .05); put('smithing_table_side', sd, kind='custom'); put('smithing_table_bottom', framed(do, .05), kind='shared'); q = P(); q.col(0x6A4526).line([(.34, .84), (.34, .5)], .04); q.col(0x9DA2A7).poly([(.22, .4), (.46, .4), (.46, .52), (.22, .52)]); q.col(0x9DA2A7).line([(.6, .42), (.76, .84)], .025); q.col(0x9DA2A7).line([(.76, .42), (.6, .84)], .025); put('smithing_table_front', over(sd, q), kind='custom')
    lo = framed(planks(N, 'loom', oak, 4), .07); put('loom_bottom', lo * .9, kind='shared'); put('loom_side', lo, kind='custom'); q = P(); [q.col((0xE9E2D2, 0xD6CCB6)[k % 2]).line([(.18 + k * .046, .12), (.18 + k * .046, .88)], .02) for k in range(15)]; [q.col(0x8A6238).line([(.1, y), (.9, y)], .05) for y in (.12, .88)]; put('loom_top', over(lo, q), kind='custom'); q = P(); [q.col((0xE9E2D2, 0xD6CCB6)[k % 2]).line([(.22 + k * .043, .2), (.22 + k * .043, .8)], .02) for k in range(14)]; q.col(0xB03028).poly([(.2, .55), (.82, .55), (.82, .78), (.2, .78)]); [q.col(0xE3C04A).line([(.2, y), (.82, y)], .014) for y in (.61, .72)]; put('loom_front', over(lo, q), kind='custom')
    plk = planks(N, 'pist', oak, 2); pt = framed(plk, .09); q = P(); [q.col(0x5E6266).oval(x, y, .03, .03) for x in (.13, .87) for y in (.13, .87)]; put('piston_top', over(pt, q), kind='custom'); gq = noise(N, 'slim', 1, 14, 1.3); sl = ramp(np.clip(.5 + .2 * gq, 0, 1), 0x4E8A3A, 0x78B45C, 0xA8DC8C); put('piston_top_sticky', np.where((RD < .33 + .03 * gq)[..., None], sl, V.arr(G['piston_top'])[0]), kind='custom'); cb = cobbles(N, 'pcb', 46, STONE, 0x3A3937); put('piston_bottom', framed(cb, .06), kind='custom')
    side = np.where((yy < .25)[..., None], plk * (1 - .35 * sm(.03, .0, np.abs(yy - .25)))[..., None], cb); put('piston_side', side, kind='custom'); q = P(); q.col(0x2E2C2A).oval(.5, .5, .2, .2); q.col(0x7A5A38).oval(.5, .5, .12, .12); put('piston_inner', over(framed(cb, .06), q), kind='custom')
    for w, k in (('dispenser', 1), ('dropper', 0)):
        for v in ('', '_vertical'):
            q = P(); q.col(0x3E3D3B).oval(.5, .5, .27 if k else .3, .27 if k else .2); q.col(0x0F0E0E).oval(.5, .5, .2 if k else .24, .2 if k else .13)
            if k: q.col(0x9DA2A7).line([(.36, .64), (.64, .64)], .03)
            put(f'{w}_front{v}', over(st_ if not v else framed(st_, .05), q), kind='custom')
    ob = framed(cobbles(N, 'obs', 40, STONE, 0x3A3937), .05); q = P(); q.col(0x2B2A29).poly([(.12, .3), (.88, .3), (.88, .74), (.12, .74)]); [q.col(0x8E1F1A).oval(x, .46, .07, .07) for x in (.32, .68)]; q.col(0x55504A).line([(.3, .64), (.7, .64)], .04); put('observer_front', over(ob, q), kind='custom'); q = P(); q.col(0x2B2A29).poly([(.1, .4), (.9, .4), (.9, .6), (.1, .6)]); put('observer_side', over(ob, q), kind='custom'); q = P(); q.col(0x2B2A29).poly([(.5, .16), (.8, .5), (.62, .5), (.62, .84), (.38, .84), (.38, .5), (.2, .5)]); put('observer_top', over(ob, q), kind='custom')
    for s, c in (('', 0x4A1410), ('_on', 0xFF3A28)): q = P(); q.col(0x2B2A29).oval(.5, .5, .15, .15); q.col(c).oval(.5, .5, .1, .1); put('observer_back' + s, over(ob, q), kind='custom')

# ---- item icons: 64 pixels, drawn at the same scale and light (from the upper left) as the block textures ----
def item(name, draw, soft=False):
    p = Paint(64); draw(p, seed('it' + name)); c, a = p.img(); base = MASK.pop(name, None); a = a if base is None else np.minimum(a, base); a = np.where(a > .08, a, 0) if soft else (a > .45).astype(np.float32); ITEMS[name] = out(bleed(c, a), a)
def blob(p, pts, h, hi=1.35, lo=.55):
    """Solid with a dark rim, a body and an upper-left highlight."""
    cx = sum(x for x, _ in pts) / len(pts); cy = sum(y for _, y in pts) / len(pts); p.col(tone(h, lo)).poly(pts)
    for t, k in ((.88, .9), (.7, 1.05), (.45, 1.18)): p.col(tone(h, k)).poly([(cx + (x - cx) * t - .02 * (1 - t), cy + (y - cy) * t - .03 * (1 - t) * 2) for x, y in pts])
    p.col(tone(h, hi)).oval(cx - .08, cy - .1, .05, .03, -.6)
MET = dict(copper=0xC0704F, iron=0xC6CBCF, golden=0xE8BC3E, diamond=0x4FC8C0, netherite=0x4A4248, stone=0x8C8B88, wooden=0x9C7848, chainmail=0x9A9EA2)
def tools():
    def handle(p, x0=.12, y0=.88, x1=.74, y1=.26, w=.085): p.col(0x4A3118).line([(x0, y0), (x1, y1)], w); p.col(0x8A6238).line([(x0 - .008, y0 - .012), (x1 - .008, y1 - .012)], w * .62); p.col(0xB98F5C).line([(x0 - .018, y0 - .024), (x1 - .018, y1 - .024)], w * .16)
    def head(p, pts, h): p.col(tone(h, .48)).poly(pts); cx = sum(x for x, _ in pts) / len(pts); cy = sum(y for _, y in pts) / len(pts); p.col(h).poly([(cx + (x - cx) * .86, cy + (y - cy) * .86) for x, y in pts]); p.col(tone(h, 1.3)).poly([(cx + (x - cx) * .6 - .02, cy + (y - cy) * .6 - .025) for x, y in pts])
    for m in ('wooden', 'stone', 'copper', 'iron', 'golden', 'diamond', 'netherite'):
        h = MET[m]
        def sword(p, r): p.col(tone(h, .45)).poly([(.24, .66), (.8, .08), (.94, .06), (.92, .2), (.34, .76)]); p.col(h).poly([(.27, .67), (.81, .11), (.91, .09), (.33, .73)]); p.col(tone(h, 1.35)).line([(.31, .66), (.86, .12)], .028); p.col(0x4A3118).line([(.08, .92), (.26, .74)], .1); p.col(0x7A5230).line([(.09, .905), (.25, .745)], .055); p.col(tone(h, .6)).line([(.16, .6), (.4, .84)], .095); p.col(tone(h, 1.05)).line([(.17, .6), (.39, .82)], .055); p.col(tone(h, .8)).oval(.07, .93, .05, .05)
        def pick(p, r): handle(p); pts = [(.12, .24), (.28, .1), (.52, .04), (.76, .08), (.92, .24), (.96, .48), (.9, .72), (.76, .88), (.79, .62), (.76, .44), (.64, .32), (.56, .24), (.38, .21)]; [p.col(c).poly([(.6 + (x - .6) * k + d, .4 + (y - .4) * k + d) for x, y in pts]) for c, k, d in ((tone(h, .48), 1, 0), (h, .93, -.005), (tone(h, 1.28), .86, -.03))]; p.col(h).poly([(.6 + (x - .6) * .84, .4 + (y - .4) * .84) for x, y in pts])
        def axe(p, r): handle(p); head(p, [(.46, .1), (.7, .14), (.88, .34), (.8, .5), (.62, .56), (.4, .36), (.34, .2)], h); p.col(tone(h, 1.45)).line([(.37, .2), (.42, .35), (.61, .54)], .02)
        def shovel(p, r): handle(p, .1, .9, .62, .38); head(p, [(.52, .32), (.66, .12), (.86, .07), (.93, .14), (.88, .34), (.68, .48)], h)
        def hoe(p, r): handle(p); head(p, [(.38, .1), (.72, .12), (.88, .28), (.86, .46), (.74, .42), (.66, .3), (.38, .25)], h)
        for n, f in (('sword', sword), ('pickaxe', pick), ('axe', axe), ('shovel', shovel), ('hoe', hoe)): item(f'{m}_{n}', f)
    for m in ('copper', 'iron', 'golden', 'diamond', 'netherite', 'chainmail', 'leather'):
        h = MET.get(m, 0xC9C9C9)
        def tx(p, r):
            if m == 'chainmail': [p.col(tone(h, .45), .8).oval(x, y, .016, .016) for x in np.arange(.1, .95, .06) for y in np.arange(.1, .95, .06)]
        def helm(p, r): p.col(tone(h, .45)).poly([(.14, .74), (.14, .42), (.28, .2), (.72, .2), (.86, .42), (.86, .74), (.68, .74), (.66, .52), (.34, .52), (.32, .74)]); p.col(h).poly([(.18, .7), (.18, .43), (.31, .25), (.69, .25), (.82, .43), (.82, .7), (.72, .7), (.7, .47), (.3, .47), (.28, .7)]); p.col(tone(h, 1.32)).line([(.24, .42), (.34, .3), (.62, .3)], .035)
        def chest(p, r): pts = [(.1, .16), (.32, .12), (.4, .24), (.6, .24), (.68, .12), (.9, .16), (.94, .42), (.78, .46), (.78, .9), (.22, .9), (.22, .46), (.06, .42)]; p.col(tone(h, .45)).poly(pts); p.col(h).poly([(.5 + (x - .5) * .9, .52 + (y - .52) * .9) for x, y in pts]); p.col(tone(h, 1.28)).line([(.3, .34), (.44, .4), (.44, .62)], .04); p.col(tone(h, .7)).line([(.5, .3), (.5, .84)], .02); p.col(tone(h, .7)).line([(.27, .68), (.73, .68)], .02)
        def legs(p, r): pts = [(.22, .1), (.78, .1), (.84, .92), (.6, .92), (.53, .42), (.47, .42), (.4, .92), (.16, .92)]; p.col(tone(h, .45)).poly(pts); p.col(h).poly([(.5 + (x - .5) * .89, .5 + (y - .5) * .92) for x, y in pts]); p.col(tone(h, 1.28)).line([(.3, .24), (.27, .8)], .045); p.col(tone(h, .65)).line([(.24, .2), (.76, .2)], .03)
        def boots(p, r):
            for dx in (0, .46): p.col(tone(h, .45)).poly([(.14 + dx, .24), (.4 + dx, .24), (.4 + dx, .82), (.03 + dx, .82), (.05 + dx, .62), (.14 + dx, .56)]); p.col(h).poly([(.17 + dx, .28), (.37 + dx, .28), (.37 + dx, .78), (.07 + dx, .78), (.09 + dx, .65), (.17 + dx, .59)]); p.col(tone(h, 1.3)).line([(.21 + dx, .33), (.21 + dx, .6)], .035)
        for n, f in (('helmet', helm), ('chestplate', chest), ('leggings', legs), ('boots', boots)):
            q = Paint(64); f(q, seed('m')); MASK[f'{m}_{n}'] = q.img()[1]; item(f'{m}_{n}', lambda p, r, f=f: (f(p, r), tx(p, r)))
            if m == 'leather': item(f'leather_{n}_overlay', dict(helmet=lambda p, r: p.col(0x8A6238).line([(.2, .48), (.8, .48)], .03), chestplate=lambda p, r: p.col(0x8A6238).line([(.27, .84), (.73, .84)], .035), leggings=lambda p, r: p.col(0x8A6238).line([(.25, .16), (.75, .16)], .035), boots=lambda p, r: [p.col(0x8A6238).line([(.16 + d, .29), (.38 + d, .29)], .035) for d in (0, .46)])[n])
    item('turtle_helmet', lambda p, r: (blob(p, [(.1, .68), (.16, .38), (.34, .2), (.66, .2), (.84, .38), (.9, .68)], 0x4E8A3A), [p.col(0x2F5A22).line(l, .02) for l in ([(.34, .24), (.4, .66)], [(.66, .24), (.6, .66)], [(.18, .46), (.82, .46)])]))

def materials():
    def ingot(h): return lambda p, r: (p.col(tone(h, .42)).poly([(.08, .6), (.3, .34), (.92, .42), (.94, .62), (.7, .84), (.08, .76)]), p.col(tone(h, 1.22)).poly([(.13, .59), (.32, .38), (.88, .45), (.68, .67)]), p.col(tone(h, .92)).poly([(.12, .62), (.67, .7), (.67, .8), (.12, .73)]), p.col(tone(h, .68)).poly([(.7, .69), (.9, .48), (.9, .6), (.7, .8)]), p.col(tone(h, 1.5)).line([(.18, .57), (.33, .42), (.6, .455)], .018))
    for n, h in (('copper_ingot', 0xC0704F), ('iron_ingot', 0xC6CBCF), ('gold_ingot', 0xE8BC3E), ('netherite_ingot', 0x51484E), ('brick', 0xA0523C), ('nether_brick', 0x46242A), ('resin_brick', 0xE0671C)): item(n, ingot(h))
    lump = lambda r, cx, cy, R, n=9, j=.25: [(cx + R * r.uniform(1 - j, 1.08) * math.cos(k * 2 * math.pi / n), cy + R * .85 * r.uniform(1 - j, 1.08) * math.sin(k * 2 * math.pi / n)) for k in range(n)]
    for n, h in (('copper_nugget', 0xC0704F), ('iron_nugget', 0xC6CBCF), ('gold_nugget', 0xE8BC3E)): item(n, lambda p, r, h=h: [blob(p, lump(r, x, y, s), h) for x, y, s in ((.36, .42, .15), (.64, .56, .17), (.38, .7, .12))])
    for n, h, s2 in (('raw_copper', 0xB06A4A, 0x5FA088), ('raw_iron', 0xCFA98C, 0x8A8178), ('raw_gold', 0xE3B33C, 0x9A7A2A)): item(n, lambda p, r, h=h, s2=s2: ([blob(p, lump(r, x, y, s), h) for x, y, s in ((.36, .4, .24), (.64, .5, .26), (.42, .7, .22))], [p.col(s2, .8).oval(*q, .035, .025) for q in ((.3, .46), (.62, .62), (.7, .4), (.44, .74))]))
    item('netherite_scrap', lambda p, r: [blob(p, lump(r, x, y, s, 6, .4), 0x6A4E44) for x, y, s in ((.38, .4, .24), (.62, .6, .26))])
    def gem(pts, h): return lambda p, r: (p.col(tone(h, .45)).poly(pts), [p.col(tone(h, k)).poly([(.5, .5 + dy), (.5 + (a[0] - .5) * .9, .5 + (a[1] - .5) * .9), (.5 + (b_[0] - .5) * .9, .5 + (b_[1] - .5) * .9)]) for dy in (-.04,) for a, b_, k in zip(pts, pts[1:] + pts[:1], (1.3, 1.1, .85, .7, .8, 1.0, 1.4, 1.2))], p.col(0xFFFFFF, .9).oval(.4, .34, .05, .025, -.7))
    item('diamond', gem([(.3, .16), (.7, .16), (.92, .4), (.72, .66), (.5, .9), (.28, .66), (.08, .4)], 0x57D5D0)); item('emerald', gem([(.36, .1), (.64, .1), (.82, .3), (.82, .7), (.64, .9), (.36, .9), (.18, .7), (.18, .3)], 0x24B85A)); item('amethyst_shard', gem([(.62, .06), (.8, .24), (.66, .62), (.42, .94), (.26, .84), (.36, .46)], 0x9A6AD8)); item('echo_shard', gem([(.56, .06), (.76, .3), (.66, .66), (.4, .94), (.28, .7), (.36, .36)], 0x1A6470)); item('prismarine_shard', gem([(.6, .06), (.78, .3), (.6, .62), (.44, .94), (.28, .7), (.4, .34)], 0x5CA396)); item('quartz', gem([(.42, .08), (.68, .16), (.8, .46), (.7, .84), (.4, .92), (.22, .62), (.24, .3)], 0xDED6CC)); item('flint', gem([(.56, .08), (.8, .36), (.72, .7), (.44, .92), (.2, .66), (.32, .3)], 0x46464A))
    item('lapis_lazuli', lambda p, r: (blob(p, lump(r, .5, .5, .38), 0x274FB0), [p.col(0xE0B94A).oval(.5 + r.uniform(-.24, .24), .5 + r.uniform(-.2, .2), .012, .012) for _ in range(14)])); item('coal', lambda p, r: (blob(p, lump(r, .5, .52, .4, 8), 0x2C2A2A), p.col(0x77757A).line([(.3, .4), (.48, .3), (.6, .36)], .02))); item('charcoal', lambda p, r: (blob(p, [(.12, .64), (.28, .4), (.72, .22), (.9, .36), (.78, .6), (.32, .82)], 0x3A322C), [p.col(0x1B1715).line([(.3 + k * .14, .42 - k * .05), (.34 + k * .14, .7 - k * .06)], .015) for k in range(4)])); item('prismarine_crystals', lambda p, r: [gem([(x + a * s, y + b_ * s) for a, b_ in ((0, -.2), (.14, -.06), (.1, .16), (-.08, .2), (-.14, 0))], 0xCFE8DE)(p, r) if False else blob(p, [(x + a * s, y + b_ * s) for a, b_ in ((0, -.24), (.16, -.06), (.1, .2), (-.08, .22), (-.16, 0))], 0xC2E2D8) for x, y, s in ((.36, .4, 1), (.66, .5, 1.1), (.42, .74, .8))])
    def pile(h, sparkle=None): return lambda p, r: ([p.col(tone(h, lerp(.55, 1.25, k / 260) * r.uniform(.85, 1.15))).oval(.5 + (.4 * (1 - t) + .02) * r.uniform(-1, 1), .84 - .5 * t * r.uniform(.6, 1), .03, .026) for k in range(260) for t in [k / 260]], [p.col(sparkle).oval(.5 + r.uniform(-.26, .26), .74 - r.uniform(0, .3), .014, .014) for _ in range(12)] if sparkle else None)
    for n, h, s in (('redstone', 0xB01410, 0xFF7A6A), ('glowstone_dust', 0xE8B44A, 0xFFF4C0), ('gunpowder', 0x6A6A6C, None), ('sugar', 0xEEF0F2, 0xFFFFFF), ('bone_meal', 0xE6E4D8, None), ('blaze_powder', 0xE8901E, 0xFFE27A)): item(n, pile(h, s))
    for d, h in DYE.items(): item(d + '_dye', pile(h if d != 'black' else 0x2A2B30))
    def ball(h, ex=None): return lambda p, r: ([p.col(tone(h, k)).oval(.5 - .04 * t, .52 - .05 * t, .36 * (1 - .6 * t), .36 * (1 - .6 * t)) for t, k in ((0, .5), (.12, .85), (.35, 1.05), (.65, 1.2))], ex(p, r) if ex else None, p.col(0xFFFFFF, .85).oval(.37, .36, .06, .035, -.7))
    spots = lambda c, n=16, s=.018: lambda p, r: [p.col(c).oval(.5 + .26 * math.sqrt(r.random()) * math.cos(q), .52 + .26 * math.sqrt(r.random()) * math.sin(q), s, s) for q in r.uniform(0, 6.28, n)]
    item('snowball', ball(0xE9F0F6)); item('slime_ball', ball(0x78B45C)); item('magma_cream', ball(0xC9802A, spots(0x8E1F0A, 10, .035))); item('clay_ball', ball(0x9AA2AE)); item('ender_pearl', ball(0x1F6A5E, lambda p, r: p.col(0x0C2E2A).oval(.52, .54, .1, .14))); item('ender_eye', ball(0x5E9A4A, lambda p, r: (p.col(0xD9E88A).oval(.5, .52, .2, .13), p.col(0x12240E).oval(.5, .52, .05, .13)))); item('fire_charge', ball(0x3A2A24, spots(0xF08A24, 14, .03))); item('heart_of_the_sea', ball(0x1F86B0, lambda p, r: [p.col(0x9AE8F0).line([(.5 + d * math.cos(k * .5), .52 + d * math.sin(k * .5)) for k in range(6 + int(d * 40))], .02) for d in (.1, .2)]))
    item('nether_star', lambda p, r: (p.col(0x8E9AA6).poly([(.5 + (.46 if k % 2 == 0 else .15) * math.sin(k * math.pi / 4), .5 - (.46 if k % 2 == 0 else .15) * math.cos(k * math.pi / 4)) for k in range(8)]), p.col(0xF4F7DC).poly([(.5 + (.38 if k % 2 == 0 else .12) * math.sin(k * math.pi / 4), .5 - (.38 if k % 2 == 0 else .12) * math.cos(k * math.pi / 4)) for k in range(8)]), p.col(0xFFFFFF).oval(.5, .5, .1, .1)))
    egg = lambda h: lambda p, r: blob(p, [(.5 + .27 * math.cos(t) * (1 - .16 * math.sin(-t)), .54 + .37 * math.sin(t)) for t in np.linspace(0, 6.28, 30)[:-1]], h, 1.2, .62)
    for n, h in (('egg', 0xE3D3B2), ('brown_egg', 0xB07A4E), ('blue_egg', 0x7FB6BE)): item(n, egg(h))

def food():
    def fruit(h, stem=1): return lambda p, r: (blob(p, [(.5 + .38 * math.cos(t) * (1 + .05 * math.sin(2 * t)), .57 + .35 * math.sin(t) + .05 * math.exp(-((math.cos(t)) / .25) ** 2) * (1 if math.sin(t) < 0 else -1)) for t in np.linspace(0, 6.28, 36)[:-1]], h), p.col(0x4A3118).line([(.5, .3), (.54, .12)], .035), p.leaf(.53, .2, .2, .07, -.4, rgb(0x5B8A2E)))
    item('apple', fruit(0xC0281E)); item('golden_apple', fruit(0xEDBE3A)); item('chorus_fruit', fruit(0x7E5A88)); item('popped_chorus_fruit', lambda p, r: [blob(p, [(x + .13 * math.cos(t), y + .12 * math.sin(t)) for t in np.linspace(0, 6.28, 9)[:-1]], 0xA886B4) for x, y in ((.36, .38), (.62, .36), (.5, .56), (.3, .64), (.7, .66))])
    root = lambda h, lf: lambda p, r: ([p.leaf(.68, .32, .3, .05, q, rgb(lf)) for q in (-1.5, -1.1, -.7, -.3)], p.col(tone(h, .5)).poly([(.6, .22), (.78, .4), (.5, .72), (.1, .92), (.28, .5)]), p.col(h).poly([(.6, .27), (.74, .4), (.47, .68), (.16, .87), (.32, .51)]), p.col(tone(h, 1.3)).line([(.55, .34), (.36, .54), (.24, .74)], .04), [p.col(tone(h, .65)).line([(x, y), (x + .1, y + .07)], .012) for x, y in ((.48, .4), (.36, .54), (.27, .67))])
    item('carrot', root(0xE07A1E, 0x4E8A2A)); item('golden_carrot', root(0xEDBE3A, 0x6E9A3A)); item('beetroot', lambda p, r: ([p.leaf(.56, .42, .4, .06, q, rgb(0x4C8030)) for q in (-1.9, -1.5, -1.1)], [p.col(0x8E2440).line([(.56, .46), (.56 + .24 * math.cos(q), .42 + .24 * math.sin(q))], .02) for q in (-1.9, -1.5, -1.1)], blob(p, [(.5 + .3 * math.cos(t), .62 + .27 * math.sin(t)) for t in np.linspace(0, 6.28, 20)[:-1]], 0x8A1E3C), p.col(0x6A1430).line([(.42, .86), (.36, .97)], .025)))
    spud = lambda h, d: lambda p, r: (blob(p, [(.5 + .4 * math.cos(t + .4) * (1 + .06 * math.sin(3 * t)), .54 + .28 * math.sin(t)) for t in np.linspace(0, 6.28, 28)[:-1]], h), [p.col(d).oval(x, y, .022, .015) for x, y in ((.32, .5), (.55, .42), (.66, .6), (.44, .68))])
    item('potato', spud(0xC29A5A, 0x7A5A2E)); item('poisonous_potato', spud(0x9AA24A, 0x4E6A1E)); item('baked_potato', lambda p, r: (spud(0xA8743A, 0x6E4420)(p, r), p.col(0xF3DE9A).poly([(.3, .46), (.6, .36), (.7, .48), (.42, .62)]), p.col(0xFFF2C4).poly([(.42, .44), (.56, .4), (.58, .5), (.46, .53)])))
    item('bread', lambda p, r: (blob(p, [(.06, .72), (.14, .5), (.6, .16), (.84, .16), (.94, .32), (.86, .5), (.42, .84), (.18, .88)], 0xB87A34), [p.col(0xE8C07A).line([(x, y), (x + .13, y + .13)], .035) for x, y in ((.24, .5), (.4, .38), (.56, .27))])); item('cookie', lambda p, r: ([p.col(tone(0xB87A42, k)).oval(.5, .52, R, R) for R, k in ((.4, .55), (.37, .95), (.3, 1.1))], [p.col(0x3E2010).oval(.5 + .24 * math.cos(q * 2.4) * (q / 9) ** .5, .52 + .24 * math.sin(q * 2.4) * (q / 9) ** .5, .045, .038) for q in range(1, 10)]))
    slice_ = lambda f, rind: lambda p, r: (p.col(rind).poly([(.06, .4), (.94, .4), (.84, .66), (.62, .84), (.38, .84), (.16, .66)]), p.col(0xE6E8C0).poly([(.1, .38), (.9, .38), (.8, .62), (.6, .78), (.4, .78), (.2, .62)]), p.col(f).poly([(.12, .34), (.88, .34), (.77, .59), (.59, .73), (.41, .73), (.23, .59)]), [p.col(0x1E1410).oval(x, y, .017, .026) for x, y in ((.3, .44), (.44, .52), (.58, .44), (.7, .5), (.5, .64))])
    item('melon_slice', slice_(0xD83A34, 0x3E7A2A)); item('glistering_melon_slice', slice_(0xE8602E, 0xD9A93F))
    berries = lambda h, lf, g=0: lambda p, r: ([p.leaf(.5, .22, .34, .1, q, rgb(lf)) for q in (.4, 2.7, -.6)], [([p.col(tone(h, k)).oval(x - .02 * i, y - .025 * i, .15 - .045 * i, .15 - .045 * i) for i, k in enumerate((.6, 1, 1.3))], p.col(0xFFFFFF, .8).oval(x - .06, y - .06, .022, .018)) for x, y in ((.34, .56), (.64, .5), (.52, .76))])
    item('sweet_berries', berries(0xB81C2A, 0x4E7E2C)); item('glow_berries', berries(0xF0A030, 0x6E8A2E)); item('pumpkin_pie', lambda p, r: (p.col(0x7E4A1C).poly([(.06, .5), (.94, .5), (.78, .8), (.22, .8)]), p.col(0xC98A44).oval(.5, .5, .45, .2), p.col(0xD9731E).oval(.5, .48, .37, .145), p.col(0xF0A04A).oval(.42, .45, .16, .05), p.col(0xF6EFE2).oval(.52, .44, .1, .06))); item('cake', lambda p, r: (p.col(0x7E4A28).poly([(.08, .46), (.92, .46), (.92, .84), (.08, .84)]), p.col(0xB8763E).poly([(.08, .62), (.92, .62), (.92, .82), (.08, .82)]), p.col(0xF4EFE6).poly([(.08, .3), (.3, .18), (.94, .18), (.92, .5), (.08, .52)]), [p.col(0xF4EFE6).oval(x, .52, .06, .07) for x in (.14, .32, .5, .68, .86)], [p.col(0xC0242A).oval(x, y, .05, .035) for x, y in ((.3, .3), (.52, .24), (.7, .34), (.46, .38), (.84, .24))]))
    def steak(h, fat, cook): return lambda p, r: (blob(p, [(.1, .5), (.2, .26), (.5, .16), (.82, .24), (.93, .5), (.78, .76), (.46, .84), (.2, .74)], h), p.col(fat).line([(.14, .52), (.24, .3), (.5, .21), (.78, .28)], .04), [p.col(tone(h, .5) if cook else tone(fat, 1), .75).line([(.28 + k * .15, .68), (.42 + k * .15, .34)], .03 if cook else .014) for k in range(3)])
    for n, h, f, c in (('beef', 0xB8322E, 0xF0D8C8, 0), ('cooked_beef', 0x7A4426, 0xB98A58, 1), ('porkchop', 0xE59A92, 0xF8E2D8, 0), ('cooked_porkchop', 0xC08A52, 0xE6C48E, 1), ('mutton', 0xC2443E, 0xF0DCD0, 0), ('cooked_mutton', 0x8A5230, 0xC89A68, 1), ('rotten_flesh', 0x8A5A34, 0x6E8A3A, 0)): item(n, steak(h, f, c))
    def bird(h): return lambda p, r: (p.col(0xE6E0D0).line([(.7, .72), (.88, .9)], .06), p.col(0xF4F0E4).oval(.9, .92, .05, .05), blob(p, [(.12, .4), (.3, .18), (.6, .18), (.8, .42), (.8, .7), (.62, .82), (.3, .72)], h), p.col(tone(h, .75)).line([(.4, .56), (.58, .68), (.72, .62)], .025))
    for n, h in (('chicken', 0xEBC2AC), ('cooked_chicken', 0xC07A34), ('rabbit', 0xDDA48E), ('cooked_rabbit', 0xA86C3A)): item(n, bird(h))
    def fish(h, belly, stripe=None): return lambda p, r: (p.col(tone(h, .6)).poly([(.74, .5), (.96, .26), (.92, .5), (.97, .76)]), blob(p, [(.05, .54), (.2, .36), (.46, .28), (.7, .4), (.8, .52), (.66, .66), (.4, .74), (.18, .68)], h), p.col(belly).poly([(.1, .58), (.4, .64), (.68, .57), (.6, .67), (.38, .72), (.18, .67)]), p.col(tone(h, .55)).poly([(.36, .3), (.5, .16), (.58, .34)]), [p.col(stripe).line([(x, .34), (x + .02, .68)], .05) for x in (.34, .56)] if stripe else None, p.col(0xF6F4EA).oval(.17, .48, .035, .035), p.col(0x14110F).oval(.165, .48, .02, .02))
    for n, h, b_, s in (('cod', 0xA88A62, 0xE6DCC4, None), ('cooked_cod', 0xC8A468, 0xF0E2BC, None), ('salmon', 0xB04A40, 0xD8C6B0, None), ('cooked_salmon', 0xD07A3E, 0xEFC08A, None), ('tropical_fish', 0xE8822A, 0xF4C46A, 0xF6F2EA), ('pufferfish', 0xE0B52C, 0xF6EFD6, None)): item(n, fish(h, b_, s))
    def soup(h, bits): return lambda p, r: (p.col(0x4A3018).poly([(.06, .46), (.94, .46), (.8, .8), (.64, .9), (.36, .9), (.2, .8)]), p.col(0x8A6238).poly([(.1, .48), (.6, .48), (.52, .86), (.38, .86), (.24, .77)]), p.col(0x6E4A28).oval(.5, .46, .45, .17), p.col(h).oval(.5, .47, .38, .125), [p.col(c).oval(.5 + r.uniform(-.27, .27), .47 + r.uniform(-.07, .07), .05, .03) for c in bits])
    item('bowl', lambda p, r: (soup(0x4E3420, ())(p, r))); item('mushroom_stew', soup(0xB98A5E, (0xB3201C, 0x94694A, 0xE6D8C0, 0xB3201C, 0x94694A))); item('beetroot_soup', soup(0x9A1C34, (0xC24A60, 0x7E1430, 0xC24A60))); item('rabbit_stew', soup(0xB8702E, (0xE07A1E, 0x94694A, 0xD9B87A, 0xE07A1E, 0x7A4426))); item('suspicious_stew', soup(0x8E9A4A, (0xC65FA6, 0x3A55B8, 0xE5B21E, 0xB3201C)))
    item('dried_kelp', lambda p, r: [p.col(tone(0x38422A, .7 + .16 * k)).poly([(.14 + k * .05, .2 + k * .16), (.86 - k * .03, .14 + k * .17), (.88 - k * .04, .3 + k * .17), (.12 + k * .05, .36 + k * .16)]) for k in range(4)]); item('spider_eye', lambda p, r: ([p.col(tone(0x8E1A24, k)).oval(.5, .54, R, R * .9) for R, k in ((.38, .5), (.34, 1), (.26, 1.25))], p.col(0x1A0608).oval(.48, .52, .12, .13), p.col(0xFFFFFF, .85).oval(.42, .44, .045, .035)))

def goods():
    item('stick', lambda p, r: (p.col(0x3E2812).line([(.14, .88), (.86, .14)], .11), p.col(0x7A5230).line([(.14, .87), (.85, .14)], .07), p.col(0xA87C4C).line([(.13, .85), (.82, .14)], .018))); item('string', lambda p, r: [(p.col(0x9AA0A4).line(q, .045), p.col(0xEEF0F0).line(q, .025)) for q in [[(.5 + (.12 + .05 * k + .1 * math.sin(t * 3 + k)) * 1.5 * math.cos(t), .5 + (.12 + .05 * k) * 1.5 * math.sin(t)) for t in np.linspace(0, 5.6, 26)] for k in range(3)]])
    item('paper', lambda p, r: (p.col(0xA8A290).poly([(.2, .1), (.84, .14), (.8, .92), (.16, .88)]), p.col(0xF2EEE0).poly([(.21, .12), (.82, .16), (.78, .89), (.18, .86)]), [p.col(0xD6CFBA).line([(.28, .28 + k * .12), (.72, .3 + k * .12)], .012) for k in range(5)])); item('map', lambda p, r: (p.col(0x8A7A50).poly([(.08, .12), (.92, .08), (.9, .9), (.1, .92)]), p.col(0xE6DAB8).poly([(.11, .15), (.89, .11), (.87, .87), (.13, .89)]), p.col(0xB8A878).line([(.36, .13), (.36, .88)], .012), p.col(0xB8A878).line([(.63, .12), (.63, .88)], .012)))
    def book(h, glow=0): return lambda p, r: (p.col(tone(h, .5)).poly([(.12, .3), (.66, .08), (.92, .2), (.9, .7), (.4, .94), (.12, .8)]), p.col(0xEDE6D2).poly([(.38, .84), (.88, .62), (.88, .7), (.4, .91)]), p.col(h).poly([(.15, .3), (.65, .11), (.88, .22), (.38, .44)]), p.col(tone(h, .8)).poly([(.14, .34), (.36, .47), (.36, .84), (.14, .76)]), p.col(tone(h, 1.12)).poly([(.4, .47), (.88, .26), (.87, .58), (.4, .8)]), p.col(0xD9B25A).line([(.46, .56), (.8, .41)], .02), [p.col(0xD59AF4).oval(.5 + r.uniform(-.36, .36), .5 + r.uniform(-.34, .34), .018, .018) for _ in range(16)] if glow else None)
    item('book', book(0x8A4A2A)); item('enchanted_book', book(0x7A3A5E, 1))
    def bucket(f, top=None): return lambda p, r: (p.col(0x55595E).line([(.16, .36), (.3, .12), (.7, .12), (.84, .36)], .03), p.col(0x55595E).poly([(.12, .36), (.88, .36), (.76, .92), (.24, .92)]), p.col(0xB4B9BE).poly([(.16, .38), (.62, .38), (.56, .89), (.27, .89)]), p.col(0x8E9398).poly([(.62, .38), (.84, .38), (.73, .89), (.56, .89)]), p.col(0xE8EBEE).line([(.25, .46), (.32, .84)], .035), p.col(0x6A6E73).oval(.5, .36, .38, .11), p.col(f).oval(.5, .37, .32, .08), p.col(top).oval(.4, .355, .12, .025) if top else None)
    for n, f, t in (('bucket', 0x2E3034, None), ('water_bucket', 0x2F86B4, 0x9AD6EA), ('lava_bucket', 0xE8650F, 0xFFD25A), ('milk_bucket', 0xF6F4EC, 0xFFFFFF), ('powder_snow_bucket', 0xE6EEF5, 0xFFFFFF)): item(n, bucket(f, t))
    item('leather', lambda p, r: (blob(p, [(.16, .1), (.38, .2), (.62, .2), (.84, .1), (.9, .26), (.76, .44), (.8, .66), (.92, .84), (.76, .92), (.5, .8), (.24, .92), (.08, .84), (.2, .66), (.24, .44), (.1, .26)], 0xA85E30))); item('rabbit_hide', lambda p, r: blob(p, [(.24, .2), (.42, .28), (.58, .28), (.76, .2), (.78, .4), (.7, .56), (.82, .8), (.6, .74), (.4, .74), (.18, .8), (.3, .56), (.22, .4)], 0xC09A68))
    item('feather', lambda p, r: ([p.leaf(.2 + .6 * t, .84 - .68 * t, .2 * math.sin(math.pi * min(1, t * .9 + .12)), .03, -.785 + s * .75, rgb(0xE9ECEF) * r.uniform(.88, 1.04)) for t in np.linspace(.12, 1, 22) for s in (-1, 1)], p.col(0xA8ADB2).line([(.1, .94), (.84, .12)], .02))); item('bone', lambda p, r: ([p.col(0x9A9478).oval(x, y, .12, .12) for x, y in ((.2, .7), (.32, .84), (.68, .18), (.82, .3))], p.col(0x9A9478).line([(.28, .74), (.74, .26)], .16), [p.col(0xEDE8D4).oval(x, y, .095, .095) for x, y in ((.2, .7), (.32, .84), (.68, .18), (.82, .3))], p.col(0xEDE8D4).line([(.28, .74), (.74, .26)], .11)))
    def arrow(tip, fl): return lambda p, r: (p.col(0x4A3118).line([(.18, .84), (.78, .24)], .06), p.col(0x9A7244).line([(.18, .83), (.78, .23)], .03), p.col(tone(tip, .5)).poly([(.94, .06), (.88, .38), (.64, .14)]), p.col(tip).poly([(.91, .1), (.85, .32), (.7, .16)]), [p.col(k).poly(q) for k, q in ((fl, [(.12, .7), (.3, .72), (.2, .82), (.06, .84)]), (tone(fl, .8), [(.3, .74), (.3, .9), (.16, .95), (.19, .82)]))])
    item('arrow', arrow(0x8E9398, 0xE9ECEF)); item('spectral_arrow', arrow(0xF0C63A, 0xF6E8A8))
    def bow(d): 
        def f(p, r):
            pts = [(.16 + .06 * d, .1), (.52, .1 - .02 * d), (.82, .26), (.9 + .01 * d, .5), (.9, .84 - .06 * d)]; pts = [(.12, .12), (.44, .1), (.74, .26), (.9, .56), (.88, .88)]; p.col(0x3E2812).line(pts, .1); p.col(0x8A5C30).line(pts, .06); p.col(0xC0905A).line([(x - .012, y - .012) for x, y in pts], .014); p.col(0x5E3A1C).line([(.66, .2), (.82, .38)], .12); m = (.5 - .3 * d, .5 + .3 * d); p.col(0xE4E6E6).line([(.12, .12), m, (.88, .88)], .022)
            if d: p.col(0x9A7244).line([m, (.8, .2)], .035); p.col(0xA9AEB3).poly([(.92, .08), (.84, .28), (.72, .16)])
        return f
    item('bow', bow(0)); [item(f'bow_pulling_{i}', bow((.35, .65, .95)[i])) for i in range(3)]
    item('shears', lambda p, r: ([p.col(tone(0xB4B9BE, k)).poly(q) for k, q in ((.6, [(.1, .1), (.24, .1), (.62, .54), (.5, .64)]), (1, [(.9, .1), (.76, .1), (.38, .54), (.5, .64)]))], [(p.col(0x3A3C40).oval(x, y, .15, .13), p.col(0x000000, 0).oval(x, y, .01, .01), p.col(0x8A2A24).oval(x, y, .115, .095), p.col(0x3A1412).oval(x, y, .06, .05)) for x, y in ((.28, .78), (.72, .78))], p.col(0xE8EBEE).oval(.5, .56, .035, .035))); item('flint_and_steel', lambda p, r: (p.col(0x55595E).line([(.3, .14), (.12, .3), (.14, .56), (.34, .68), (.52, .6)], .11), p.col(0xC6CBCF).line([(.3, .14), (.12, .3), (.14, .56), (.34, .68), (.52, .6)], .06), blob(p, [(.6, .5), (.8, .46), (.94, .66), (.82, .9), (.6, .86), (.5, .68)], 0x4A4A50)))
    item('glass_bottle', lambda p, r: (p.col(0xBFD8E0, .5).poly([(.38, .14), (.62, .14), (.62, .36), (.82, .56), (.82, .82), (.7, .92), (.3, .92), (.18, .82), (.18, .56), (.38, .36)]), p.col(0xE8F4F8, .95).line([(.38, .14), (.38, .36), (.18, .56), (.18, .82), (.3, .92), (.7, .92), (.82, .82), (.82, .56), (.62, .36), (.62, .14)], .035), p.col(0xFFFFFF).line([(.28, .6), (.28, .78)], .04), p.col(0xB8915C).poly([(.38, .05), (.62, .05), (.62, .17), (.38, .17)])), True); item('honey_bottle', lambda p, r: (p.col(0xE8931E).poly([(.38, .3), (.62, .3), (.82, .54), (.82, .82), (.7, .92), (.3, .92), (.18, .82), (.18, .54)]), p.col(0xF6BE4C).poly([(.26, .58), (.5, .5), (.6, .84), (.32, .86)]), p.col(0xE8F4F8).line([(.38, .14), (.38, .34), (.18, .56), (.18, .82), (.3, .92), (.7, .92), (.82, .82), (.82, .56), (.62, .34), (.62, .14)], .03), p.col(0xB8915C).poly([(.36, .06), (.64, .06), (.64, .2), (.36, .2)])))
    item('wheat', lambda p, r: ([p.col(rgb(0xC9A040) * r.uniform(.8, 1.15)).line([(.3 + k * .05, .95), (.42 + k * .02, .56), (.24 + k * .09, .2)], .02) for k in range(6)], [[p.leaf(.24 + k * .09, .1 + j * .05, .1, .03, -1.57 + s * .6, rgb(0xE3BC58) * r.uniform(.85, 1.12)) for j in range(6) for s in (-1, 1)] for k in range(6)], p.col(0x8A5A24).line([(.36, .62), (.58, .62)], .05)))
    for n, h in (('wheat_seeds', 0x6E9A3A), ('melon_seeds', 0x3A2A1E), ('pumpkin_seeds', 0xE6DCB6), ('beetroot_seeds', 0xA88A5A), ('torchflower_seeds', 0x3E6A5A)): item(n, lambda p, r, h=h: [blob(p, [(x + .1 * math.cos(t) * math.cos(a) - .055 * math.sin(t) * math.sin(a), y + .1 * math.cos(t) * math.sin(a) + .055 * math.sin(t) * math.cos(a)) for t in np.linspace(0, 6.28, 12)[:-1]], h) for x, y, a in ((.3, .32, .5), (.62, .28, -.4), (.46, .52, 1.2), (.74, .56, .2), (.28, .7, -.7), (.58, .78, .6))])
    item('name_tag', lambda p, r: (p.col(0x6A5A40).line([(.7, .3), (.86, .08)], .025), p.col(0x8A7A50).poly([(.08, .62), (.6, .14), (.84, .18), (.88, .42), (.36, .92)]), p.col(0xE6DAB8).poly([(.13, .62), (.61, .18), (.8, .21), (.83, .4), (.36, .86)]), p.col(0x55452A).oval(.73, .28, .04, .04), [p.col(0x9A8A60).line([(.26 + k * .07, .6 + k * .07), (.52 + k * .07, .36 + k * .07)], .014) for k in range(3)])); item('lead', lambda p, r: [(p.col(0x4A3118).line(q, .075), p.col(0xA87C4C).line(q, .04)) for q in ([(.5 + .3 * math.cos(t), .42 + .26 * math.sin(t)) for t in np.linspace(0, 6.3, 30)], [(.62, .64), (.7, .82), (.9, .92)])])
    item('blaze_rod', lambda p, r: (p.col(0x8E4A08).line([(.14, .88), (.86, .14)], .15), p.col(0xE8931E).line([(.14, .87), (.85, .14)], .1), p.col(0xFFE27A).line([(.13, .84), (.82, .14)], .035))); item('saddle', lambda p, r: (blob(p, [(.08, .4), (.2, .22), (.42, .32), (.62, .3), (.8, .14), (.94, .26), (.86, .52), (.6, .62), (.3, .6)], 0x9A4E26), p.col(0x5E2E14).line([(.38, .58), (.34, .78)], .05), p.col(0xB4B9BE).line([(.26, .8), (.42, .8), (.4, .94), (.28, .94), (.26, .8)], .035))); item('minecart', lambda p, r: (p.col(0x3E4146).poly([(.06, .3), (.94, .3), (.84, .78), (.16, .78)]), p.col(0x9DA2A7).poly([(.1, .34), (.6, .34), (.56, .74), (.19, .74)]), p.col(0x767B80).poly([(.6, .34), (.9, .34), (.81, .74), (.56, .74)]), p.col(0x55595E).line([(.05, .3), (.95, .3)], .06), [(p.col(0x26282B).oval(x, .84, .1, .1), p.col(0x8E9398).oval(x, .84, .045, .045)) for x in (.28, .72)]))
    for d in [None] + list(DYE): h = 0xEBDDB8 if d is None else DYE[d]; item((d + '_' if d else '') + 'candle', lambda p, r, h=h: (p.col(tone(h, .55)).poly([(.36, .4), (.64, .4), (.64, .94), (.36, .94)]), p.col(h).poly([(.38, .41), (.56, .41), (.56, .92), (.38, .92)]), p.col(tone(h, 1.25)).line([(.43, .46), (.43, .86)], .035), p.col(tone(h, 1.15)).oval(.5, .4, .14, .04), p.col(0x2B2420).line([(.5, .4), (.5, .28)], .03), p.col(0xE8801E).poly([(.5, .04), (.6, .22), (.5, .32), (.4, .22)]), p.col(0xFFE9A8).poly([(.5, .14), (.55, .24), (.5, .3), (.45, .24)])))

def generate(): doors(); glazed(); crops(); nature(); rails(); stonework(); stations(); tools(); materials(); food(); goods()
