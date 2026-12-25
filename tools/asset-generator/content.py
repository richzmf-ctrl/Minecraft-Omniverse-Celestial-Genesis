"""All RealityCraft blocks and items: textures, JSON models, block states, recipes, loot, tags, language, catalogue."""
import json, math, os, shutil, collections
from tex import *
from vanilla_pack import WOOD
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '../..')); RES = ROOT + '/src/main/resources'; A = RES + '/assets/realitycraft'; D = RES + '/data/realitycraft'; NS = 'realitycraft'
S = 64; T = {}
def wj(p, o):
    os.makedirs(os.path.dirname(p), exist_ok=True); json.dump(o, open(p, 'w'), separators=(',', ':'))
def tex(name, c, a=None): T[name] = out(c, a)
def flat(name, h, k=.03): tex(name, rgb(h) * (1 + k * noise(S, name, 1, S / 2, .9))[..., None])
def card(name, draw, n=128, th=.42):
    p = Paint(n); draw(p, seed(name)); c, a = p.img(); a = (a > th).astype(np.float32); tex(name, bleed(c, a), a)
def needles(p, r, x, y, q, L, cols, w=.007, ln=.075, k=34, spread=(.55, 1.0)):
    p.col(0x4A3622).line([(x, y), (x + math.cos(q) * L, y + math.sin(q) * L)], .014)
    for i in range(k):
        t = i / k; s = 1 if i % 2 else -1; a = q + s * r.uniform(*spread); l = ln * r.uniform(.7, 1.15) * (1 - .35 * t); bx, by = x + math.cos(q) * L * t, y + math.sin(q) * L * t
        p.col(rgb(cols[int(r.integers(len(cols)))]) * r.uniform(.75, 1.15)).line([(bx, by), (bx + math.cos(a) * l, by + math.sin(a) * l)], w)
PINE = (0x1E3F22, 0x2A5530, 0x376A3C, 0x234A2B)

def textures():
    for nm, w, k in (('dark_wood', 'dark_oak', 1), ('warm_wood', 'oak', 1), ('light_wood', 'birch', .8), ('red_wood', 'acacia', .9)): tex(nm, grain(S, nm, WOOD[w][0], 5, False, 1, k)); tex(nm + '_v', np.swapaxes(grain(S, nm, WOOD[w][0], 5, False, 1, k), 0, 1))
    tex('white_wood', lerp(grain(S, 'ww', WOOD['birch'][0], 5, False, 0, .5), rgb(0xE9E6DF), .82)); tex('green_wood', lerp(grain(S, 'gw', WOOD['oak'][0], 5, False, 0, .5), rgb(0x2F4F3A), .8))
    for nm, h in (('gold', 0xD9A93F), ('silver', 0xC4C9CE), ('brass', 0xB58E45), ('black_iron', 0x2A2B2D), ('chrome', 0xB9C0C5), ('steel', 0x8C9196), ('copper', 0xB66A45), ('red_metal', 0xA01F1F), ('green_metal', 0x24543A)): tex(nm, metal(S, nm, rgb(h), .05, .3, .05))
    for nm, h, k in (('red_velvet', 0x8E1820, 'velvet'), ('green_velvet', 0x23482F, 'velvet'), ('grey_linen', 0x8C8B88, 'weave'), ('beige_linen', 0xC4B59C, 'weave'), ('navy_linen', 0x2E3F5A, 'weave'), ('cream_linen', 0xE6DDCB, 'weave'), ('white_cotton', 0xEFECE6, 'weave'), ('red_knit', 0xA3222A, 'knit'), ('cream_knit', 0xE8DEC9, 'knit'), ('green_knit', 0x2C5B3B, 'knit'), ('curtain_red', 0x7E1B22, 'velvet'), ('teddy_fur', 0x9A6E43, 'wool'), ('white_fur', 0xF2EEE7, 'wool'), ('reindeer_fur', 0x7C5736, 'wool')): tex(nm, fabric(S, nm, rgb(h), k))
    yy, xx = np.mgrid[0:S, 0:S] / S; T['curtain_red'] = out(arr(T['curtain_red'])[0] * (1 + .32 * np.sin(xx * 8 * 2 * math.pi))[..., None])
    tex('leather_brown', ramp(pct(noise(S, 'lb', 3, S / 2, .6)), 0x4A2A19, 0x633A23, 0x7C4C30) * shade(noise(S, 'lb', 3, S / 2, .6), .08)[..., None]); tex('leather_black', ramp(pct(noise(S, 'lk', 3, S / 2, .6)), 0x1A1919, 0x262525, 0x353333))
    tex('fire_brick', bricks(S, 'fb', 4, 2, ramp(pct(noise(S, 'fb', 2, S / 2, .8)), 0x6E3022, 0x8B4331, 0xA2563F), 0x9A9084, .08, .7, .13)); tex('soot', ramp(pct(noise(S, 'st', 1, S / 2, 1)), 0x0E0C0B, 0x1C1816, 0x2C2623)); mv = np.abs(noise(S, 'mv', 1, 9, 1.2)); tex('marble', lerp(rgb(0xEDEBE7) * np.ones((S, S, 3)), rgb(0x8E8C8C), ((1 - sm(0, .16, mv)) * .55)[..., None])); tex('dark_marble', lerp(rgb(0x2B2C30) * np.ones((S, S, 3)), rgb(0xB9B4A8), ((1 - sm(0, .09, mv)) * .5)[..., None]))
    for nm, h in (('porcelain', 0xF1F0EC), ('plastic_black', 0x1B1C1E), ('candle_wax', 0xF0E6CF), ('candle_red', 0xA8242A), ('icing', 0xF7F2EA), ('skin_wood', 0xE0B48E), ('paint_red', 0xB0202A), ('paint_blue', 0x27457E), ('paint_white', 0xF0EEE9), ('paint_black', 0x202022), ('paint_green', 0x27603C), ('carrot', 0xD9731F), ('card_paper', 0xE9DDC6), ('water_basin', 0x86B7C9), ('lamp_shade', 0xE8D6B0), ('cocoa', 0x4B2A1A), ('stone_grey', 0x8D8B87)): flat(nm, h)
    tex('lamp_shade_on', ramp(np.clip(1 - np.abs(yy - .55) * 1.3, 0, 1), 0xE9B565, 0xFFE3A6, 0xFFF6DD)); tex('snow', ramp(pct(noise(S, 'msn', 1, S / 2, 1.2)), 0xDCE6EF, 0xECF2F7, 0xFBFCFD)); tex('coal', ramp(pct(noise(S, 'cl', 3, S / 2, .6)), 0x0F0E0E, 0x1E1C1B, 0x35302C)); tex('glow_warm', np.ones((S, S, 3), np.float32) * rgb(0xFFD58A)); tex('water_drop', np.ones((S, S, 3), np.float32) * rgb(0xBFE0EC), np.full((S, S), .55))
    e = np.minimum(np.minimum(xx, 1 - xx), np.minimum(yy, 1 - yy)); st = (sm(.05, 0, np.abs((xx + yy) % 1 - .3)) * .3); tex('clear_glass', np.ones((S, S, 3), np.float32) * rgb(0xE8F6FA), .13 + st + .3 * sm(.03, 0, e)); tex('mirror', ramp(np.clip(.35 + .35 * (1 - yy) + .3 * st / .3, 0, 1), 0x7E8E98, 0xB7C6CE, 0xEFF6F9))
    tex('candy_stripe', np.where((((xx + yy) * 4) % 1 < .5)[..., None], rgb(0xC41E2A), rgb(0xF7F3EE)) * (1 + .06 * noise(S, 'cs', 1, 9, 1))[..., None]); tex('gingerbread', ramp(pct(noise(S, 'gb', 1, S / 2, .8)), 0x8A4F24, 0xA86733, 0xBE7E45) * grit(S, 'gb', .04)); tex('pudding', ramp(pct(noise(S, 'pd', 2, S / 2, .5)), 0x25130B, 0x40221A, 0x5E3524)); tex('roast', ramp(pct(noise(S, 'ro', 1, S / 2, .9)), 0x7E3F14, 0xAE6426, 0xD08B42)); tex('ham', ramp(pct(noise(S, 'hm', 1, S / 2, .9)), 0xA64C3A, 0xC76B56, 0xDD8E78)); tex('cake_crumb', ramp(pct(noise(S, 'cc', 3, S / 2, .4)), 0x5A3420, 0x74472C, 0x8E5B3B)); tex('mash', ramp(pct(noise(S, 'ma', 2, S / 2, .7)), 0xE3D09A, 0xF0E1B2, 0xF8EECB))
    def plaid(a, b): f, g = (xx * 4) % 1, (yy * 4) % 1; c = np.ones((S, S, 3), np.float32) * rgb(a); c = c * np.where(f < .45, .6, 1)[..., None] * np.where(g < .45, .6, 1)[..., None]; c = np.where((np.abs(f - .72) < .05)[..., None] | (np.abs(g - .72) < .05)[..., None], rgb(b), c); return c * (1 + .05 * noise(S, a, 8, S / 2, .1))[..., None]
    tex('plaid_red', plaid(0xA52028, 0xE8DCC0)); tex('plaid_green', plaid(0x2F6440, 0xD9B45A)); tex('plaid_blue', plaid(0x35507E, 0xE6E2D6))
    # rugs, quilt, wrapping papers
    p = Paint(S); p.col(0x7A1E24); p.poly([(0, 0), (1, 0), (1, 1), (0, 1)]); p.col(0xD8BC7A)
    for q in (.06, .12): p.line([(q, q), (1 - q, q), (1 - q, 1 - q), (q, 1 - q), (q, q)], .022)
    p.col(0x1F3A4E).oval(.5, .5, .3, .3); p.col(0xD8BC7A); [p.leaf(.5, .5, .27, .05, k * math.pi / 4, rgb(0xD8BC7A)) for k in range(8)]; c, a = p.img(); tex('rug', c * (.9 + .12 * (np.sin(yy * S * 1.57) > 0))[..., None]); tex('quilt', np.where((((xx * 4).astype(int) + (yy * 4).astype(int)) % 2 == 0)[..., None], rgb(0x8E2A30), rgb(0xE7DCC6)) * (1 - .25 * sm(.1, 0, np.minimum(np.minimum((xx * 4) % 1, 1 - (xx * 4) % 1), np.minimum((yy * 4) % 1, 1 - (yy * 4) % 1))))[..., None])
    base = [0xA91F28, 0x1F5A38, 0x23406E, 0xEDE4D2, 0xB88A35, 0x8A5C35]
    for i, b in enumerate(base):
        p = Paint(S, True); p.col(b); p.poly([(0, 0), (1, 0), (1, 1), (0, 1)]); r = seed(('pp', i)); f = [0xF5EBD8, 0xE6C264, 0xF2F6FA, 0xB3242C, 0xFFF1C9, 0xEDE4D2][i]
        for gx in range(4):
            for gy in range(4):
                x, y = gx / 4 + .125 + (gy % 2) * .125, gy / 4 + .125
                if i in (0, 4): p.col(f).oval(x, y, .035, .035)
                elif i == 1: p.col(f); p.poly([(x, y - .07), (x + .05, y + .04), (x - .05, y + .04)])
                elif i in (2, 5): [p.col(f).line([(x - .06 * math.cos(k * 1.047), y - .06 * math.sin(k * 1.047)), (x + .06 * math.cos(k * 1.047), y + .06 * math.sin(k * 1.047))], .012) for k in range(3)]
                else: [p.leaf(x, y, .06, .028, k * 2.09 + .5, rgb(0x2C5B3B)) for k in range(3)]; p.col(f).oval(x, y, .016, .016)
        tex(f'wrap_{i}', p.img()[0])
    for i, h in enumerate((0xC9202C, 0xE2B64A, 0xF1EDE4, 0x2B4F92, 0x2C6B42, 0xC9CED4)): tex(f'ribbon_{i}', np.ones((S, S, 3), np.float32) * rgb(h) * (1 + .16 * np.sin(xx * 2 * math.pi * 3) + .03 * noise(S, i, 8, 30, 0))[..., None])
    # greenery cards
    def garl(p, r):
        for k in range(26): needles(p, r, k / 25, .46 + .05 * math.sin(k * 1.3), r.uniform(.2, 2.9) if k % 2 else -r.uniform(.2, 2.9), .3, PINE, .009, .09, 26)
        for k in range(7): p.col(0xB5202A).oval(.07 + k * .14, .47 + .07 * math.sin(k * 4), .022, .022); p.col(0xE8737A).oval(.063 + k * .14, .462 + .07 * math.sin(k * 4), .007, .007)
    card('garland', garl)
    def garl_lit(p, r):
        garl(p, r)
        for k in range(9): x, y = .05 + k * .112, .45 + .13 * math.sin(k * 2.2); p.col(0xFFE9B8).oval(x, y, .024, .024); p.col(0xFFFFFF).oval(x, y, .012, .012)
    card('garland_lit', garl_lit)
    def shopfront(p, r):
        for k in range(46): needles(p, r, r.uniform(-.02, 1.02), r.uniform(.12, .88), r.uniform(0, 6.28), .3, PINE, .009, .09, 26)
        for k in range(17): x, y, q = (k * .381966) % 1, .12 + .76 * ((k * .57) % 1), r.uniform(.05, .105); x = min(1 - q, max(q, x)); c = rgb([0xB4121E, 0xC61F28, 0x8E0E18][k % 3]); p.col(c * .5).oval(x, y, q, q); p.col(c).oval(x - q * .06, y - q * .08, q * .9, q * .9); p.col(np.minimum(1, c * 1.5 + .08)).oval(x - q * .25, y - q * .3, q * .42, q * .38); p.col(0xFFF4E4).oval(x - q * .32, y - q * .38, q * .14, q * .11)
        for k in range(40): x, y = r.uniform(.02, .98), r.uniform(.06, .94); p.col(0xFFD98C).oval(x, y, .015, .015); p.col(0xFFFBEA).oval(x, y, .008, .008)
    card('garland_shopfront', shopfront, 192)
    def frosted(p, r):
        for k in range(30):
            x, y, q = r.uniform(0, 1), r.uniform(0, 1), r.uniform(0, 6.28)
            for j in range(4):
                x2, y2 = x + math.cos(q) * .13, y + math.sin(q) * .13; p.col(0x4A3F3A).line([(x, y + .012), (x2, y2 + .012)], .02 - j * .003); p.col([0xF2F5F9, 0xDFE6EE, 0xFFFFFF][k % 3]).line([(x, y - .006), (x2, y2 - .006)], .03 - j * .004)
                if j: a = q + r.choice([-1, 1]) * r.uniform(.6, 1); p.col(0xE9EEF4).line([(x, y), (x + math.cos(a) * .1, y + math.sin(a) * .1)], .017)
                x, y, q = x2, y2, q + r.uniform(-.5, .5)
    card('frosted_branches', frosted)
    def shrub(p, r):
        for k in range(230): x, y = r.uniform(-.02, 1.02), r.uniform(0, 1); s_ = r.random() < .8 * (1 - y) + .22; c = rgb([0xF4F7FA, 0xE4EBF2][k % 2]) if s_ else rgb([0x2A4A2C, 0x1D3A22, 0x3C5E38][k % 3]); p.leaf(x, y, r.uniform(.07, .12), .034, r.uniform(0, 6.28), c)
    card('snowy_foliage', shrub)
    def wreath(bow, dots):
        def f(p, r):
            for k in range(70): a = k * 2 * math.pi / 70; needles(p, r, .5 + math.cos(a) * .33, .5 + math.sin(a) * .33, a + 1.57 + r.uniform(-.8, .8), .15, PINE, .009, .07, 20)
            for k in range(14): a = k * 2 * math.pi / 14 + .2; p.col(dots).oval(.5 + math.cos(a) * (.33 + .05 * (-1) ** k), .5 + math.sin(a) * (.33 + .05 * (-1) ** k), .025, .025); p.col(0xFFFFFF, .55).oval(.492 + math.cos(a) * (.33 + .05 * (-1) ** k), .492 + math.sin(a) * (.33 + .05 * (-1) ** k), .007, .007)
            bowdraw(p, .5, .84, .17, bow)
        return f
    def bowdraw(p, x, y, s, h):
        """Velvet bow: long notched tails, two puffed loops with a lit upper edge, wrapped knot."""
        c = rgb(h); hi = np.minimum(1, c * 1.35 + .05)
        for sg in (-1, 1):
            p.col(c * .78).poly([(x, y), (x + sg * s * .12, y + s * .1), (x + sg * s * .86, y + s * 1.3), (x + sg * s * .56, y + s * 1.24), (x + sg * s * .36, y + s * 1.5), (x - sg * s * .04, y + s * .15)]); p.col(c * 1.05).line([(x + sg * s * .1, y + s * .2), (x + sg * s * .66, y + s * 1.2)], s * .09)
            p.col(c * .5).poly([(x, y), (x + sg * s * .55, y - s * .52), (x + sg * s * 1.02, y - s * .5), (x + sg * s * 1.12, y + s * .02), (x + sg * s * .95, y + s * .42), (x + sg * s * .5, y + s * .36)])
            p.col(c).poly([(x, y), (x + sg * s * .5, y - s * .46), (x + sg * s * .98, y - s * .44), (x + sg * s * 1.06, y + s * .0), (x + sg * s * .9, y + s * .3), (x + sg * s * .5, y + s * .2)])
            p.col(c * .55).poly([(x + sg * s * .2, y - s * .04), (x + sg * s * .78, y - s * .2), (x + sg * s * .86, y + s * .06), (x + sg * s * .5, y + s * .12)]); p.col(hi).line([(x + sg * s * .2, y - s * .22), (x + sg * s * .55, y - s * .39), (x + sg * s * .92, y - s * .36)], s * .06)
        p.col(c * .6).oval(x, y, s * .24, s * .25); p.col(c * 1.1).oval(x, y - s * .02, s * .18, s * .2); p.col(hi).line([(x - s * .06, y - s * .14), (x - s * .06, y + s * .1)], s * .04)
    globals()['bowdraw'] = bowdraw
    card('velvet_bow', lambda p, r: bowdraw(p, .5, .36, .41, 0xB3141F), 128)
    card('wreath_red', wreath(0xB5202A, 0xB5202A)); card('wreath_gold', wreath(0xD9A93F, 0xE2C07A)); card('wreath_berry', wreath(0xEDE4D2, 0x8E1820))
    def leafy(cols, berries, spiky):
        def f(p, r):
            p.col(0x4C5B2C).line([(.5, .0), (.5, .75)], .02)
            for k in range(13):
                q = r.uniform(.3, 2.84); y = .02 + k * .055; p.leaf(.5, y, .33 * r.uniform(.8, 1.1), .1, q, rgb(cols[k % len(cols)]))
                if spiky: [p.col(rgb(cols[k % len(cols)])).poly([(.5 + math.cos(q) * t - .02, y + math.sin(q) * t), (.5 + math.cos(q) * t + .02, y + math.sin(q) * t), (.5 + math.cos(q + s) * (t + .06), y + math.sin(q + s) * (t + .06))]) for t in (.1, .18, .25) for s in (-.5, .5)]
            for k in range(9): x, y = .5 + r.uniform(-.12, .12), .12 + r.uniform(0, .5); p.col(berries).oval(x, y, .033, .033); p.col(0xFFFFFF, .7).oval(x - .01, y - .01, .009, .009)
        return f
    card('holly', leafy((0x1F4A28, 0x2C6236, 0x173A1F), 0xC01F28, True)); card('mistletoe', leafy((0x5F7F45, 0x76964F, 0x4C6B38), 0xF0EEDF, False))
    def poin(h):
        def f(p, r):
            p.col(0x3E6B34).line([(.5, 1), (.5, .5)], .03); [p.leaf(.5, .62 + k * .05, .36, .1, -math.pi / 2 + s * (1.1 + .3 * k), rgb(0x2C5A30)) for k in range(3) for s in (-1, 1)]
            for cx, cy, L in ((.5, .36, .3), (.26, .5, .2), (.75, .48, .21)): [p.leaf(cx, cy, L * (1 - .2 * (k % 2)), L * .3, k * 2 * math.pi / 10, rgb(h) * (.8 + .25 * (k % 3) / 2)) for k in range(10)]; [p.col(0xE3C04A).oval(cx + r.uniform(-.03, .03), cy + r.uniform(-.03, .03), .013, .013) for _ in range(5)]
        return f
    card('poinsettia_red', poin(0xB5141F)); card('poinsettia_white', poin(0xE8E2CC))
    def flame(p, r):
        for k in range(44): x = r.uniform(.12, .88); h = r.uniform(.25, .92) * (1 - abs(x - .5) * 1.15); p.col(ramp(np.array([[k / 44]]), 0xB53207, 0xF0780F, 0xFFC23A, 0xFFF2C0)[0, 0], .93); w = r.uniform(.05, .11); p.poly([(x - w, 1), (x + w, 1), (x + w * .5, 1 - h * .5), (x + r.uniform(-.06, .06), 1 - h), (x - w * .5, 1 - h * .55)])
    frames = [];
    for k in range(6): p = Paint(S); flame(p, seed(('fl', k))); c, a = p.img(); a = (a > .4).astype(np.float32); frames.append(np.dstack([bleed(c, a), a]))
    f = np.concatenate(frames); T['fire'] = out(f[..., :3], f[..., 3]); META['fire'] = {'animation': {'frametime': 3}}
    card('candle_flame', lambda p, r: (p.col(0xF09A2A), p.poly([(.5, .1), (.72, .62), (.5, .95), (.28, .62)]), p.col(0xFFE9A8), p.poly([(.5, .35), (.62, .68), (.5, .9), (.38, .68)])), 32)
    def bulbs(cols, ice=False):
        def f(p, r):
            pts = [(x / 24, .16 + .12 * math.sin(x / 24 * math.pi * 2 - math.pi / 2) + .12) for x in range(25)]; p.col(0x1E3A24 if not ice else 0xDDE3E8).line(pts, .012)
            for k in range(8):
                x, y = pts[k * 3 + 1]; h = cols[k % len(cols)]; L = (.5 + .25 * (k * 5 % 3) / 2) if ice else .1
                if ice: [p.col(h).oval(x, y + .06 + j * .095, .02, .026) for j in range(int(L / .095))]; p.col(0xDDE3E8).line([(x, y), (x, y + L)], .006)
                p.col(rgb(h)).oval(x, y + .055, .032, .05); p.col(lerp(rgb(h), np.ones(3), .7)).oval(x, y + .06, .015, .028)
        return f
    card('lights_warm', bulbs((0xFFC878, 0xFFD694))); card('lights_multi', bulbs((0xFF3B2F, 0x37D04A, 0x3F7BFF, 0xFFC02E, 0xFF5FC4))); card('lights_icicle', bulbs((0xE8F3FF, 0xCFE4FF), True))
    def stocking(h, trim, motif):
        def f(p, r):
            p.col(h).poly([(.3, .1), (.66, .1), (.66, .6), (.86, .72), (.9, .84), (.8, .93), (.5, .92), (.34, .78), (.3, .6)]); p.col(rgb(h) * .8).poly([(.3, .1), (.38, .1), (.38, .62), (.5, .92), (.34, .78), (.3, .6)]); p.col(trim).poly([(.26, .05), (.7, .05), (.7, .22), (.26, .22)]); p.col(trim).oval(.82, .83, .08, .09)
            if motif == 'flake': [p.col(0xF5F1E8).line([(.5 - .1 * math.cos(k * 1.047), .42 - .1 * math.sin(k * 1.047)), (.5 + .1 * math.cos(k * 1.047), .42 + .1 * math.sin(k * 1.047))], .016) for k in range(3)]
            elif motif == 'tree': p.col(0xE9DFC7).poly([(.5, .28), (.6, .52), (.4, .52)])
            else: [p.col(0x2C5B3B if j % 2 else 0xB5202A).line([(.31, .28 + j * .08), (.66, .28 + j * .08)], .03) for j in range(4)]
        return f
    card('stocking_red', stocking(0xA61F27, 0xF3EEE5, 'flake')); card('stocking_green', stocking(0x26593A, 0xF3EEE5, 'tree')); card('stocking_knit', stocking(0xE6DCC8, 0x8E1820, 'stripe'))
    # printed fronts
    p = Paint(128); p.col(0x7A1F26); p.poly([(0, 0), (1, 0), (1, 1), (0, 1)]); r = seed('adv')
    for k in range(24): x, y = .06 + (k % 6) * .15, .1 + (k // 6) * .215; p.col([0xE9DFC7, 0x2C5B3B, 0xD9A93F, 0xB5383F][(k * 7 + k // 6) % 4]).poly([(x, y), (x + .125, y), (x + .125, y + .17), (x, y + .17)]); p.col(0x5E1A1F if k % 4 == 0 else 0xF7F0E0).oval(x + .062, y + .085, .03, .035)
    tex('advent_front', p.img()[0])
    p = Paint(64); p.col(0x0D1A33); p.poly([(0, 0), (1, 0), (1, 1), (0, 1)]); p.col(0xF4EFD8).oval(.76, .24, .09, .09); [p.col(0xFFFFFF, .9).oval(*seed(('tv', k)).random(2), .01, .01) for k in range(30)]; p.col(0xDDE7F0).poly([(0, .72), (.4, .62), (1, .74), (1, 1), (0, 1)]); [p.col(0x1B4A34).poly([(x, .4), (x + .1, .74), (x - .1, .74)]) for x in (.2, .42, .85)]; p.col(0x6E3A24).poly([(.52, .6), (.72, .6), (.72, .76), (.52, .76)]); p.col(0xE9EEF3).poly([(.49, .61), (.62, .48), (.75, .61)]); p.col(0xFFD27A).poly([(.58, .65), (.65, .65), (.65, .72), (.58, .72)]); tex('tv_on', p.img()[0]); T['snow_scene'] = T['tv_on']
    tex('tv_off', ramp(np.clip(.2 + .5 * st / .3, 0, 1), 0x08090B, 0x1D2126)); p = Paint(64); p.col(0xE6DAC0); p.poly([(0, 0), (1, 0), (1, 1), (0, 1)]); p.col(0x2C5B3B).poly([(.5, .14), (.76, .7), (.24, .7)]); p.col(0x6B4A2E).poly([(.45, .7), (.55, .7), (.55, .82), (.45, .82)]); [p.col(0xB5202A).oval(x, y, .035, .035) for x, y in ((.45, .42), (.57, .5), (.4, .6), (.62, .63))]; p.col(0xD9A93F).oval(.5, .13, .05, .05); tex('card_front', p.img()[0])
    for nm, sgn in (('bakery_sign', 0x7A1F26), ('toy_sign', 0x23406E)): p = Paint(64); p.col(sgn); p.poly([(0, 0), (1, 0), (1, 1), (0, 1)]); p.col(0xE6C264).line([(.06, .1), (.94, .1), (.94, .9), (.06, .9), (.06, .1)], .035); [p.col(0xF5EBD8).oval(.2 + k * .2, .5, .06, .16) for k in range(4)]; tex(nm, p.img()[0])
    p = Paint(64); p.col(0xE0B48E); p.poly([(0, 0), (1, 0), (1, 1), (0, 1)]); p.col(0x1A1614).oval(.32, .38, .06, .07).oval(.68, .38, .06, .07) if False else None; p.col(0x1A1614).oval(.32, .38, .06, .07); p.col(0x1A1614).oval(.68, .38, .06, .07); p.col(0xFFFFFF).oval(.3, .36, .02, .02); p.col(0xFFFFFF).oval(.66, .36, .02, .02); p.col(0xD98872).oval(.18, .56, .08, .06); p.col(0xD98872).oval(.82, .56, .08, .06); p.col(0xF4F0E6).poly([(.25, .62), (.75, .62), (.75, .86), (.25, .86)]); p.col(0x3A2A20).line([(.25, .62), (.75, .62)], .04); [p.col(0x3A2A20).line([(.35 + k * .1, .62), (.35 + k * .1, .86)], .02) for k in range(4)]; tex('nutcracker_face', p.img()[0])
    p = Paint(64); p.col(0x9A6E43); p.poly([(0, 0), (1, 0), (1, 1), (0, 1)]); p.col(0xD9B98C).oval(.5, .66, .26, .2); p.col(0x17120F).oval(.3, .4, .06, .07); p.col(0x17120F).oval(.7, .4, .06, .07); p.col(0x17120F).oval(.5, .57, .08, .055); p.col(0x17120F).line([(.42, .74), (.5, .7), (.58, .74)], .025); tex('teddy_face', p.img()[0]); tex('jar_cookies', np.where((np.sin(xx * 14) * np.sin(yy * 14) > .1)[..., None], rgb(0xC08A4E), rgb(0x8A5A2E)))
META = {}

# ---- model language: b(x0,y0,z0,x1,y1,z1,texture) boxes, c(...) flat cards ----
def b(x0, y0, z0, x1, y1, z1, t, rot=None, faces=None, sh=True):
    f = {}
    for d in ('down', 'up', 'north', 'south', 'west', 'east'):
        tx = t if isinstance(t, str) else t.get(d, t.get('side' if d not in ('up', 'down') else 'end', t.get('all')))
        if tx is None or (faces and d not in faces): continue
        u = {'down': (x0, z0, x1, z1), 'up': (x0, z0, x1, z1), 'north': (16 - x1, 16 - y1, 16 - x0, 16 - y0), 'south': (x0, 16 - y1, x1, 16 - y0), 'west': (z0, 16 - y1, z1, 16 - y0), 'east': (16 - z1, 16 - y1, 16 - z0, 16 - y0)}[d]
        full = isinstance(tx, tuple); tx = tx[0] if full else tx; du, dv = u[2] - u[0], u[3] - u[1]; su, sv = u[0] % 16, u[1] % 16
        su = min(su, 16 - min(16, du)); sv = min(sv, 16 - min(16, dv)); uv = [0, 0, 16, 16] if full else [round(v, 3) for v in (su, sv, su + min(16, du), sv + min(16, dv))]; f[d] = {'uv': uv, 'texture': '#' + tx}
    e = {'from': [x0, y0, z0], 'to': [x1, y1, z1], 'faces': f}
    if rot: e['rotation'] = {'origin': rot[2] if len(rot) > 2 else [8, 8, 8], 'axis': rot[0], 'angle': rot[1]}
    if not sh: e['shade'] = False
    return e
def cross(t, x0=0, x1=16, y0=0, y1=16, z=8, sh=False): return [b(x0, y0, z, x1, y1, z, {'north': (t,), 'south': (t,)}, ('y', a, [8, 8, z]), sh=sh) for a in (45, -45)]
def legs(x0, z0, x1, z1, h, w, t): return [b(x, 0, z, x + w, h, z + w, t) for x in (x0, x1 - w) for z in (z0, z1 - w)]
def flame(x, y, z, s=1.0): return [b(x - s, y, z, x + s, y + 2.2 * s, z, {'north': ('candle_flame',), 'south': ('candle_flame',)}, ('y', a, [x, y, z]), sh=False) for a in (45, -45)]
def candle(x, z, y, h, t='candle_wax', w=1.0, lit=True): return [b(x - w, y, z - w, x + w, y + h, z + w, t)] + (flame(x, y + h, z) if lit else [])
def octa(x, y, z, r, t, h=None):
    """Rounded solid from three boxes."""
    h = h or r; k = .62; return [b(x - r, y - h * k, z - r * k, x + r, y + h * k, z + r * k, t), b(x - r * k, y - h * k, z - r, x + r * k, y + h * k, z + r, t), b(x - r * k, y - h, z - r * k, x + r * k, y + h, z + r * k, t), b(x - r * .84, y - h * .84, z - r * .84 * .75, x + r * .84, y + h * .84, z + r * .84 * .75, t)]
def disc(x, y0, y1, z, r, t): return [b(x - r, y0, z - r * .41, x + r, y1, z + r * .41, t), b(x - r * .41, y0, z - r, x + r * .41, y1, z + r, t), b(x - r * .76, y0 + .01, z - r * .76, x + r * .76, y1 - .01, z + r * .76, t)]

B = collections.OrderedDict(); I = collections.OrderedDict(); NAMES = {}
def title(i): return i.replace('_', ' ').title().replace(' Of ', ' of ').replace('Tv', 'TV')
def block(id, els, rec, group='christmas', on=None, name=None, **p):
    B[id] = dict(id=id, els=els, on=on, group=group, rec=rec, **p); NAMES['block.realitycraft.' + id] = name or title(id)
def item(id, rec, icon, group='christmas', name=None, **p): I[id] = dict(id=id, rec=rec, icon=icon, group=group, **p); NAMES['item.realitycraft.' + id] = name or title(id)
mc = lambda *a: ['minecraft:' + x if ':' not in x else x for x in a]

def content():
    G = 'garland'; W = 'warm_wood'; DW = 'dark_wood'
    # ---- Christmas: walls and ceilings (backs face south, against the wall) ----
    wall = dict(place='wall', soft=True, nocollide=True)
    for n, t in (('christmas_wreath', 'wreath_red'), ('golden_wreath', 'wreath_gold'), ('berry_wreath', 'wreath_berry')): block(n, [b(0, 0, 14.6, 16, 16, 14.6, {'north': (t,), 'south': (t,)}, sh=False), b(1, 1, 15.4, 15, 15, 15.4, {'north': (t,), 'south': (t,)}, ('z', 22.5, [8, 8, 15]), sh=False)], mc(*['spruce_leaves'] * 4, {'christmas_wreath': 'red_dye', 'golden_wreath': 'gold_nugget', 'berry_wreath': 'sweet_berries'}[n]), **wall)
    for n, h in (('red_stocking', 'red'), ('green_stocking', 'green'), ('knitted_stocking', 'white')): t = {'red': 'stocking_red', 'green': 'stocking_green', 'white': 'stocking_knit'}[h]; block(n, [b(1, 0, 14.2, 15, 15, 14.2, {'north': (t,), 'south': (t,)}, sh=False), b(1, 0, 15.0, 15, 15, 15.0, {'north': (t,), 'south': (t,)}, sh=False), b(7.4, 13, 14, 8.6, 15.6, 15.9, 'brass')], mc(h + '_wool', h + '_wool', 'string'), storage=1, sound='wool', **wall)
    block('christmas_garland', [b(-1, 5, 13.6, 17, 16, 13.6, {'north': (G,), 'south': (G,)}, ('x', 22.5, [8, 12, 14]), sh=False), b(0, 4, 15, 16, 16, 15, {'north': (G,), 'south': (G,)}, sh=False)], mc('spruce_leaves', 'spruce_leaves', 'string'), **wall)
    block('lit_garland', [b(-1, 5, 13.6, 17, 16, 13.6, {'north': ('garland_lit',), 'south': ('garland_lit',)}, ('x', 22.5, [8, 12, 14]), sh=False), b(0, 4, 15, 16, 16, 15, {'north': ('garland_lit',), 'south': ('garland_lit',)}, sh=False)], ['realitycraft:christmas_garland', 'minecraft:glowstone_dust'], light=9, **wall)
    for n, t, l, r in (('warm_string_lights', 'lights_warm', 11, 'yellow_dye'), ('multicolor_string_lights', 'lights_multi', 10, 'magenta_dye'), ('icicle_lights', 'lights_icicle', 11, 'light_blue_dye')): block(n, [b(0, 0, 15.5, 16, 16, 15.5, {'north': (t,), 'south': (t,)}, sh=False)], mc('string', 'glowstone_dust', r, 'iron_nugget'), light=l, **wall)
    block('advent_calendar', [b(1, 1, 14.4, 15, 15, 16, {'north': ('advent_front',), 'all': DW})], mc('paper', 'paper', 'red_dye', 'stick', 'cocoa_beans'), use='advent', place='wall')
    block('christmas_card_display', [b(0, 13.2, 15.3, 16, 13.5, 15.6, 'red_velvet')] + [b(x, y, 15.0, x + 4, y + 5, 15.2, {'north': ('card_front',), 'all': 'card_paper'}, ('z', a, [x + 2, y + 5, 15])) for x, y, a in ((.8, 8, 0), (6, 7.6, 22.5), (11, 8.2, 0))], mc('paper', 'paper', 'paper', 'string', 'green_dye'), **wall)
    block('mistletoe', [e for e in cross('mistletoe', 3, 13, 5, 16)] + [b(6.6, 14.6, 6.6, 9.4, 15.8, 9.4, 'red_velvet')], mc('oak_leaves', 'oak_leaves', 'white_dye'), place='ceiling', soft=True, nocollide=True)
    block('holly_sprig', [e for e in cross('holly', 3, 13, 5, 16)], mc('oak_leaves', 'oak_leaves', 'sweet_berries'), place='ceiling', soft=True, nocollide=True)
    pot = [b(5, 0, 5, 11, 5, 11, {'all': 'paint_red'}), b(4.6, 4.2, 4.6, 11.4, 5.4, 11.4, 'gold')]
    for n, d in (('red_poinsettia', 'red_dye'), ('white_poinsettia', 'white_dye')): t = 'poinsettia_' + n.split('_')[0]; block(n, pot + cross(t, 0, 16, 2.5, 18.5), mc('flower_pot', 'oak_leaves', d), soft=True, name=title(n))
    # ---- candles, lanterns, ornaments for tables ----
    block('candle_trio', disc(8, 0, .8, 8, 6, 'brass') + candle(5.4, 9, .8, 6) + candle(10.2, 9.6, .8, 4.4) + candle(8.4, 5.6, .8, 7.6), mc('candle', 'candle', 'candle', 'gold_nugget'), light=12, flame=[8.4, 10.5, 5.6])
    block('advent_candles', [b(2, 0, 2, 14, .6, 14, 'dark_wood')] + [b(0, .4, 8, 16, 8, 8, {'north': (G,), 'south': (G,)}, ('y', a), sh=False) for a in (0, 45, -45)] + [e for x, z in ((4, 4), (12, 4), (4, 12), (12, 12)) for e in candle(x, z, .6, 7, 'candle_red')], mc('red_candle', 'red_candle', 'red_candle', 'red_candle', 'spruce_leaves'), light=13, flame=[8, 10, 8])
    block('window_candle', disc(8, 0, .7, 8, 2.6, 'brass') + candle(8, 8, .7, 8, 'candle_wax', .8), mc('candle', 'copper_ingot'), light=9, flame=[8, 11, 8])
    block('candle_lantern', [b(4, 0, 4, 12, 1, 12, 'black_iron'), b(4, 11, 4, 12, 12, 12, 'black_iron'), b(6, 12, 6, 10, 13.4, 10, 'black_iron'), b(5, 1, 5, 11, 11, 11, 'clear_glass')] + [b(x, 1, z, x + .8, 11, z + .8, 'black_iron') for x in (4, 11.2) for z in (4, 11.2)] + candle(8, 8, 1, 5, w=1.3), mc('lantern', 'candle', 'glass_pane'), light=14, flame=[8, 7.4, 8])
    star = [b(1, 7, 7, 15, 9, 9, 'gold', ('z', a)) for a in (0, 45, -45)] + [b(7, 1, 7, 9, 15, 9, 'gold')] + [b(5.5, 5.5, 5.5, 10.5, 10.5, 10.5, 'glow_warm', sh=False)]
    block('star_lantern', star, mc('gold_ingot', 'glowstone_dust', 'glass_pane'), light=13)
    for n, t, r in (('giant_red_bauble', 'paint_red', 'red_dye'), ('giant_gold_bauble', 'gold', 'gold_ingot')): block(n, octa(8, 6.6, 8, 6.6, t) + [b(6.6, 13, 6.6, 9.4, 14.4, 9.4, 'brass')], mc('glass', 'glass', r), sound='glass')
    block('bell_cluster', [b(5, 13, 7, 11, 16, 9, 'red_velvet')] + [e for x, y in ((4.6, 5), (11.4, 6.4)) for e in [b(x - 3, y, 5, x + 3, y + 1.4, 11, 'gold'), b(x - 2.3, y + 1.4, 5.7, x + 2.3, y + 5, 10.3, 'gold'), b(x - 1.3, y + 5, 6.7, x + 1.3, y + 6.4, 9.3, 'gold'), b(x - .7, y - 1.2, 7.3, x + .7, y, 8.7, 'brass')]], mc('gold_ingot', 'gold_ingot', 'red_wool'), use='bells', place='ceiling')
    # ---- figures and toys ----
    def house(base, roof, trim, tall=0): return [b(2, 0, 3, 14, 1, 13, 'snow'), b(3, 1, 4, 13, 8, 12, base)] + [b(2 + k, 8 + k, 3.4, 14 - k, 9 + k, 12.6, roof) for k in range(6)] + [b(6.6, 1, 3.7, 9.4, 5, 4, trim), b(4, 4, 3.8, 5.8, 6, 4, 'glow_warm', sh=False), b(10.2, 4, 3.8, 12, 6, 4, 'glow_warm', sh=False), b(10.5, 9, 7, 12, 15, 8.6, base)]
    block('gingerbread_house', house('gingerbread', 'icing', 'candy_stripe') + [e for x in (2.4, 13.6) for e in [b(x - .5, 1, 3, x + .5, 7, 4, 'candy_stripe')]], mc('bread', 'cocoa_beans', 'sugar', 'sugar', 'honey_bottle'), light=6)
    block('christmas_village_house', house('fire_brick', 'snow', 'dark_wood'), mc('brick', 'brick', 'snowball', 'glowstone_dust'), light=9)
    block('christmas_village_church', house('stone_grey', 'snow', 'dark_wood') + [b(5.8, 8, 3.2, 10.2, 18, 7.4, 'stone_grey'), b(5.2, 18, 2.6, 10.8, 19, 8, 'snow'), b(6.4, 19, 3.8, 9.6, 21.5, 6.8, 'snow'), b(7.5, 21.5, 4.8, 8.5, 25, 5.8, 'gold'), b(6.6, 23, 4.9, 9.4, 23.9, 5.7, 'gold')], mc('stone_bricks', 'stone_bricks', 'snowball', 'glowstone_dust'), light=9)
    def nut(coat): return [b(3.5, 0, 4.5, 12.5, 1, 11.5, 'dark_wood')] + [b(x, 1, 6.4, x + 2.6, 7, 9.6, 'paint_white') for x in (4.8, 8.6)] + [b(x, 1, 6, x + 2.8, 4, 10, 'paint_black') for x in (4.7, 8.5)] + [b(4.4, 7, 5.6, 11.6, 13, 10.4, coat), b(7.4, 7, 5.4, 8.6, 13, 5.7, 'gold'), b(4.3, 7.6, 5.5, 11.7, 8.5, 10.5, 'paint_black'), b(2.4, 7.4, 6.4, 4.4, 13, 9.4, coat), b(11.6, 7.4, 6.4, 13.6, 13, 9.4, coat), b(2.2, 12.4, 6, 4.8, 13.4, 9.8, 'gold'), b(11.2, 12.4, 6, 13.8, 13.4, 9.8, 'gold'), b(5.2, 13, 5.2, 10.8, 18, 10.6, {'north': ('nutcracker_face',), 'all': 'skin_wood'}), b(5, 18, 5, 11, 23, 10.8, 'paint_black'), b(4.9, 18, 4.9, 11.1, 19, 10.9, 'gold')]
    block('red_nutcracker', nut('paint_red'), mc('oak_planks', 'oak_planks', 'red_dye', 'gold_nugget')); block('blue_nutcracker', nut('paint_blue'), mc('oak_planks', 'oak_planks', 'blue_dye', 'gold_nugget'))
    block('snow_globe', disc(8, 0, 2.6, 8, 5, 'dark_wood') + [b(4.4, 1, 3, 11.6, 1.6, 13, 'gold')] + octa(8, 7.4, 8, 5.2, 'clear_glass') + [b(4.6, 2.6, 4.6, 11.4, 3.8, 11.4, 'snow'), b(6.9, 3.8, 6.9, 9.1, 5.2, 9.1, 'paint_green'), b(7.3, 5.2, 7.3, 8.7, 6.8, 8.7, 'paint_green'), b(7.7, 6.8, 7.7, 8.3, 8.4, 8.3, 'paint_green')], mc('glass', 'snowball', 'spruce_sapling', 'oak_slab'), use='snow_globe', sound='glass')
    block('music_box', [b(3, 0, 4, 13, 5, 12, 'dark_wood'), b(2.6, 5, 3.6, 13.4, 5.8, 12.4, 'gold')] + disc(8, 5.8, 6.4, 8, 3, 'red_velvet') + [b(7.3, 6.4, 7.3, 8.7, 11, 8.7, 'paint_white'), b(6.4, 7.6, 6.4, 9.6, 8.6, 9.6, 'red_velvet'), b(13, 2, 7.4, 14.6, 2.8, 8.2, 'brass')], mc('note_block', 'gold_nugget', 'red_wool'), use='music')
    block('teddy_bear', [b(4.4, 1, 5.4, 11.6, 8.6, 11, 'teddy_fur'), b(4, 8, 4.8, 12, 15, 11.4, {'north': ('teddy_face',), 'all': 'teddy_fur'}), b(3, 13.4, 7.4, 5.6, 16.2, 9, 'teddy_fur'), b(10.4, 13.4, 7.4, 13, 16.2, 9, 'teddy_fur'), b(2.6, 3.6, 4.6, 4.8, 8.4, 8, 'teddy_fur'), b(11.2, 3.6, 4.6, 13.4, 8.4, 8, 'teddy_fur'), b(3.6, 0, 1.4, 6.8, 3, 8, 'teddy_fur'), b(9.2, 0, 1.4, 12.4, 3, 8, 'teddy_fur'), b(5.6, 7.6, 4.4, 10.4, 8.8, 5.2, 'red_velvet')], mc('brown_wool', 'brown_wool', 'string', 'black_dye'), sound='wool')
    def wheel(x, y, z, r=1.4): return [b(x, y - r, z - r * .6, x + .6, y + r, z + r * .6, 'paint_black'), b(x, y - r * .6, z - r, x + .6, y + r * .6, z + r, 'paint_black')]
    block('toy_train', [b(5.4, 1.6, 1, 10.6, 3, 15, 'black_iron'), b(6, 3, 1.6, 10, 6.4, 9, 'paint_red'), b(6.4, 6.4, 2, 9.6, 7, 8.6, 'paint_red'), b(7.2, 7, 3, 8.8, 10, 4.6, 'gold'), b(5.4, 3, 9, 10.6, 10, 14.4, 'paint_green'), b(4.8, 10, 8.6, 11.2, 10.8, 14.8, 'paint_black'), b(5.2, 6, 10.4, 10.8, 8.8, 13, 'glow_warm'), b(7, 3.6, 1, 9, 5.4, 1.6, 'gold')] + [e for x in (4.8, 10.6) for z in (3, 7, 12) for e in wheel(x, 1.4, z)], mc('iron_ingot', 'red_dye', 'gold_nugget', 'iron_nugget'), use='train', sound='metal')
    block('toy_train_track', [b(x, 0, 1.6 + 3.2 * k, x + 12, .4, 2.8 + 3.2 * k, 'dark_wood') for k in range(5) for x in (2,)] + [b(4.6, .4, 0, 5.4, .9, 16, 'steel'), b(10.6, .4, 0, 11.4, .9, 16, 'steel')], mc('iron_nugget', 'iron_nugget', 'stick'), nocollide=True)
    block('santa_sack', octa(8, 6, 8, 6, 'red_velvet', 6) + [b(5.6, 11, 5.6, 10.4, 13.4, 10.4, 'red_velvet'), b(5.2, 11, 5.2, 10.8, 11.8, 10.8, 'gold'), b(6, 13.4, 6, 9, 15.4, 9, 'wrap_1')], mc('red_wool', 'red_wool', 'leather', 'string'), storage=3, sound='wool')
    block('snowman', octa(8, 4.4, 8, 5.4, 'snow', 4.4) + octa(8, 11.6, 8, 4.2, 'snow', 4) + octa(8, 17.6, 8, 3, 'snow', 3) + [b(4.4, 14.4, 4.4, 11.6, 15.8, 11.6, 'red_knit'), b(9.6, 9.6, 3.6, 11.2, 14.8, 4.4, 'red_knit'), b(7.5, 17, 2.4, 8.5, 18, 5.2, 'carrot'), b(6.2, 18.6, 4.8, 7, 19.4, 5.4, 'coal'), b(9, 18.6, 4.8, 9.8, 19.4, 5.4, 'coal'), b(3.8, 20, 3.8, 12.2, 20.8, 12.2, 'paint_black'), b(5.4, 20.8, 5.4, 10.6, 25.4, 10.6, 'paint_black'), b(5.3, 20.8, 5.3, 10.7, 21.9, 10.7, 'red_velvet'), b(11, 12, 7.6, 18, 12.7, 8.3, 'dark_wood', ('z', 22.5, [11, 12, 8])), b(-2, 12, 7.6, 5, 12.7, 8.3, 'dark_wood', ('z', -22.5, [5, 12, 8]))] + [b(7.5, y, 3.4, 8.5, y + 1, 4.2, 'coal') for y in (10, 12.4)], mc('snow_block', 'snow_block', 'carrot', 'stick', 'coal'), sound='snow', tall=True)
    block('reindeer', legs(5, 2, 11, 14, 9, 1.6, 'reindeer_fur') + [b(4.8, 9, 1.6, 11.2, 14.4, 14.4, 'reindeer_fur'), b(5, 11, 1.2, 11, 14, 1.8, 'white_fur'), b(6, 13, -.6, 10, 20, 3, 'reindeer_fur'), b(5.6, 18, -4.4, 10.4, 22, 1.4, 'reindeer_fur'), b(6.2, 18, -5.4, 9.8, 20.4, -4.4, 'reindeer_fur'), b(7.2, 19.2, -6.2, 8.8, 20.6, -5.2, 'paint_red'), b(5.7, 14.6, -1, 10.3, 16, 3.4, 'red_velvet'), b(7.3, 13.6, -1.4, 8.7, 15, -.6, 'gold'), b(6.6, 13, 14.4, 9.4, 15.6, 15.6, 'white_fur')] + [e for s in (-1, 1) for e in [b(8 + s * 2 - .5, 22, -1, 8 + s * 2 + .5, 28, 0, 'light_wood', ('z', -22.5 * s, [8 + s * 2, 22, -.5])), b(8 + s * 4.6 - .4, 25, -1, 8 + s * 4.6 + .4, 30, 0, 'light_wood', ('z', 22.5 * s, [8 + s * 4.6, 25, -.5]))]], mc('leather', 'leather', 'stick', 'stick', 'red_dye'), tall=True)
    block('christmas_sleigh', [b(1, 3, 1, 15, 4.4, 15, 'red_wood'), b(1, 4.4, 1, 2.4, 10, 15, 'paint_red'), b(13.6, 4.4, 1, 15, 10, 15, 'paint_red'), b(2.4, 4.4, 13.4, 13.6, 14, 15, 'paint_red'), b(2.4, 4.4, 1, 13.6, 8, 2.2, 'paint_red'), b(2.4, 4.4, 8, 13.6, 7.4, 13.4, 'green_velvet'), b(.8, 10, .8, 2.6, 10.8, 15.2, 'gold'), b(13.4, 10, .8, 15.2, 10.8, 15.2, 'gold')] + [b(x, 0, -3, x + 1, 1, 18, 'gold') for x in (1.6, 13.4)] + [b(x, 1, z, x + 1, 3, z + 1, 'gold') for x in (1.6, 13.4) for z in (3, 12)] + [b(x, 1, -3.6, x + 1, 5, -2.6, 'gold') for x in (1.6, 13.4)], mc('oak_planks', 'oak_planks', 'red_dye', 'green_wool', 'gold_ingot'), sit=.42)
    # ---- larger scenery ----
    def fireplace(m, top, lit):
        e = [b(0, 0, 2, 16, 1.4, 16, m), b(0, 1.4, 4, 3.4, 13, 16, m), b(12.6, 1.4, 4, 16, 13, 16, m), b(3.4, 10, 4, 12.6, 13, 16, m), b(3.4, 1.4, 14.6, 12.6, 10, 16, 'soot'), b(-1, 13, 2, 17, 15, 16, top)] + [b(4 + k, 1.4 + k * .8, 8, 12 - k, 3 + k * .8, 9.6 + k, W if k else DW) for k in range(2)] + [b(4, 1.4, 11, 12, 3, 12.6, DW)]
        return e + ([b(3.6, 2, z, 12.4, 10, z, {'north': ('fire',), 'south': ('fire',)}, sh=False) for z in (8.6, 11.6)] if lit else [])
    for n, m, t, r in (('brick_fireplace', 'fire_brick', 'dark_wood', 'bricks'), ('marble_fireplace', 'marble', 'marble', 'calcite')): block(n, fireplace(m, t, False), mc(r, r, r, 'campfire', 'oak_slab'), on=fireplace(m, t, True), light=14, toggle=True, start_on=True, use='fireplace', flame=[8, 5, 9], sound='stone')
    block('mantel_garland', [b(-1, -4, 2.2, 17, 5, 2.2, {'north': ('garland_lit',), 'south': ('garland_lit',)}, sh=False), b(-1, -1, 3, 17, 6, 3, {'north': (G,), 'south': (G,)}, sh=False), b(0, 0, 3, 16, .1, 12, 'white_fur')] + candle(4, 9, .1, 5) + candle(12, 9, .1, 5) + candle(12, 6, .1, 3), ['realitycraft:lit_garland', 'minecraft:candle', 'minecraft:candle'], light=11, flame=[4, 7, 9], nocollide=True, soft=True)
    block('firewood_stack', [b(0, 0, 3, .8, 13, 13, 'black_iron'), b(15.2, 0, 3, 16, 13, 13, 'black_iron'), b(0, 0, 3, 16, .8, 13, 'black_iron')] + [b(1 + 2.8 * k + (j % 2) * 1.2, .8 + j * 2.6, 3.4, 3.6 + 2.8 * k + (j % 2) * 1.2, 3.3 + j * 2.6, 12.6, {'end': 'dark_wood_v', 'side': 'dark_wood_v', 'north': 'light_wood', 'south': 'light_wood'}) for j in range(4) for k in range(5 if j % 2 == 0 else 4)], mc('oak_log', 'oak_log', 'iron_nugget'))
    block('candy_cane_post', [b(6.6, 0, 6.6, 9.4, 22, 9.4, 'candy_stripe'), b(6.6, 22, 3.6, 9.4, 24.8, 9.4, 'candy_stripe'), b(6.6, 18, 2.4, 9.4, 24, 5, 'candy_stripe')] + [b(5.6, 9.6, 6, 10.4, 11.4, 10, 'red_velvet')], mc('sugar', 'sugar', 'red_dye', 'stick'), tall=True)
    lamp = [b(5, 0, 5, 11, 1.6, 11, 'green_metal'), b(6.2, 1.6, 6.2, 9.8, 4, 9.8, 'green_metal'), b(7, 4, 7, 9, 21, 9, 'green_metal'), b(5.4, 21, 5.4, 10.6, 22, 10.6, 'green_metal'), b(5.8, 22, 5.8, 10.2, 28, 10.2, 'lamp_shade_on', sh=False), b(5, 28, 5, 11, 29, 11, 'green_metal'), b(6.4, 29, 6.4, 9.6, 30.4, 9.6, 'snow')]
    block('festive_streetlight', lamp + [b(1, 11, 6.4, 15, 22, 6.4, {'north': ('wreath_red',), 'south': ('wreath_red',)}, sh=False)], mc('iron_ingot', 'iron_ingot', 'lantern', 'spruce_leaves'), light=15, tall=True, sound='metal')
    globe = lambda x, y, z, r=2.2: [{**e, 'shade': False} for e in octa(x, y, z, r, 'lamp_shade_on')]
    block('globe_street_lamp', [b(4.6, 0, 4.6, 11.4, 1.4, 11.4, 'black_iron'), b(6, 1.4, 6, 10, 5, 10, 'black_iron'), b(7, 5, 7, 9, 22, 9, 'black_iron'), b(1.6, 19, 7.4, 14.4, 20, 8.6, 'black_iron'), b(2.2, 20, 7.3, 3.8, 21.2, 8.7, 'black_iron'), b(12.2, 20, 7.3, 13.8, 21.2, 8.7, 'black_iron')] + globe(3, 23, 8) + globe(13, 23, 8) + globe(8, 25.6, 8, 2.8), mc('iron_ingot', 'glowstone', 'white_stained_glass'), light=15, tall=True, sound='metal')
    block('snowy_iron_fence', [b(x, 0, 7.4, x + 1.1, 13.4, 8.6, 'black_iron') for x in (.9, 3.5, 6.2, 8.8, 11.4, 14)] + [b(0, 2, 7.2, 16, 3.2, 8.8, 'black_iron'), b(0, 11, 7.2, 16, 12.2, 8.8, 'black_iron'), b(0, 12.2, 6.9, 16, 13, 9.1, 'snow')], mc('iron_bars', 'snowball', 'iron_nugget'), sound='metal')
    block('snowy_stone_urn', [b(3, 0, 3, 13, 9, 13, 'stone_grey'), b(2.2, 0, 2.2, 13.8, 1.6, 13.8, 'stone_grey'), b(2, 9, 2, 14, 10.4, 14, 'stone_grey'), b(1.8, 10.4, 1.8, 14.2, 11.4, 14.2, 'snow'), b(6.4, 11.4, 6.4, 9.6, 13.4, 9.6, 'stone_grey')] + disc(8, 13.4, 16, 8, 3.6, 'stone_grey') + disc(8, 16, 20, 8, 5.2, 'stone_grey') + disc(8, 20, 21.2, 8, 6.2, 'stone_grey') + disc(8, 21.2, 22.4, 8, 5.8, 'snow'), mc('stone_bricks', 'flower_pot', 'snowball'), tall=True, sound='stone')
    SF = 'snowy_foliage'; allf = {'all': (SF,)}
    block('snowy_shrub', [b(2, 0, 2, 14, 11, 14, allf), b(.5, 1.5, 3.4, 15.5, 9, 12.6, allf), b(3.4, 1.5, .5, 12.6, 9, 15.5, allf), b(4, 10.6, 4, 12, 13, 12, allf)] + cross(SF, -1.5, 17.5, 0, 15), mc('oak_leaves', 'snowball', 'snowball'), soft=True)
    FB = 'frosted_branches'; block('frosted_branches', [b(0, 0, 0, 16, 16, 16, {'all': (FB,)})] + cross(FB, -5, 21, -4, 20) + [b(-4, 8, -4, 20, 8, 20, {'up': (FB,), 'down': (FB,)}, sh=False)], mc('stick', 'stick', 'snowball', 'snowball'), soft=True)
    SG = 'garland_shopfront'; block('storefront_garland', [b(-2, -2, 13, 18, 18, 13, {'north': (SG,), 'south': (SG,)}, sh=False), b(0, 0, 10.6, 16, 16, 10.6, {'north': (SG,), 'south': (SG,)}, ('x', 22.5, [8, 8, 12]), sh=False), b(0, 0, 15.6, 16, 16, 15.6, {'north': (SG,), 'south': (SG,)}, sh=False)], ['realitycraft:lit_garland', 'realitycraft:ornament_red_bauble', 'realitycraft:ornament_red_bauble'], light=12, **wall)
    block('velvet_wall_bow', [b(-4, -8, 11.6, 20, 16, 11.6, {'north': ('velvet_bow',), 'south': ('velvet_bow',)}, sh=False), b(6, 6, 11.4, 10, 10, 15.9, 'red_velvet')], mc('red_wool', 'red_wool', 'string', 'red_dye'), sound='wool', **wall)
    bench = lambda w, m: [b(0, 6, 3, 16, 7.2, 5.4, w), b(0, 6, 6, 16, 7.2, 8.4, w), b(0, 6, 9, 16, 7.2, 11.4, w), b(0, 9, 13, 16, 11.4, 14.2, w), b(0, 12.4, 13, 16, 14.8, 14.2, w)] + [b(x, 0, 3, x + 1, 6, 4, m) for x in (1, 14)] + [b(x, 0, 13, x + 1, 15, 14, m) for x in (1, 14)] + [b(x, 5, 3, x + 1, 6, 14, m) for x in (1, 14)]
    block('snowy_bench', bench(W, 'black_iron') + [b(0, 7.2, 3, 16, 8.4, 11.4, 'snow'), b(0, 14.8, 12.8, 16, 15.9, 14.4, 'snow')], mc('oak_slab', 'oak_slab', 'iron_nugget', 'snowball'), sit=.5)
    stall = lambda awn, sign: [b(0, 0, 4, 16, 1, 16, DW), b(0, 1, 4, 16, 11, 5.4, DW), b(0, 11, 2.6, 16, 12.2, 16, W), b(0, 12.2, 14, 1.2, 28, 15.2, W), b(14.8, 12.2, 14, 16, 28, 15.2, W), b(-.5, 27, 1, 16.5, 28, 16, awn), b(-.5, 24.6, 1, 16.5, 27, 1.8, awn), b(1, 2.6, 3.7, 15, 9.6, 4, {'north': (sign,), 'all': 'gold'})]
    block('bakery_stall', stall('plaid_red', 'bakery_sign') + [b(2 + k * 4, 12.2, 6, 5 + k * 4, 13.6, 9, 'gingerbread') for k in range(3)], mc('oak_planks', 'oak_planks', 'red_wool', 'bread'), tall=True, storage=3); block('toy_stall', stall('plaid_blue', 'toy_sign') + [b(2, 12.2, 6, 5, 16, 9, 'wrap_0'), b(6.4, 12.2, 7, 9.4, 15, 10, 'wrap_2'), b(11, 12.2, 6, 13.6, 17, 9, 'teddy_fur')], mc('oak_planks', 'oak_planks', 'blue_wool', 'slime_ball'), tall=True, storage=3)
    table = lambda t: [b(0, 12, 0, 16, 14, 16, t)] + legs(1, 1, 15, 15, 12, 2, DW) + [b(1, 4, 1, 15, 5, 15, DW)]
    block('gift_wrapping_station', table(W) + [b(2, 14, 3, 7, 17, 8, 'wrap_0'), b(4, 14, 3, 5, 17.1, 8, 'ribbon_1'), b(9, 14, 2, 15, 15.4, 3.4, 'wrap_1'), b(9, 14, 4, 15, 15.4, 5.4, 'wrap_2'), b(9, 14, 6, 15, 15.4, 7.4, 'wrap_4'), b(3, 5, 4, 13, 8, 12, 'wrap_3'), b(9, 14, 10, 11, 14.4, 14, 'steel'), b(12, 14, 10, 14, 15.6, 12, 'ribbon_0')], mc('crafting_table', 'paper', 'paper', 'string', 'red_dye'), use='wrap_station')
    block('ornament_crafting_station', table(DW) + octa(4, 15.8, 4.4, 1.8, 'paint_red') + octa(8, 15.8, 4.4, 1.8, 'gold') + octa(12, 15.8, 4.4, 1.8, 'paint_blue') + [b(2.4, 14, 9, 13.6, 14.6, 14, 'steel')] + [b(3.4 + k * 2.4, 14.6, 10.6, 4.8 + k * 2.4, 16, 12, t) for k, t in enumerate(('paint_green', 'paint_white', 'gold', 'candle_red'))], mc('crafting_table', 'glass_pane', 'gold_nugget', 'glass_pane'), use='ornament_station')
    block('hot_cocoa_stand', table('red_wood') + disc(5, 14, 20, 8, 3, 'steel') + [b(3, 20, 6, 7, 21, 10, 'black_iron'), b(4.4, 15, 4, 5.6, 16, 5.4, 'brass')] + [b(10, 14, z, 12.6, 16.6, z + 2.6, 'paint_red') for z in (4, 9)] + [b(10.4, 16.6, z + .4, 12.2, 16.7, z + 2.2, 'cocoa') for z in (4, 9)], mc('cauldron', 'cocoa_beans', 'oak_planks', 'milk_bucket'), use='cocoa')
    block('pinecone_basket', [b(3, 0, 3, 13, .8, 13, W), b(3, .8, 3, 13, 5, 4, W), b(3, .8, 12, 13, 5, 13, W), b(3, .8, 4, 4, 5, 12, W), b(12, .8, 4, 13, 5, 12, W)] + [e for x, z in ((6, 6), (10, 6.4), (6.4, 10), (10, 10)) for e in octa(x, 5, z, 1.7, 'cake_crumb', 2.2)], mc('stick', 'stick', 'spruce_sapling', 'wheat'))
    block('christmas_rug', [b(0, 0, 0, 16, .6, 16, {'up': ('rug',), 'all': 'red_velvet'})], mc('red_wool', 'red_carpet', 'gold_nugget'), nocollide=True, sound='wool')
    # ---- Christmas dinner, placeable ----
    plate = disc(8, 0, .7, 8, 6.4, 'porcelain'); dish = dict(soft=True)
    block('roast_turkey', plate + octa(8, 4, 8.6, 4, 'roast', 3.2) + [b(3.6, 2, 3.4, 5.6, 4, 7, 'roast'), b(10.4, 2, 3.4, 12.4, 4, 7, 'roast'), b(3.9, 2.4, 2, 5.3, 3.6, 3.4, 'paint_white'), b(10.7, 2.4, 2, 12.1, 3.6, 3.4, 'paint_white')] + [b(3, .7, 11, 5, 2, 13, 'paint_green'), b(11, .7, 11, 13, 2, 13, 'carrot')], mc('cooked_chicken', 'cooked_chicken', 'potato', 'carrot'), servings=6, food=(6, .7), **dish)
    block('glazed_ham', plate + octa(8, 3.8, 8, 4.2, 'ham', 3) + [b(7, 3, 2.4, 9, 5, 4, 'paint_white')], mc('cooked_porkchop', 'cooked_porkchop', 'honey_bottle'), servings=5, food=(6, .7), **dish)
    block('christmas_pudding', plate + octa(8, 4, 8, 4, 'pudding', 3.4) + [b(5.4, 6, 5.4, 10.6, 7.6, 10.6, 'icing'), b(7.2, 7.6, 7.2, 8.8, 9, 8.8, 'candle_red')], mc('sweet_berries', 'wheat', 'sugar', 'egg'), servings=5, food=(4, .5), **dish)
    block('yule_log', [b(1, 0, 4, 15, .7, 12, 'porcelain'), b(2, .7, 5, 14, 5, 11, {'east': 'cake_crumb', 'west': 'cake_crumb', 'all': 'cocoa'}), b(3, 5, 5.6, 13, 5.5, 10.4, 'cocoa'), b(6, 5.5, 7, 7.4, 6.6, 8.4, 'candle_red'), b(8, 5.5, 7.6, 10, 5.9, 9.4, 'paint_green')], mc('cocoa_beans', 'wheat', 'egg', 'sugar'), servings=6, food=(3, .4), **dish)
    block('cookie_plate', plate + [b(x, .7 + y, z, x + 3.6, 1.5 + y, z + 3.6, t) for x, y, z, t in ((3.4, 0, 4, 'gingerbread'), (7.6, 0, 4.4, 'icing'), (4.6, 0, 8.4, 'icing'), (8.6, 0, 8.6, 'gingerbread'), (6.2, .8, 6.2, 'gingerbread'))], mc('cookie', 'cookie', 'cookie', 'sugar'), servings=6, food=(2, .2), **dish)
    # ---- furniture ----
    F = dict(group='furniture')
    def sofa(t, l=True, r=True): return [b(0, 2, 1, 16, 6, 16, t), b(0.6, 6, 0.6, 15.4, 9, 12, t), b(0, 6, 12, 16, 17, 16, t)] + ([b(0, 6, 1, 2.6, 12, 12, t)] if l else []) + ([b(13.4, 6, 1, 16, 12, 12, t)] if r else []) + legs(1, 2, 15, 15, 2, 1.4, DW)
    for n, t, r in (('grey_sofa', 'grey_linen', 'light_gray_wool'), ('beige_sofa', 'beige_linen', 'white_wool'), ('red_velvet_sofa', 'red_velvet', 'red_wool'), ('leather_sofa', 'leather_brown', 'leather')): block(n, sofa(t), mc(r, r, r, 'oak_planks'), sit=.52, sound='wool', **F)
    block('armchair', sofa('green_velvet') + [b(3, 9, 9, 13, 14, 12, 'cream_knit')], mc('green_wool', 'green_wool', 'white_wool', 'oak_planks'), sit=.55, sound='wool', **F)
    block('recliner', sofa('leather_black') + [b(3, 3, -3, 13, 6, .6, 'leather_black')], mc('leather', 'leather', 'black_dye', 'oak_planks'), sit=.52, sound='wool', **F)
    block('coffee_table', [b(0, 6, 1, 16, 7.4, 15, W), b(1, 2, 2, 15, 2.8, 14, W)] + legs(.6, 1.6, 15.4, 14.4, 6, 1.6, 'black_iron') + [b(4, 7.4, 5, 9, 8.4, 11, 'plaid_red')], mc('oak_slab', 'oak_slab', 'stick', 'stick'), **F)
    tv = lambda t: [b(-6, 5, 7.4, 22, 20, 9, {'north': (t,), 'all': 'plastic_black'}), b(5, 0, 5.4, 11, .8, 11, 'plastic_black'), b(7, .8, 7.6, 9, 5, 8.8, 'plastic_black')]
    block('television', tv('tv_off'), mc('iron_ingot', 'glass_pane', 'redstone', 'black_dye'), on=tv('tv_on'), toggle=True, light=8, sound='metal', **F)
    block('curtains', [b(0, 0, 13.4, 5, 16, 14.6, 'curtain_red'), b(11, 0, 13.4, 16, 16, 14.6, 'curtain_red'), b(0, 13, 13, 16, 16, 15, 'curtain_red')], mc('red_wool', 'red_wool', 'stick'), place='wall', nocollide=True, sound='wool', **F)
    block('persian_rug', [b(0, 0, 0, 16, .5, 16, {'up': ('rug',), 'all': 'curtain_red'})], mc('red_carpet', 'red_carpet', 'blue_dye'), nocollide=True, sound='wool', **F)
    fl = lambda s: disc(8, 0, 1, 8, 4, 'black_iron') + [b(7.4, 1, 7.4, 8.6, 21, 8.6, 'brass'), b(4, 20, 4, 12, 28, 12, s, sh=False)]
    block('floor_lamp', fl('lamp_shade'), mc('stick', 'stick', 'torch', 'white_wool'), on=fl('lamp_shade_on'), toggle=True, start_on=True, light=14, tall=True, **F)
    tl = lambda s: disc(8, 0, 1, 8, 2.6, 'porcelain') + [b(6.4, 1, 6.4, 9.6, 5, 9.6, 'porcelain'), b(7.4, 5, 7.4, 8.6, 7, 8.6, 'brass'), b(4.4, 6.6, 4.4, 11.6, 12.6, 11.6, s, sh=False)]
    block('table_lamp', tl('lamp_shade'), mc('flower_pot', 'torch', 'white_wool'), on=tl('lamp_shade_on'), toggle=True, start_on=True, light=13, **F)
    def bed(w, q, l=True): return [b(0, 3, 0, 16, 5, 16, w), b(.4, 5, 0, 15.6, 9, 15.6, 'white_cotton'), b(0, 6.6, 0, 16, 9.8, 9.4, q), b(0, 0, 15, 16, 17, 16.6, w), b(1.6, 9, 10.4, 14.4, 11.6, 14.8, 'white_cotton')] + legs(0, 0, 16, 16, 3, 1.6, w)
    block('single_bed', bed(W, 'quilt'), mc('white_wool', 'red_wool', 'oak_planks', 'feather'), sit=.6, sound='wool', name='Single Bed (Lounging)', **F); block('double_bed', bed(DW, 'navy_linen'), mc('white_wool', 'blue_wool', 'dark_oak_planks', 'feather'), sit=.6, sound='wool', name='Double Bed Half (Lounging)', **F)
    block('pillow', [b(2, 0, 4, 14, 3.4, 12, 'white_cotton'), b(3, 3.4, 5, 13, 4.2, 11, 'white_cotton')], mc('white_wool', 'feather', 'feather'), sit=.2, sound='wool', **F); block('folded_blanket', [b(2, 0, 3, 14, 1.8, 13, 'plaid_red'), b(2.4, 1.8, 3.4, 13.6, 3.4, 12.6, 'cream_knit'), b(2.8, 3.4, 3.8, 13.2, 5, 12.2, 'plaid_green')], mc('red_wool', 'white_wool', 'green_wool'), sound='wool', **F)
    def cab(t, top, d, n, h=16, knob='brass'):
        e = [b(0, 0, 2, 16, h - 1.4, 16, t), b(0, h - 1.4, 1, 16, h, 16, top)]; s = (h - 2.4) / d
        for k in range(d):
            for j in range(n): x0 = 1 + j * 14 / n; x1 = x0 + 14 / n - .6; y0 = 1 + k * s; e += [b(x0, y0, 1.4, x1, y0 + s - .7, 2, t), b((x0 + x1) / 2 - .8, y0 + s * .5 - .4, .8, (x0 + x1) / 2 + .8, y0 + s * .5 + .3, 1.4, knob)]
        return e
    St = dict(storage=3, **F)
    block('wardrobe', cab(DW, DW, 1, 2, 31), mc('dark_oak_planks', 'dark_oak_planks', 'dark_oak_planks', 'chest'), tall=True, **St); block('dresser', cab(W, W, 3, 2), mc('oak_planks', 'oak_planks', 'chest', 'gold_nugget'), **St); block('nightstand', cab(W, W, 2, 1, 12), mc('oak_planks', 'chest', 'gold_nugget'), storage=1, **F)
    block('standing_mirror', [b(2, 0, 8, 14, 30, 9.6, DW), b(3, 1.6, 7.8, 13, 28.6, 8, {'north': ('mirror',)}), b(2, 0, 4, 3.4, 1.4, 14, DW), b(12.6, 0, 4, 14, 1.4, 14, DW)], mc('glass_pane', 'glass_pane', 'iron_ingot', 'dark_oak_planks'), tall=True, sound='glass', **F)
    block('refrigerator', [b(0, 0, 2, 16, 31, 16, 'steel'), b(.3, .6, 1, 15.7, 19, 2, 'chrome'), b(.3, 19.6, 1, 15.7, 30.6, 2, 'chrome'), b(13.4, 9, .2, 14.2, 18, 1, 'black_iron'), b(13.4, 20.6, .2, 14.2, 26, 1, 'black_iron'), b(3, 23, .9, 6, 26.6, 1, {'north': ('card_front',)})], mc('iron_ingot', 'iron_ingot', 'iron_ingot', 'chest', 'snowball'), tall=True, sound='metal', **St)
    ov = lambda lit: [b(0, 0, 2, 16, 14.6, 16, 'steel'), b(0, 14.6, 1.4, 16, 16, 16, 'plastic_black'), b(1.4, 2, 1.4, 14.6, 10.4, 2, 'black_iron'), b(3, 3.6, 1.2, 13, 8.6, 1.4, 'glow_warm' if lit else 'tv_off', sh=not lit), b(2, 10.8, .4, 14, 11.5, 1.2, 'chrome')] + [b(2.4 + k * 3, 12.4, 1.2, 4 + k * 3, 13.8, 2, 'plastic_black') for k in range(4)] + [e for x in (4.4, 11.6) for z in (5.4, 12) for e in disc(x, 16, 16.4, z, 2.2, 'paint_red' if lit else 'black_iron')]
    block('oven', ov(False), mc('iron_ingot', 'iron_ingot', 'furnace', 'glass_pane'), on=ov(True), toggle=True, light=7, sound='metal', use='oven', **F); hob = lambda lit: cab('white_wood', 'dark_marble', 1, 2, 16, 'chrome') + [e for x in (4.4, 11.6) for z in (5.4, 12) for e in disc(x, 16, 16.4, z, 2.2, 'paint_red' if lit else 'black_iron')]
    block('stove', hob(False), mc('iron_ingot', 'furnace', 'polished_blackstone'), on=hob(True), toggle=True, light=6, use='oven', **F)
    block('kitchen_cabinet', cab('white_wood', 'white_wood', 1, 2), mc('birch_planks', 'birch_planks', 'chest', 'white_dye'), **St); block('kitchen_counter', cab('white_wood', 'dark_marble', 2, 1), mc('birch_planks', 'chest', 'polished_blackstone'), **St)
    sink = lambda body, top: [b(0, 0, 2, 16, 11, 16, body), b(0, 11, 1, 16, 16, 3, top), b(0, 11, 14, 16, 16, 16, top), b(0, 11, 3, 2, 16, 14, top), b(14, 11, 3, 16, 16, 14, top), b(2, 11, 3, 14, 11.6, 14, 'chrome'), b(2, 12.6, 3, 14, 12.7, 14, 'water_drop'), b(7.4, 16, 13.6, 8.6, 21, 14.8, 'chrome'), b(7.4, 20, 9, 8.6, 21, 13.6, 'chrome')]
    block('kitchen_sink', sink('white_wood', 'dark_marble'), mc('birch_planks', 'cauldron', 'polished_blackstone'), use='sink', **F); block('bathroom_sink', sink('white_wood', 'porcelain'), mc('birch_planks', 'cauldron', 'quartz'), use='sink', **F)
    block('dining_table', [b(0, 14, 0, 16, 16, 16, W), b(1, 12, 1, 15, 14, 15, W)] + legs(.6, .6, 15.4, 15.4, 12, 2.2, W), mc('oak_planks', 'oak_planks', 'stick', 'stick'), **F)
    chair = lambda w, s: legs(2, 2, 14, 14, 8, 1.6, w) + [b(1.6, 8, 1.6, 14.4, 9.4, 14.4, w), b(2.2, 9.4, 2.2, 13.8, 10.4, 13, s), b(2, 9.4, 12.6, 3.6, 21, 14.2, w), b(12.4, 9.4, 12.6, 14, 21, 14.2, w), b(3.6, 17, 13, 12.4, 20.4, 13.8, w), b(3.6, 12.4, 13, 12.4, 14, 13.8, w)]
    block('dining_chair', chair(W, 'red_velvet'), mc('oak_planks', 'stick', 'stick', 'red_wool'), sit=.6, tall=True, **F)
    block('serving_plate', plate, mc('quartz', 'clay_ball', 'white_dye'), use='plate', soft=True, sound='glass', **F); block('mug', [b(6, 0, 6, 10, 4.4, 10, 'paint_red'), b(6.5, 4.4, 6.5, 9.5, 4.5, 9.5, 'cocoa'), b(10, 1.2, 7.4, 11.4, 3.4, 8.6, 'paint_red')], mc('clay_ball', 'clay_ball', 'red_dye'), soft=True, sound='glass', **F); block('utensil_set', [b(2, 0, 3, 3, .4, 13, 'silver'), b(1.4, 0, 3, 3.6, .4, 5, 'silver'), b(6, 0, 3, 7, .4, 13, 'silver'), b(10.4, 0, 6, 11.4, .4, 13, 'silver'), b(9.9, 0, 3, 11.9, .6, 6, 'silver')], mc('iron_nugget', 'iron_nugget', 'iron_nugget', 'stick'), soft=True, nocollide=True, sound='metal', **F)
    block('bathtub', [b(0, 0, 1, 16, 3, 15, 'porcelain'), b(0, 3, 0, 16, 10, 2, 'porcelain'), b(0, 3, 14, 16, 10, 16, 'porcelain'), b(0, 3, 2, 2, 10, 14, 'porcelain'), b(14, 3, 2, 16, 10, 14, 'porcelain'), b(2, 7, 2, 14, 7.1, 14, 'water_drop'), b(14.4, 10, 7, 15.4, 14, 9, 'chrome'), b(11, 13, 7.4, 15, 14, 8.6, 'chrome')], mc('quartz', 'quartz', 'cauldron', 'iron_ingot'), sit=.2, sound='glass', **F)
    block('shower', [b(0, 0, 0, 16, 1.4, 16, 'porcelain'), b(7.4, 1.4, 14.6, 8.6, 30, 15.6, 'chrome'), b(7.4, 29, 8, 8.6, 30, 15, 'chrome')] + disc(8, 28, 29, 8, 3, 'chrome') + [b(0, 1.4, 0, .4, 30, 16, 'clear_glass')], mc('quartz', 'iron_ingot', 'iron_ingot', 'glass_pane'), tall=True, use='shower', sound='glass', **F)
    block('toilet', [b(5, 0, 5, 11, 5, 13, 'porcelain'), b(3.4, 5, 1.6, 12.6, 8, 11.6, 'porcelain'), b(3, 8, 1.2, 13, 9, 11.6, 'paint_white'), b(2.6, 5, 11.6, 13.4, 17, 15.6, 'porcelain'), b(2.2, 17, 11.2, 13.8, 18, 16, 'porcelain'), b(3.4, 14.6, 10.8, 5, 15.2, 11.6, 'chrome')], mc('quartz', 'quartz', 'bucket', 'lever'), sit=.5, sound='glass', **F)
    block('bathroom_mirror', [b(1, 1, 15, 15, 15, 16, 'chrome'), b(1.8, 1.8, 14.8, 14.2, 14.2, 15, {'north': ('mirror',)})], mc('glass_pane', 'iron_nugget', 'iron_nugget', 'quartz'), place='wall', sound='glass', **F)
    block('garden_bench', bench(W, 'black_iron'), mc('oak_slab', 'oak_slab', 'oak_slab', 'iron_nugget'), sit=.45, **F); block('patio_chair', chair('green_wood', 'cream_linen'), mc('oak_planks', 'stick', 'stick', 'green_dye'), sit=.6, tall=True, **F); block('patio_table', disc(8, 12.6, 14, 8, 8, 'green_wood') + [b(7, 1, 7, 9, 12.6, 9, 'black_iron')] + disc(8, 0, 1, 8, 5, 'black_iron'), mc('oak_slab', 'oak_slab', 'green_dye', 'iron_ingot'), **F)
    block('garden_light', [b(7.2, 0, 7.2, 8.8, 6, 8.8, 'black_iron'), b(6, 6, 6, 10, 10, 10, 'lamp_shade_on', sh=False), b(5.4, 10, 5.4, 10.6, 11, 10.6, 'black_iron')], mc('iron_nugget', 'torch', 'glass_pane'), light=12, sound='metal', **F)
    block('mailbox', [b(7, 0, 7, 9, 13, 9, DW), b(4.4, 13, 2, 11.6, 19, 14, 'red_metal'), b(5.2, 19, 2, 10.8, 20.4, 14, 'red_metal'), b(5.4, 13.8, 1.6, 10.6, 18.6, 2, 'red_metal'), b(11.6, 16, 9, 12.2, 21, 10, 'gold')], mc('iron_ingot', 'iron_ingot', 'red_dye', 'stick'), storage=1, tall=True, sound='metal', **F)
    block('planter_box', [b(0, 0, 4, 16, 7, 12, W), b(.8, 7, 4.8, 15.2, 7.2, 11.2, 'cake_crumb')] + [e for x in (4, 12) for e in [b(x - 5, 6, 8, x + 5, 16, 8, {'north': ('poinsettia_red',), 'south': ('poinsettia_red',)}, ('y', a, [x, 8, 8]), sh=False) for a in (45, -45)]], mc('oak_planks', 'dirt', 'poppy'), **F)

    # ---- items ----
    def ico(f): return lambda p, r: f(p, r)
    def cup(liq, top=None):
        def f(p, r): p.col(0xB0202A).poly([(.2, .34), (.68, .34), (.64, .88), (.24, .88)]); p.col(0x8A161E).poly([(.2, .34), (.3, .34), (.32, .88), (.24, .88)]); p.col(0xB0202A).line([(.68, .46), (.84, .48), (.82, .7), (.66, .74)], .06); p.col(liq).oval(.44, .34, .24, .075); (p.col(top).oval(.38, .31, .08, .05), p.col(top).oval(.5, .33, .08, .05)) if top else None; p.col(0xF6EFE0).line([(.24, .6), (.64, .6)], .04)
        return f
    item('hot_chocolate', mc('cocoa_beans', 'milk_bucket', 'sugar', 'glass_bottle'), cup(0x4B2A1A, 0xFBF6EC), food=(5, .6), drink=True); item('eggnog', mc('egg', 'milk_bucket', 'sugar', 'glass_bottle'), cup(0xF3E2A8), food=(5, .6), drink=True); item('mulled_cider', mc('apple', 'apple', 'sugar', 'glass_bottle'), cup(0xB5611E), food=(4, .5), drink=True)
    item('marshmallow', mc('sugar', 'sugar', 'bone_meal'), lambda p, r: [(p.col(0xDDD5C8).oval(x, y + .05, .17, .13), p.col(0xFBF7F0).oval(x, y, .17, .11)) for x, y in ((.35, .38), (.62, .52), (.4, .68))], food=(1, .2))
    def bun(p, body, r):
        p.col(body).oval(.5, .24, .14, .14); p.col(body).line([(.5, .4), (.5, .62)], .26); p.col(body).line([(.24, .46), (.76, .46)], .13); p.col(body).line([(.45, .62), (.34, .86)], .14); p.col(body).line([(.55, .62), (.66, .86)], .14); p.col(0xF7F2EA).oval(.45, .22, .02, .02); p.col(0xF7F2EA).oval(.55, .22, .02, .02); p.col(0xF7F2EA).line([(.45, .29), (.5, .31), (.55, .29)], .016); [p.col(0xB5202A).oval(.5, y, .026, .026) for y in (.44, .55)]; [p.col(0xF7F2EA).line(q, .022) for q in ([(.27, .41), (.27, .51)], [(.73, .41), (.73, .51)], [(.32, .79), (.4, .83)], [(.6, .83), (.68, .79)])]
    globals()['bun'] = bun
    item('gingerbread_cookie', mc('wheat', 'cocoa_beans', 'honey_bottle'), lambda p, r: bun(p, 0xA86733, r), food=(3, .3), count=4)
    def starp(p, x, y, R, h, n=5, k=.45): p.col(h).poly([(x + (R if j % 2 == 0 else R * k) * math.sin(j * math.pi / n), y - (R if j % 2 == 0 else R * k) * math.cos(j * math.pi / n)) for j in range(2 * n)])
    globals()['starp'] = starp
    item('christmas_cookie', mc('wheat', 'sugar', 'green_dye'), lambda p, r: (starp(p, .5, .52, .42, 0xB87B3E), starp(p, .5, .52, .35, 0x2F7A46), [p.col([0xF6EFE0, 0xD9A93F, 0xC01F28][k % 3]).oval(.5 + .2 * math.cos(k * 2.4), .52 + .2 * math.sin(k * 2.4), .02, .02) for k in range(10)]), food=(2, .3), count=4)
    def cane(p, r):
        pts = [(.36, .9), (.36, .34)] + [(.54 - .18 * math.cos(t), .32 - .2 * math.sin(t)) for t in [k * math.pi / 10 for k in range(11)]] + [(.72, .44)]; p.col(0xCFC5BC).line(pts, .15); p.col(0xFAF6F1).line(pts, .12); L = []
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]): n = max(1, int(math.hypot(x1 - x0, y1 - y0) / .02)); L += [(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n, math.atan2(y1 - y0, x1 - x0)) for i in range(n)]
        for i in range(0, len(L), 7): x, y, q = L[i]; p.col(0xC41E2A).line([(x + .062 * math.cos(q + 1.0), y + .062 * math.sin(q + 1.0)), (x - .062 * math.cos(q + 1.0), y - .062 * math.sin(q + 1.0))], .04)
    globals()['cane'] = cane
    item('candy_cane', mc('sugar', 'sugar', 'red_dye'), cane, food=(2, .2), count=3)
    slab = lambda c1, c2: lambda p, r: (p.col(c1).poly([(.14, .4), (.7, .3), (.88, .46), (.88, .7), (.32, .82), (.14, .64)]), p.col(c2).poly([(.14, .4), (.7, .3), (.88, .46), (.32, .56)]), [p.col([0xA8242A, 0x2F7A46, 0xE2B64A][k % 3]).oval(r.uniform(.36, .84), r.uniform(.56, .7), .02, .02) for k in range(12)])
    item('fruitcake_slice', mc('wheat', 'sweet_berries', 'egg', 'apple'), slab(0x7A4A28, 0xF3EADB), food=(4, .5), count=3); item('stollen_slice', mc('wheat', 'sugar', 'sweet_berries', 'milk_bucket'), slab(0xC99A5C, 0xFBF7F0), food=(4, .5), count=3)
    bowl = lambda c, d: lambda p, r: (p.col(0xE9E4DA).poly([(.12, .46), (.88, .46), (.7, .84), (.3, .84)]), p.col(0xC9C2B4).poly([(.12, .46), (.24, .46), (.38, .84), (.3, .84)]), p.col(c).oval(.5, .46, .38, .14), [p.col(d).oval(.5 + .28 * math.cos(k * 2.4) * (k / 12) ** .5, .45 + .09 * math.sin(k * 2.4), .04, .03) for k in range(12)])
    item('mashed_potatoes', mc('baked_potato', 'baked_potato', 'milk_bucket', 'bowl'), bowl(0xF0E1B2, 0xFFF6D8), food=(6, .6), bowl=True); item('cranberry_sauce', mc('sweet_berries', 'sweet_berries', 'sugar', 'bowl'), bowl(0x8E1420, 0xC2303C), food=(4, .4), bowl=True)
    item('gift_tag', mc('paper', 'string'), lambda p, r: (p.col(0xE9DDC6).poly([(.2, .3), (.62, .3), (.84, .5), (.62, .7), (.2, .7)]), p.col(0x7A6A52).oval(.7, .5, .035, .035), p.col(0xB5202A).line([(.72, .5), (.92, .2)], .02), [p.col(0x6B5A44).line([(.28, y), (.56, y)], .02) for y in (.44, .56)]), count=4)
    # tree accessories: use on a tree to apply the style
    def coil(h, d): return lambda p, r: [(p.col(h).line([(.5 + (.12 + .024 * k / 6) * 1.35 * math.cos(k * .35), .5 + (.12 + .024 * k / 6) * 1.3 * math.sin(k * .35)) for k in range(j * 6, j * 6 + 7)], .035), p.col(d).oval(.5 + (.12 + .024 * j) * 1.35 * math.cos(j * 2.1), .5 + (.12 + .024 * j) * 1.3 * math.sin(j * 2.1), .045, .045)) for j in range(9)]
    ACC = dict(tree_lights_warm=('string', 'glowstone_dust', 'yellow_dye', coil(0x2C4A33, 0xFFD694)), tree_lights_multicolor=('string', 'glowstone_dust', 'red_dye', coil(0x2C4A33, 0xFF5F4F)), tree_lights_cool=('string', 'glowstone_dust', 'light_blue_dye', coil(0xD5DBE0, 0xCFE4FF)), garland_gold_beads=('string', 'gold_nugget', 'gold_nugget', coil(0xB58E45, 0xF0CB6A)), garland_red_beads=('string', 'red_dye', 'clay_ball', coil(0x7E1218, 0xD0323A)), garland_silver_tinsel=('string', 'iron_nugget', 'iron_nugget', coil(0x9AA2AA, 0xEFF3F6)), garland_popcorn=('string', 'wheat_seeds', 'wheat_seeds', coil(0xC9A75A, 0xFFF6DC)))
    for k, (a1, a2, a3, f) in ACC.items(): item(k, mc(a1, a2, a3), f, accessory=k)
    for k, h, d in (('red', 0xB5202A, 'red_dye'), ('gold', 0xD9A93F, 'yellow_dye'), ('plaid', 0x8E1820, 'brown_dye')): item('tree_ribbon_' + k, mc('string', 'string', 'paper', d), (lambda h: lambda p, r: bowdraw(p, .5, .42, .36, h))(h), accessory='tree_ribbon_' + k)
    item('topper_gold_star', mc('gold_ingot', 'gold_nugget', 'stick'), lambda p, r: (starp(p, .5, .5, .44, 0x9A6E1E), starp(p, .5, .48, .41, 0xE9BE4E), starp(p, .5, .48, .22, 0xFFE9A8)), accessory='topper_gold_star'); item('topper_silver_star', mc('iron_ingot', 'iron_nugget', 'stick'), lambda p, r: (starp(p, .5, .5, .44, 0x7A8490), starp(p, .5, .48, .41, 0xCBD3DB), starp(p, .5, .48, .22, 0xFFFFFF)), accessory='topper_silver_star')
    def angel(p, r): [p.leaf(.5, .46, .42, .16, -math.pi / 2 + s * 1.05, rgb(0xE9EDF2), rgb(0xFFFFFF)) for s in (-1, 1)]; p.col(0xF4EEDF).poly([(.5, .34), (.74, .92), (.26, .92)]); p.col(0xE0C98E).line([(.3, .86), (.7, .86)], .03); p.col(0xE6B796).oval(.5, .26, .09, .1); p.col(0x7A5230).oval(.5, .2, .1, .07); p.col(0xE9BE4E).line([(.5 + .11 * math.cos(t), .1 + .035 * math.sin(t)) for t in [k * .63 for k in range(11)]], .02)
    globals()['angel'] = angel
    item('topper_angel', mc('feather', 'feather', 'white_wool', 'gold_nugget'), angel, accessory='topper_angel')
    item('topper_lit_star', mc('quartz', 'glowstone_dust', 'stick'), lambda p, r: (starp(p, .5, .5, .47, 0x8E99A6, 7, .45), starp(p, .5, .49, .43, 0xF4F1E2, 7, .45), [p.col(0xC3CCD6).poly([(.5, .49), (.5 + .43 * math.sin(k * 2 * math.pi / 7), .49 - .43 * math.cos(k * 2 * math.pi / 7)), (.5 + .19 * math.sin((k + .5) * 2 * math.pi / 7), .49 - .19 * math.cos((k + .5) * 2 * math.pi / 7))]) for k in range(7)]), accessory='topper_lit_star')
    skirt = lambda h, t: lambda p, r: (p.col(t).oval(.5, .56, .45, .3), p.col(h).oval(.5, .55, .4, .26), p.col(rgb(h) * .6).oval(.5, .5, .08, .05), [p.col(rgb(h) * .82).line([(.5 + .1 * math.cos(q), .51 + .06 * math.sin(q)), (.5 + .39 * math.cos(q), .55 + .25 * math.sin(q))], .012) for q in [k * .63 for k in range(10)]])
    for k, h, t, d in (('red_velvet', 0x9A1C24, 0xF3EEE5, 'red_wool'), ('white_fur', 0xEDE8DF, 0xD9CFBF, 'white_wool'), ('plaid', 0x7A2A2A, 0x2F6440, 'green_wool')): item('tree_skirt_' + k, mc(d, d, 'string', 'white_carpet' if k != 'white_fur' else 'red_carpet'), skirt(h, t), accessory='tree_skirt_' + k)
    ornaments(); trees(); show()

def show():
    """Props for the reality show."""
    for nm, h, k in (('blue_velvet', 0x1F3F86, 'velvet'), ('show_purple', 0x5B2F86, 'velvet')): T[nm] = out(fabric(S, nm, rgb(h), k))
    for nm, h in (('neon_blue', 0x7FD4FF), ('neon_pink', 0xFF7FD0), ('buzzer_red', 0xE0161E)): T[nm] = out(np.ones((S, S, 3), np.float32) * rgb(h))
    p = Paint(64); p.col(0x0B0C10); p.poly([(0, 0), (1, 0), (1, 1), (0, 1)]); p.col(0x2A3550).oval(.5, .5, .4, .4); p.col(0x0A1020).oval(.5, .5, .3, .3); p.col(0x5C7FC0, .8).oval(.4, .38, .09, .07, -.6); p.col(0xFFFFFF, .9).oval(.36, .34, .03, .03); T['camera_lens'] = out(p.img()[0])
    p = Paint(64); p.col(0x2A313C); p.poly([(0, 0), (1, 0), (1, 1), (0, 1)]); p.col(0x55606F).oval(.5, .38, .17, .2); p.col(0x55606F).poly([(.18, 1), (.24, .72), (.4, .62), (.6, .62), (.76, .72), (.82, 1)]); T['portrait_empty'] = out(p.img()[0])
    p = Paint(64); p.col(0xE7B52C); p.poly([(0, 0), (1, 0), (1, 1), (0, 1)]); p.col(0xB07A12).oval(.5, .5, .46, .46); p.col(0xF7D259).oval(.5, .5, .41, .41); starp(p, .5, .5, .3, 0xB07A12); starp(p, .5, .49, .26, 0xFFF0B0); T['token_face'] = out(p.img()[0])
    BI = 'black_iron'; G = dict(group='show')
    block('nomination_chair', [b(1.6, 0, 2, 14.4, 7, 15, BI), b(1, 7, 1, 15, 9.8, 14, 'red_velvet'), b(1, 9, 12.6, 15, 26, 15.6, 'red_velvet'), b(0, 7, 2, 2.4, 14, 14.4, BI), b(13.6, 7, 2, 16, 14, 14.4, BI), b(3, 19, 12.2, 13, 24, 12.7, 'gold')], mc('red_wool', 'red_wool', 'gold_ingot', 'iron_ingot'), sit=.62, tall=True, sound='wool', **G)
    block('diary_chair', [b(2, 0, 2, 14, 6, 15, 'dark_wood'), b(1, 6, 1, 15, 9.4, 14, 'blue_velvet'), b(.6, 8, 12, 15.4, 28, 15.6, 'blue_velvet'), b(0, 6, 1.4, 2.8, 13.4, 14, 'blue_velvet'), b(13.2, 6, 1.4, 16, 13.4, 14, 'blue_velvet'), b(3.4, 28, 12.6, 12.6, 30, 15, 'gold')] + octa(3, 14.4, 2.2, 1.3, 'gold') + octa(13, 14.4, 2.2, 1.3, 'gold'), mc('blue_wool', 'blue_wool', 'gold_ingot', 'dark_oak_planks'), sit=.58, tall=True, sound='wool', **G)
    block('cast_portrait', [b(.4, .4, 15, 15.6, 15.6, 16, 'gold'), b(1.4, 1.4, 14.7, 14.6, 14.6, 15.2, {'north': ('portrait_empty',), 'all': 'plastic_black'})], mc('item_frame', 'gold_nugget', 'paper'), use='portrait', place='wall', **G)
    block('studio_camera', [b(7.2, 0, 7.2, 8.8, 14, 8.8, BI), b(3, 0, 7.4, 13, 1, 8.6, BI), b(7.4, 0, 3, 8.6, 1, 13, BI), b(4.6, 14, 3, 11.4, 20.6, 13.6, 'plastic_black'), b(5.4, 15, 0, 10.6, 19.8, 3, {'north': ('camera_lens',), 'all': 'plastic_black'}), b(11.4, 17, 6, 14.4, 21, 7, {'all': 'tv_off'}), b(6, 20.6, 4, 7, 21.6, 5, 'buzzer_red', sh=False)], mc('iron_ingot', 'spyglass', 'redstone'), tall=True, sound='metal', **G)
    nb = lambda x0, y0, x1, y1, t: b(x0, y0, 14.4, x1, y1, 15.2, t, sh=False)
    block('show_neon', [b(0, 1, 15.2, 16, 15, 16, 'plastic_black'), nb(1, 2, 15, 3, 'neon_pink'), nb(1, 13, 15, 14, 'neon_pink'), nb(1, 3, 2, 13, 'neon_pink'), nb(14, 3, 15, 13, 'neon_pink')] + [b(7.4, 4, 14.2, 8.6, 12, 15.2, 'neon_blue', ('z', a, [8, 8, 15]), sh=False) for a in (0, 45, -45)] + [b(4, 7.4, 14.2, 12, 8.6, 15.2, 'neon_blue', sh=False)], mc('glass', 'glowstone_dust', 'magenta_dye', 'cyan_dye'), light=12, place='wall', sound='glass', **G)
    block('big_buzzer', [b(3, 0, 3, 13, 11, 13, 'steel'), b(2, 11, 2, 14, 12.4, 14, BI)] + disc(8, 12.4, 15.4, 8, 5, 'buzzer_red'), mc('stone_button', 'red_dye', 'iron_ingot'), sound='metal', light=5, **G)
    block('golden_token', [b(2.5, 1, 7, 13.5, 12, 9, {'north': ('token_face',), 'south': ('token_face',), 'all': 'gold'}, ('y', 0)), b(5, 0, 5.6, 11, 1, 10.4, 'gold')], mc('gold_ingot', 'gold_nugget', 'gold_nugget'), light=10, soft=True, nocollide=True, sound='metal', **G)
    block('winner_trophy', disc(8, 0, 1.6, 8, 5, 'plastic_black') + disc(8, 1.6, 3, 8, 3.4, 'gold') + [b(7, 3, 7, 9, 7, 9, 'gold')] + disc(8, 7, 9, 8, 3, 'gold') + disc(8, 9, 14.4, 8, 4.4, 'gold') + [b(2, 9.6, 7.4, 4, 13.4, 8.6, 'gold'), b(12, 9.6, 7.4, 14, 13.4, 8.6, 'gold')], mc('gold_ingot', 'gold_ingot', 'black_concrete'), sound='metal', **G)


ORN = 'red_bauble gold_bauble silver_bauble blue_bauble white_bauble clear_bauble glitter_bauble midnight_bauble green_bauble champagne_bauble snowflake angel wooden candy_cane bell star gingerbread name photo heart pride white_bow red_bow custom teal_bauble peppermint_bauble pearl_bauble icicle white_pinecone dove'.split()
ORC = dict(red=0xB5141C, gold=0xE0A92E, silver=0xC9CFD6, blue=0x1F4FA8, white=0xF2EFE8, clear=0xDDEEF4, glitter=0xC23B8E, midnight=0x141D46, green=0x1F7A3C, champagne=0xE6CDA2, teal=0x0F7C90, pearl=0xF7F4EC, peppermint=0xF4EEE8)
def ornaments():
    dy = dict(red='red_dye', gold='gold_nugget', silver='iron_nugget', blue='blue_dye', white='white_dye', clear='glass_pane', glitter='amethyst_shard', midnight='black_dye', green='green_dye', champagne='yellow_dye', teal='cyan_dye', pearl='quartz', peppermint='sugar')
    def ball(h, glit=False, clear=False):
        def f(p, r):
            c = rgb(h); p.col(c * .45, .9 if not clear else .5).oval(.5, .56, .36, .36)
            for k in range(16): t = k / 15; p.col(lerp(c * .55, np.minimum(1, c * 1.15 + .06), t), 1 if not clear else .09).oval(.5 - .05 * t, .56 - .06 * t, .35 * (1 - t * .62), .35 * (1 - t * .62))
            if glit: [p.col([0xFFFFFF, 0xFFC7EC, 0xFFE9A8][k % 3]).oval(.5 + .33 * math.cos(k * 2.4) * (k / 90) ** .5, .56 + .33 * math.sin(k * 2.4) * (k / 90) ** .5, .008, .008) for k in range(90)]
            p.col(0xFFFFFF, .85).oval(.37, .4, .065, .045, -.7); p.col(0xFFFFFF, .3).oval(.64, .76, .1, .035, -.7); p.col(0xB58E45).poly([(.42, .14), (.58, .14), (.6, .24), (.4, .24)]); p.col(0xB58E45).line([(.5 + .05 * math.cos(t), .09 + .05 * math.sin(t)) for t in [k * .63 for k in range(11)]], .018)
        return f
    string = lambda p: p.col(0xC9B27A).line([(.5, 0), (.5, .14)], .015)
    def flake(p, r):
        string(p)
        for k in range(6):
            q = k * math.pi / 3 + math.pi / 6; c, s = math.cos(q), math.sin(q); p.col(0xE6F1FA).line([(.5, .53), (.5 + .39 * c, .53 + .39 * s)], .04)
            for t in (.18, .28): [p.col(0xFFFFFF).line([(.5 + t * c, .53 + t * s), (.5 + t * c + .11 * math.cos(q + a), .53 + t * s + .11 * math.sin(q + a))], .026) for a in (-1, 1)]
    heartp = lambda p, h, R, y0=.5: p.col(h).poly([(.5 + R * .062 * 16 * math.sin(t) ** 3, y0 - R * .062 * (13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t))) for t in [k * 2 * math.pi / 40 for k in range(40)]])
    def pride(p, r):
        ball(0xDDDDDD)(p, r)
        for k, h in enumerate((0xE03131, 0xF0861F, 0xF0D22B, 0x2FA84B, 0x2F5FD0, 0x7E3BC8)): y0, y1 = .22 + k * .113, .22 + (k + 1) * .113; w = lambda y: math.sqrt(max(0, .345 ** 2 - (y - .56) ** 2)); p.col(h).poly([(.5 - w(y0), y0), (.5 + w(y0), y0), (.5 + w((y0 + y1) / 2), (y0 + y1) / 2), (.5 + w(y1), y1), (.5 - w(y1), y1), (.5 - w((y0 + y1) / 2), (y0 + y1) / 2)])
        p.col(0xFFFFFF, .7).oval(.37, .4, .06, .04, -.7)
    def bellp(p, r): string(p); p.col(0x9A6E1E).poly([(.5, .14), (.68, .24), (.74, .62), (.88, .76), (.12, .76), (.26, .62), (.32, .24)]); p.col(0xE9BE4E).poly([(.48, .16), (.62, .26), (.66, .62), (.78, .73), (.18, .73), (.3, .62), (.36, .26)]); p.col(0x7A5218).oval(.5, .82, .08, .08); p.col(0xFFF0BE).line([(.4, .3), (.37, .6)], .035); bowdraw(p, .5, .16, .13, 0xB5202A)
    def wood(p, r): string(p); starp(p, .5, .54, .4, 0x8A5C33, 6, .62); starp(p, .5, .53, .37, 0xC29560, 6, .62); [p.col(0x9C7040).line([(.5 + q * math.cos(t), .53 + q * math.sin(t)) for t in [k * .4 for k in range(17)]], .012) for q in (.07, .14, .21)]
    def name(p, r): string(p); p.col(0x7A5230).poly([(.08, .3), (.92, .3), (.92, .74), (.08, .74)]); p.col(0xE6D3AC).poly([(.12, .34), (.88, .34), (.88, .7), (.12, .7)]); [p.col(0x7A1F26).line([(.2 + k * .13, .46), (.26 + k * .13, .58)], .025) for k in range(5)]
    def photo(p, r): string(p); p.col(0xF7F4EC).poly([(.16, .14), (.84, .14), (.84, .94), (.16, .94)]); p.col(0x22304E).poly([(.23, .21), (.77, .21), (.77, .74), (.23, .74)]); p.col(0xE3EAF1).poly([(.23, .6), (.5, .54), (.77, .62), (.77, .74), (.23, .74)]); p.col(0x1F5A38).poly([(.5, .28), (.64, .64), (.36, .64)]); [p.col(0xFFD27A).oval(x, y, .018, .018) for x, y in ((.5, .42), (.45, .53), (.56, .56))]
    art = dict(snowflake=flake, angel=lambda p, r: (string(p), angel(p, r)), wooden=wood, candy_cane=lambda p, r: cane(p, r), bell=bellp, star=lambda p, r: (string(p), starp(p, .5, .54, .42, 0x9A6E1E), starp(p, .5, .53, .39, 0xE9BE4E), starp(p, .5, .53, .2, 0xFFE9A8)), gingerbread=lambda p, r: (string(p), bun(p, 0xA86733, r)), name=name, photo=photo, heart=lambda p, r: (string(p), heartp(p, 0x7E1218, .43), heartp(p, 0xC92C3A, .39), p.col(0xF7A8AE).oval(.35, .36, .06, .04, -.6)), pride=pride, white_bow=lambda p, r: bowdraw(p, .5, .42, .36, 0xF0ECE2), red_bow=lambda p, r: bowdraw(p, .5, .42, .36, 0xB5202A), custom=lambda p, r: (string(p), p.col(0x8E9AA6).oval(.5, .54, .4, .4), p.col(0xE9EEF2).oval(.5, .54, .35, .35), starp(p, .5, .54, .2, 0xB5202A)))
    def icicle(p, r): string(p); [(p.col([0xA9C4D6, 0xF7FBFF][j % 2]).oval(.5 + .035 * math.sin(j * 1.3), .16 + j * .036, .062 * (1 - j / 26), .03)) for j in range(22)]
    def cone(p, r): string(p); p.col(0xB9AE9C).oval(.5, .54, .22, .38); [p.col([0xFFFDF6, 0xE8E0D0][(j + k) % 2]).oval(.5 + (k - 1.5 + .5 * (j % 2)) * .1, .24 + j * .085, .075, .05) for j in range(8) for k in range(4) if abs((k - 1.5 + .5 * (j % 2)) * .1) < .23 * math.sin(.35 + j * .33)]
    def dove(p, r): string(p); p.leaf(.12, .62, .74, .15, -.2, rgb(0xF4F2EC)); p.leaf(.45, .56, .42, .13, -2.2, rgb(0xFFFFFF)); p.leaf(.5, .55, .36, .11, -1.2, rgb(0xDDE2E8)); p.col(0xFFFFFF).oval(.83, .45, .075, .065); p.col(0xE0A03A).poly([(.9, .43), (.98, .47), (.9, .48)]); p.col(0x202020).oval(.85, .44, .012, .012)
    art.update(icicle=icicle, white_pinecone=cone, dove=dove)
    def pepper(p, r):
        ball(0xF4EEE8)(p, r)
        for k in range(5): y = .3 + k * .13; w = math.sqrt(max(0, .345 ** 2 - (y - .56) ** 2)); p.col(0xB5141C).line([(.5 - w, y - .02), (.5, y + .05), (.5 + w, y - .02)], .055)
        p.col(0xFFFFFF, .8).oval(.37, .4, .06, .04, -.7)
    rc = dict(icicle=('glass_pane', 'snowball'), white_pinecone=('spruce_sapling', 'white_dye'), dove=('feather', 'white_dye'), snowflake=('paper', 'white_dye'), angel=('feather', 'paper'), wooden=('stick', 'oak_slab'), candy_cane=('sugar', 'red_dye'), bell=('gold_ingot', 'red_dye'), star=('gold_ingot', 'glowstone_dust'), gingerbread=('cookie', 'cocoa_beans'), name=('oak_slab', 'ink_sac'), photo=('paper', 'black_dye'), heart=('red_wool', 'gold_nugget'), pride=('glass', 'pink_dye', 'cyan_dye'), white_bow=('white_wool', 'paper'), red_bow=('red_wool', 'paper'), custom=('paper', 'clay_ball'))
    for o in ORN:
        k = o.replace('_bauble', ''); bb = o.endswith('bauble'); item('ornament_' + o, mc('string', *(('glass', dy[k]) if bb else rc[o])), ball(ORC[k], k == 'glitter', k == 'clear') if bb and k != 'peppermint' else pepper if bb else art[o], group='ornaments', count=4 if bb else 2, name={'name': 'Personalized Name Ornament', 'photo': 'Photo Ornament', 'custom': 'Custom Image Ornament', 'pride': 'Pride Ornament'}.get(o, title(o) + (' Ornament' if not bb else '')))
TREES = 'fraser_fir balsam_fir douglas_fir norway_spruce blue_spruce artificial_green artificial_white snowy tabletop public'.split()
def trees():
    # needle colours per variety; left half is a sprig, right half inner needles and bark
    C = dict(fraser_fir=(0x22492D, 0x2F6340, 0x47815A), balsam_fir=(0x1C4224, 0x27592F, 0x357340), douglas_fir=(0x2C5426, 0x3B6E31, 0x548A42), norway_spruce=(0x16361C, 0x204A26, 0x2F6233), blue_spruce=(0x3A5E66, 0x54808A, 0x7FA9B0), artificial_green=(0x1D5A33, 0x2A7543, 0x3E9057), artificial_white=(0xC6CCD2, 0xDFE4E8, 0xF6F8FA), snowy=(0x22492D, 0x2F6340, 0x47815A), tabletop=(0x24502C, 0x33693B, 0x4A8551), public=(0x1C4224, 0x27592F, 0x3A7543))
    for t, cols in C.items():
        n = 256; p = Paint(n, w=n * 2); r = seed('tree' + t); wd = .0085
        def sprig(q, x, y, L, d):
            x2, y2 = x + math.cos(q) * L, y + math.sin(q) * L; p.col(0x4A3826 if 'white' not in t else 0xB9BCC0).line([(x, y), (x2, y2)], .014 * (.6 + .4 * d)); k = int(L * 120)
            for i in range(k):
                f = i / k; s = 1 if i % 2 else -1; a = q + s * r.uniform(.45, .95); l = r.uniform(.055, .09) * (1 - .3 * f); bx, by = x + math.cos(q) * L * f, y + math.sin(q) * L * f; cc = rgb(cols[int(r.integers(3))]) * r.uniform(.75, 1.18); p.col(cc).line([(bx, by), (bx + math.cos(a) * l, by + math.sin(a) * l)], wd)
            if d: [sprig(q + s * r.uniform(.55, .8), x + math.cos(q) * L * f, y + math.sin(q) * L * f, L * (.62 - .4 * f), d - 1) for f, s in ((.15, 1), (.24, -1), (.36, 1), (.46, -1), (.58, 1), (.68, -1), (.8, 1))]
        p.c.save(); p.c.rectangle(0, 0, .998, 1); p.c.clip(); sprig(-math.pi / 2, .5, 1.0, .93, 1)
        p.c.restore(); c, a = p.img(); a = (a > .4).astype(np.float32); 
        if t == 'snowy': lay = sm(-.1, .6, noise(256, 'snw', 3, 60, .7)[:, :]) * a[:, :256]; c[:, :256] = lerp(c[:, :256], rgb(0xEFF5FA) * np.ones(3), (lay * .95)[..., None])
        c = bleed(c, a, 5); h = n // 2; d = noise(256, 'in' + t, 8, 128, .2)[:h, :]; inner = ramp(pct(d), rgb(cols[0]) * .5, rgb(cols[0]), rgb(cols[1])); bk = bark(256, 'tb', (0x2A1C12, 0x4C3624, 0x6B5038))[:h, :]; c[:h, n:] = inner; c[h:, n:] = bk; a[:, n:] = 1; T[f'tree/{t}'] = out(c, a)
        sap = 'spruce_sapling' if 'art' not in t else ('green_wool' if 'green' in t else 'white_wool'); ex = dict(fraser_fir='green_dye', balsam_fir='bone_meal', douglas_fir='lime_dye', norway_spruce='spruce_log', blue_spruce='light_blue_dye', artificial_green='iron_ingot', artificial_white='iron_ingot', snowy='snowball', tabletop='flower_pot', public='spruce_wood')[t]
        id = t + '_christmas_tree'; NAMES['block.realitycraft.' + id] = {'public': 'Public Christmas Tree', 'snowy': 'Snow-covered Christmas Tree', 'tabletop': 'Tabletop Christmas Tree'}.get(t, title(t) + ' Christmas Tree'); B[id] = dict(id=id, tree=True, group='trees', rec=mc(sap, sap, sap, ex), els=None, on=None)

def aabb(els, tall):
    xs = [e for e in els if 'rotation' not in e or e['rotation']['angle'] == 0] or els; lo = [min(e['from'][i] for e in xs) for i in range(3)]; hi = [max(e['to'][i] for e in xs) for i in range(3)]; return [max(0, lo[0]), max(0, lo[1]), max(0, lo[2]), min(16, hi[0]), min(24 if tall else 16, hi[1]), min(16, hi[2])]
def recipe(id, ing, n=1): wj(f'{D}/recipe/{id}.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc', 'ingredients': ing, 'result': {'id': f'{NS}:{id}', 'count': n}})
ROT = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
def model(id, els):
    used = set(); [used.add(f['texture'][1:]) for e in els for f in e['faces'].values()]; part = els[0]['faces'][next(iter(els[0]['faces']))]['texture'][1:]; ck = [e for e in els if any(not (-16 <= v <= 32) for v in e['from'] + e['to'])]; assert not ck, (id, ck)
    for e in els: assert all(a <= b_ for a, b_ in zip(e['from'], e['to'])), (id, e['from'], e['to'])
    wj(f'{A}/models/block/{id}.json', {'parent': 'minecraft:block/block', 'textures': {**{t: f'{NS}:block/{t}' for t in used}, 'particle': f'{NS}:block/{part}'}, 'elements': els, **({'display': {'gui': {'rotation': [30, 225, 0], 'translation': [0, -2.5, 0], 'scale': [.42] * 3}}} if max(e['to'][1] for e in els) > 20 else {})}); return used

def build():
    for p in (A, D, RES + '/data/minecraft/tags'): shutil.rmtree(p, ignore_errors=True)
    textures(); content(); used = set(); seen = {}; cat = []; mine = {'pickaxe': [], 'axe': []}
    wj(f'{D}/dimension/show_set.json', {'type': 'minecraft:overworld', 'generator': {'type': 'minecraft:flat', 'settings': {'biome': 'minecraft:the_void', 'features': False, 'lakes': False, 'layers': [{'block': 'minecraft:bedrock', 'height': 1}, {'block': 'minecraft:dirt', 'height': 2}, {'block': 'minecraft:grass_block', 'height': 1}], 'structure_overrides': []}}})
    for id, x in B.items():
        key = tuple(sorted(x['rec'])); assert key not in seen, ('duplicate recipe', id, seen.get(key)); seen[key] = id; assert 2 <= len(key) <= 9; recipe(id, x['rec'])
        ent = {'id': id, 'group': x['group']}
        if x.get('tree'): ent['tree'] = True; wj(f'{A}/models/block/{id}.json', {'textures': {'particle': 'minecraft:block/spruce_leaves'}}); wj(f'{A}/blockstates/{id}.json', {'variants': {'': {'model': f'{NS}:block/{id}'}}}); wj(f'{A}/models/item/{id}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{id}'}}); wj(f'{A}/items/{id}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{id}'}}); mine['axe'].append(id); cat.append(ent); continue
        used |= model(id, x['els'])
        if x['on']: used |= model(id + '_on', x['on'])
        v = {}
        for d, r in ROT.items():
            for st in (('false', 'true') if x['on'] else (None,)): v[f'facing={d}' + (f',lit={st}' if st else '')] = {'model': f'{NS}:block/{id}' + ('_on' if st == 'true' else ''), **({'y': r} if r else {})}
        wj(f'{A}/blockstates/{id}.json', {'variants': v}); wj(f'{A}/items/{id}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:block/{id}' + ('_on' if x.get('start_on') else '')}})
        if not x.get('servings'): wj(f'{D}/loot_table/blocks/{id}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{id}'}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
        ent['shape'] = [round(q, 2) for q in aabb(x['els'], x.get('tall'))]
        for k in ('light', 'sit', 'storage', 'toggle', 'start_on', 'use', 'place', 'soft', 'nocollide', 'sound', 'flame', 'servings', 'food'): 
            if x.get(k) is not None: ent[k] = x[k]
        cat.append(ent); mine['pickaxe' if x.get('sound') in ('metal', 'stone', 'glass') else 'axe'].append(id)
    items = []
    for id, x in I.items():
        key = tuple(sorted(x['rec'])); assert key not in seen, ('duplicate recipe', id, seen.get(key)); seen[key] = id; recipe(id, x['rec'], x.get('count', 1)); p = Paint(64); x['icon'](p, seed(id)); c, a = p.img(); a = np.where(a > .1, a, 0) if 'clear' in id else (a > .4).astype(np.float32); T['item/' + id] = out(bleed(c, a), a)
        wj(f'{A}/models/item/{id}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{id}'}}); wj(f'{A}/items/{id}.json', {'model': {'type': 'minecraft:model', 'model': f'{NS}:item/{id}'}}); items.append({k: x[k] for k in ('id', 'group', 'food', 'drink', 'bowl', 'accessory') if x.get(k)})
    # presents: every wrapping paper and ribbon combination
    recipe('gift_box', mc('paper', 'paper', 'paper', 'string')); v = {}; NAMES['block.realitycraft.gift_box'] = 'Gift Box'
    box = lambda t, l: [b(2, 0, 2, 14, 10, 14, t), b(1.5, 10, 1.5, 14.5, 12.4, 14.5, l)]
    used |= model('gift_box_open', [b(2, 0, 2, 14, .8, 14, 'card_paper'), b(2, .8, 2, 14, 10, 3, 'card_paper'), b(2, .8, 13, 14, 10, 14, 'card_paper'), b(2, .8, 3, 3, 10, 13, 'card_paper'), b(13, .8, 3, 14, 10, 13, 'card_paper'), b(3, .8, 3, 13, 5, 13, 'white_cotton')])
    for pa in range(6):
        for ri in range(6):
            R = f'ribbon_{ri}'; used |= model(f'present_{pa}_{ri}', box(f'wrap_{pa}', f'wrap_{pa}') + [b(7, -.02 + .02, 1.9, 9, 10, 14.1, R), b(1.9, 0, 7, 14.1, 10, 9, R), b(7, 10, 1.4, 9, 12.5, 14.6, R), b(1.4, 10, 7, 14.6, 12.5, 9, R), b(4, 12.4, 7, 8, 14.8, 9, R, ('z', 22.5, [8, 12.4, 8])), b(8, 12.4, 7, 12, 14.8, 9, R, ('z', -22.5, [8, 12.4, 8])), b(7.2, 12.4, 6.8, 8.8, 14, 9.2, R)])
            for d, r in ROT.items():
                v[f'facing={d},paper={pa},ribbon={ri},wrapped=true'] = {'model': f'{NS}:block/present_{pa}_{ri}', **({'y': r} if r else {})}; v[f'facing={d},paper={pa},ribbon={ri},wrapped=false'] = {'model': f'{NS}:block/gift_box_open', **({'y': r} if r else {})}
    wj(f'{A}/blockstates/gift_box.json', {'variants': v}); sel = lambda prop, cases, fb: {'type': 'minecraft:select', 'property': 'minecraft:block_state', 'block_state_property': prop, 'cases': [{'when': k, 'model': m} for k, m in cases], 'fallback': fb}; M = lambda n: {'type': 'minecraft:model', 'model': f'{NS}:block/{n}'}
    wj(f'{A}/items/gift_box.json', {'model': sel('wrapped', [('true', sel('paper', [(str(pa), sel('ribbon', [(str(ri), M(f'present_{pa}_{ri}')) for ri in range(6)], M(f'present_{pa}_0'))) for pa in range(6)], M('present_0_0')))], M('gift_box_open'))}); mine['axe'].append('gift_box')
    wj(f'{A}/blockstates/tree_part.json', {'variants': {'': {'model': f'{NS}:block/fraser_fir_christmas_tree'}}}); NAMES['block.realitycraft.tree_part'] = 'Christmas Tree'
    # renderer-only textures
    used |= {'red_velvet', 'white_fur', 'plaid_red', 'green_velvet'}; os.makedirs(A + '/textures/block', exist_ok=True); os.makedirs(A + '/textures/item', exist_ok=True); os.makedirs(A + '/textures/tree', exist_ok=True)
    baub = np.mgrid[0:64, 0:64] / 64; yy, xx = baub; lum = .55 + .4 * np.clip(1 - yy, 0, 1) + .5 * np.exp(-(((xx - .3) / .07) ** 2 + ((yy - .3) / .08) ** 2)) + .22 * np.exp(-(((xx - .72) / .1) ** 2 + ((yy - .36) / .05) ** 2)); T['tree/bauble'] = out(np.clip(lum, 0, 1)[..., None] * np.ones(3)); r = seed('glit'); g = np.where(r.random((64, 64)) > .72, 1.0, .5 + .3 * (1 - yy)); T['tree/bauble_glitter'] = out(g[..., None] * np.ones(3)); band = np.stack([rgb([0xE03131, 0xF0861F, 0xF0D22B, 0x2FA84B, 0x2F5FD0, 0x7E3BC8][min(5, int(i / 64 * 6))]) for i in range(64)])[:, None, :] * np.ones((64, 64, 1)); T['tree/bauble_pride'] = out(band * np.clip(lum, 0, 1.2)[..., None]); d = np.hypot(xx - .5, yy - .5) * 2; st_ = (yy * 5 + .35 * np.abs((xx * 2) % 1 - .5) * 2) % 1 < .45; T['tree/bauble_peppermint'] = out(np.where(st_[..., None], rgb(0xB5141C), rgb(0xF7F2EC)) * np.clip(lum, 0, 1.15)[..., None]); sw = np.sin(np.hypot((xx * 3) % 1 - .5, (yy * 2) % 1 - .5) * 30 + np.arctan2((yy * 2) % 1 - .5, (xx * 3) % 1 - .5) * 2); T['tree/bauble_pearl'] = out((np.clip(lum * .92 + .05, 0, 1) * (1 + .1 * sw))[..., None] * np.ones(3))
    tp = Paint(128, True, w=256) if False else Paint(128, w=256); tr = seed('tinsel')
    for k in range(620): tx, tq, tl = tr.uniform(-.02, 2.02), tr.uniform(-1.0, 1.0) + (0 if k % 2 else math.pi), tr.uniform(.2, .56); tp.col(rgb([0xFFFFFF, 0xDDE3EA, 0xB4BECA, 0xF6F2EA][int(tr.integers(4))])).line([(tx, .5), (tx + math.sin(tq) * tl, .5 - math.cos(tq) * tl)], .0085)
    tc, ta = tp.img(); ta = (ta > .45).astype(np.float32); T['tree/tinsel'] = out(bleed(tc, ta), ta)
    T['tree/glow'] = out(np.ones((64, 64, 3)), np.clip(1 - d, 0, 1) ** 2.2); T['tree/white'] = out(np.ones((16, 16, 3)))
    miss = used - set(T); assert not miss, miss
    n = 0
    for k, im in T.items():
        if '/' not in k and k not in used: continue
        a = np.asarray(im)[..., 3]; im = im.convert('RGB') if a.min() == 255 else im; f = f'{A}/textures/{k if "/" in k else "block/" + k}.png'; im.save(f); n += 1
        if k in META: json.dump(META[k], open(f + '.mcmeta', 'w'))
    for k, l in mine.items(): wj(f'{RES}/data/minecraft/tags/block/mineable/{k}.json', {'replace': False, 'values': [f'{NS}:{i}' for i in l]})
    L = dict(NAMES); L.update(json.load(open(os.path.join(os.path.dirname(__file__), 'lang_extra.json')))); wj(f'{A}/lang/en_us.json', L); wj(f'{RES}/realitycraft_catalog.json', {'blocks': cat, 'items': items})
    xmas = [i for i, x in B.items() if x['group'] not in ('furniture', 'show')] + list(I) + ['gift_box']; print('blocks', len(B) + 2, 'items', len(I), 'christmas entries', len(xmas), 'textures', n)
    json.dump({'christmas_entries': xmas, 'furniture': [i for i, x in B.items() if x['group'] == 'furniture'], 'show': sum(x['group'] == 'show' for x in B.values())}, open(ROOT + '/asset-coverage/content.json', 'w'), indent=0)
if __name__ == '__main__': build()
