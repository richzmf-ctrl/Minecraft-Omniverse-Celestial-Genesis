"""Tileable procedural material toolkit. Everything is original and generated from numbers; no game files are read."""
import math, zlib
import numpy as np
import cairocffi as cairo
from PIL import Image
from scipy.spatial import cKDTree

def seed(s): return np.random.default_rng(zlib.crc32(str(s).encode()))
def rgb(h): return np.asarray(h, np.float32) if np.ndim(h) else np.array([(h >> 16 & 255), (h >> 8 & 255), (h & 255)], np.float32) / 255

def noise(n, sd, lo=1, hi=None, beta=1.6, ax=1.0, ay=1.0):
    """Periodic spectral noise, zero mean, unit deviation. ax/ay > 1 stretch along x/y."""
    r = seed(sd); f = np.fft.fft2(r.standard_normal((n, n)))
    ky, kx = np.meshgrid(np.fft.fftfreq(n, 1 / n), np.fft.fftfreq(n, 1 / n), indexing='ij')
    k = np.sqrt((kx * ax) ** 2 + (ky * ay) ** 2); hi = hi or n / 2
    a = np.where((k >= lo) & (k <= hi), np.maximum(k, 1e-6) ** -beta, 0)
    v = np.real(np.fft.ifft2(f * a)); s = v.std()
    return (v / (s if s > 0 else 1)).astype(np.float32)

def shade(h, k):
    """Directional light from the upper left on a height field (periodic)."""
    gx = np.roll(h, -1, 1) - np.roll(h, 1, 1); gy = np.roll(h, -1, 0) - np.roll(h, 1, 0)
    return np.clip(1 + k * (gx * .6 + gy * .9), .35, 1.7)

def cells(n, count, sd, sy=1.0, relax=2):
    """Periodic Worley cells: F1, F2 distances (pixels) and cell index."""
    r = seed(sd); p = r.random((count, 2)) * n
    yy, xx = np.mgrid[0:n, 0:n] + .5; g = np.stack([xx.ravel(), yy.ravel()], 1)
    def query(p, k):
        t = np.concatenate([p + [dx * n, dy * n] for dx in (-1, 0, 1) for dy in (-1, 0, 1)]); s = np.array([1, sy])
        d, i = cKDTree(t * s).query(g * s, k=k); return d, i % count, t[i[:, 0]]
    for _ in range(relax):
        d, i, near = query(p, 1) if False else query(p, 2)
        off = g - near; c = np.bincount(i[:, 0], minlength=count)
        p = p + .7 * np.stack([np.bincount(i[:, 0], off[:, k], count) / np.maximum(c, 1) for k in (0, 1)], 1); p %= n
    d, i, _ = query(p, 2)
    return d[:, 0].reshape(n, n), d[:, 1].reshape(n, n), i[:, 0].reshape(n, n)

def lerp(a, b, t): return a + (b - a) * t
def sm(a, b, x): t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)
def ramp(t, *cols):
    """Colour ramp over t in 0..1."""
    t = np.clip(t, 0, 1) * (len(cols) - 1); i = np.minimum(t.astype(int), len(cols) - 2); f = (t - i)[..., None]
    c = np.stack([rgb(x) if isinstance(x, int) else np.asarray(x, np.float32) for x in cols]); return c[i] * (1 - f) + c[i + 1] * f
def pct(x):
    """Maps values to their rank 0..1 so ramps always use the full range."""
    s = np.argsort(np.argsort(x.ravel())); return (s / (x.size - 1)).reshape(x.shape).astype(np.float32)

def out(c, a=None):
    c = np.clip(c, 0, 1); a = np.ones(c.shape[:2], np.float32) if a is None else np.clip(a, 0, 1)
    return Image.fromarray((np.dstack([c, a]) * 255 + .5).astype(np.uint8), 'RGBA')
def arr(im): a = np.asarray(im.convert('RGBA'), np.float32) / 255; return a[..., :3].copy(), a[..., 3].copy()

class Paint:
    """Antialiased cairo canvas in 0..1 coordinates; tile=True repeats shapes over the edges."""
    def __init__(s, n, tile=False, w=None):
        s.n = n; s.w = w or n; s.tile = tile; s.sf = cairo.ImageSurface(cairo.FORMAT_ARGB32, s.w, n); s.c = cairo.Context(s.sf); s.c.scale(n, n)
        s.c.set_line_cap(cairo.LINE_CAP_ROUND); s.c.set_line_join(cairo.LINE_JOIN_ROUND)
    def _do(s, f):
        for dx in ((-1, 0, 1) if s.tile else (0,)):
            for dy in ((-1, 0, 1) if s.tile else (0,)):
                s.c.save(); s.c.translate(dx, dy); f(s.c); s.c.restore()
    def col(s, c, a=1.0):
        c = rgb(c) if isinstance(c, int) else c; s.rgba = (float(np.clip(c[0], 0, 1)), float(np.clip(c[1], 0, 1)), float(np.clip(c[2], 0, 1)), a); return s
    def poly(s, pts, close=True):
        def f(c):
            c.set_source_rgba(*s.rgba); c.move_to(*pts[0]); [c.line_to(*p) for p in pts[1:]]; c.close_path(); c.fill()
        s._do(f)
    def line(s, pts, w):
        def f(c):
            c.set_source_rgba(*s.rgba); c.set_line_width(w); c.move_to(*pts[0]); [c.line_to(*p) for p in pts[1:]]; c.stroke()
        s._do(f)
    def oval(s, x, y, rx, ry, rot=0):
        def f(c):
            c.save(); c.translate(x, y); c.rotate(rot); c.scale(rx, ry); c.arc(0, 0, 1, 0, 6.2832); c.restore(); c.set_source_rgba(*s.rgba); c.fill()
        s._do(f)
    def leaf(s, x, y, L, w, rot, c0, c1=None):
        """Pointed leaf with a lighter half and a midrib."""
        c0 = rgb(c0) if isinstance(c0, int) else c0; c1 = c0 * 1.22 if c1 is None else c1
        def f(c):
            c.save(); c.translate(x, y); c.rotate(rot)
            for sgn, col in ((-1, c0), (1, c1)):
                c.move_to(0, 0); c.curve_to(L * .25, sgn * w, L * .7, sgn * w * .8, L, 0); c.close_path(); c.set_source_rgba(*[float(min(1, v)) for v in col], 1); c.fill()
            c.move_to(0, 0); c.line_to(L * .9, 0); c.set_line_width(max(w * .16, .4 / s.n)); c.set_source_rgba(*[float(v * .7) for v in c0], .8); c.stroke(); c.restore()
        s._do(f)
    def img(s):
        a = np.frombuffer(bytes(s.sf.get_data()), np.uint8).reshape(s.n, s.sf.get_stride() // 4, 4)[:, :s.w].astype(np.float32) / 255
        al = a[..., 3:]; c = np.where(al > 0, a[..., :3] / np.maximum(al, 1e-4), 0)[..., ::-1]
        return c.copy(), al[..., 0].copy()

def bleed(c, a, it=8):
    """Fills colour under transparent pixels so mipmaps have no dark fringes."""
    c = c * (a > .02)[..., None]; m = (a > .02).astype(np.float32)
    for _ in range(it):
        if m.min() > 0: break
        cs = sum(np.roll(np.roll(c * m[..., None], dx, 1), dy, 0) for dx in (-1, 0, 1) for dy in (-1, 0, 1)); ms = sum(np.roll(np.roll(m, dx, 1), dy, 0) for dx in (-1, 0, 1) for dy in (-1, 0, 1))
        fill = (m == 0) & (ms > 0); c[fill] = (cs / np.maximum(ms, 1)[..., None])[fill]; m[fill] = 1
    if m.min() == 0: c[m == 0] = c[m > 0].mean(0) if (m > 0).any() else .5
    return c

# ---- materials ----
def grit(n, sd, k=.03): return 1 + k * seed('g' + str(sd)).standard_normal((n, n))[..., None].astype(np.float32)

def rock(n, sd, cols, strata=1.0, crack=.5, rough=2.2, speck=0):
    a = noise(n, (sd, 1), 1, 24, 1.3, 1, strata); b = noise(n, (sd, 2), 6, n / 2, .9); h = a * .7 + b * .35
    c = ramp(pct(h), *cols)
    if crack:
        w = noise(n, (sd, 3), 2, 20, 1.2); r = np.abs(noise(n, (sd, 4), 1, 9, 1.0, 1, strata) + w * .28); k = 1 - sm(0, .075, r); m = sm(-.2, .9, noise(n, (sd, 5), 1, 4, 1)); h = h - k * m * 1.4 * crack; c = c * (1 - .42 * crack * k * m)[..., None]
    c = c * shade(h, .055 * rough * 128 / n * (n / 128) ** .5)[..., None]
    if speck:
        s = seed((sd, 's')).random((n, n)); c = np.where((s > 1 - speck)[..., None], c * 1.35, c); c = np.where((s < speck)[..., None], c * .62, c)
    return c * grit(n, sd)

def cobbles(n, sd, count, cols, mortar, gap=.07, sy=1.0, rough=1.0, tint=.16):
    f1, f2, i = cells(n, count, sd, sy); wob = noise(n, (sd, 7), 5, 40, 1) * n * .006; e = (f2 - f1 + wob) / n
    h = sm(0, gap * 2.4, e); r = seed((sd, 'c')); t = 1 + tint * r.standard_normal(count)[i]; base = r.random(count)[i] * .75 + .125 + .11 * noise(n, (sd, 8), 3, 40, 1.1)
    c = ramp(base, *cols) * np.clip(t, .6, 1.4)[..., None]; hh = h * 3 + .25 * noise(n, (sd, 9), 4, n / 2, 1); c = c * shade(hh, .28 * rough * (128 / n) ** .3)[..., None] * (.72 + .28 * h)[..., None]
    m = sm(gap * .35, gap * .95, e)[..., None]; return (lerp(rgb(mortar) * (1 + .1 * noise(n, (sd, 10), 6, n / 2, .8))[..., None], c, m)) * grit(n, sd)

def bricks(n, sd, rows, cols, base, mortar, gap=.055, bevel=.8, tint=.09, offset=.5):
    yy, xx = (np.mgrid[0:n, 0:n] + .5) / n; wob = noise(n, (sd, 1), 3, 40, 1.2) * .0035
    ry = yy * rows; r = np.floor(ry).astype(int) % rows; cx = xx * cols + (r % 2) * offset; q = np.floor(cx).astype(int) % cols
    dy = np.minimum(ry % 1, 1 - ry % 1) / rows + wob; dx = np.minimum(cx % 1, 1 - cx % 1) / cols + wob; e = np.minimum(dx, dy) * 16 / 16
    g = gap / 2 * .55; m = sm(g * .7, g * 1.35, e); h = sm(g, g * 3.4, e); t = 1 + tint * seed((sd, 't')).standard_normal((rows, cols))[r, q]
    c = base * t[..., None] * shade(h * 3 * bevel, .3 * (128 / n) ** .2)[..., None]; mo = rgb(mortar) * (1 + .08 * noise(n, (sd, 5), 6, n / 2, .7))[..., None]
    return lerp(mo, c, m[..., None])

def grain(n, sd, cols, rings=9, vertical=False, knots=1, contrast=1.0):
    """Long wood grain along x (or y)."""
    yy, xx = (np.mgrid[0:n, 0:n] + .5) / n; w = noise(n, (sd, 1), 1, 6, 1.4, 5, 1) * .035; kn = np.zeros((n, n), np.float32); r = seed((sd, 'k'))
    for _ in range(knots):
        kx, ky = r.random(2); dx = (xx - kx + .5) % 1 - .5; dy = (yy - ky + .5) % 1 - .5; d = np.sqrt((dx * .42) ** 2 + dy ** 2); w = w + .03 * np.sign(dy) * np.exp(-(d / .055) ** 2); kn = np.maximum(kn, np.exp(-(np.sqrt((dx * .7) ** 2 + dy ** 2) / .016) ** 2))
    v = np.sin((yy + w) * rings * 2 * math.pi); fib = noise(n, (sd, 3), 8, n / 2, .5, 16, 1); pore = noise(n, (sd, 4), 10, n / 2, .2, 9, 1)
    t = .5 + contrast * (.17 * v + .12 * fib + .1 * noise(n, (sd, 5), 1, 4, 1, 3, 1)); c = ramp(t, *cols); c = c * (1 - .2 * contrast * sm(1.5, 2.6, pore))[..., None] * (1 - .55 * kn)[..., None] * shade(fib, .03)[..., None]
    return np.swapaxes(c, 0, 1) if vertical else c

def planks(n, sd, cols, boards=4, contrast=1.0, gap=1.0):
    c = np.zeros((n, n, 3), np.float32); r = seed((sd, 'b')); bh = n // boards; yy, xx = np.mgrid[0:n, 0:n]
    for b in range(boards):
        g = grain(n, (sd, b), cols, 7 + b % 3, False, 1 if r.random() < .55 else 0, contrast); s = r.integers(n); c[b * bh:(b + 1) * bh] = np.roll(g, s, 1)[b * bh:(b + 1) * bh] * (1 + r.uniform(-.09, .09))
    y = (yy % bh + .5) / bh; e = np.minimum(y, 1 - y) * bh * 128 / n; c *= (.46 + .54 * sm(.2 * gap, 2.6 * gap, e))[..., None]; c *= (1 + .1 * sm(4, 1.6, y * bh * 128 / n) * sm(1.2, 2.2, y * bh * 128 / n))[..., None]
    for b in range(boards):
        j = int(r.integers(n)); d = np.abs((xx - j + n / 2) % n - n / 2) * 128 / n; row = (yy // bh) == b; c = np.where(row[..., None], c * (.5 + .5 * sm(.3, 1.7, d))[..., None], c)
        for off in (-5, 5):
            for fy in (.28, .72): d2 = np.hypot((xx - j - off * n / 128 + n / 2) % n - n / 2, yy - (b + fy) * bh) * 128 / n; c *= (1 - .6 * (1 - sm(.7, 1.7, d2)))[..., None]
    return c * grit(n, sd, .018)

def bark(n, sd, cols, depth=1.0, sx=6, plates=1):
    a = noise(n, (sd, 1), 2, 14, .8, 1, sx); b = noise(n, (sd, 2), 5, n / 2, .8, 1, 3.2); r = 1 - np.abs(a + .3 * b); br = 1 - np.abs(noise(n, (sd, 3), 3, 16, .9, 3.5, 1)); h = r - .35 * sm(.8, 1, br) * plates + .22 * b
    return ramp(pct(h), *cols) * shade(h, .3 * depth * (128 / n) ** .3)[..., None] * grit(n, sd, .03)

def rings(n, sd, cols, barkc):
    yy, xx = (np.mgrid[0:n, 0:n] + .5) / n - .5; sq = np.maximum(np.abs(xx), np.abs(yy)); rd = np.hypot(xx, yy); d = lerp(rd, sq, sm(.2, .5, sq) * .9) + .012 * noise(n, (sd, 1), 1, 8, 1.5)
    a = np.arctan2(yy, xx); v = np.sin(d * 2 * math.pi * 21 + .6 * noise(n, (sd, 2), 1, 5, 1)); t = .55 + .22 * v + .1 * noise(n, (sd, 3), 5, n / 2, .7) - .25 * np.exp(-(rd / .03) ** 2); c = ramp(t, *cols)
    ck = np.zeros((n, n), np.float32); r = seed((sd, 'x'))
    for _ in range(5): q = r.uniform(-math.pi, math.pi); da = np.abs((a - q + math.pi) % (2 * math.pi) - math.pi); ck = np.maximum(ck, (1 - sm(0, .012, da * rd)) * sm(r.uniform(.08, .3), .44, rd))
    c *= (1 - .5 * ck)[..., None]; m = sm(.435, .455, sq + .006 * noise(n, (sd, 4), 3, 30, .8)); return lerp(c, barkc * (.8 + .2 * sm(.5, .46, sq))[..., None], m[..., None])

def fabric(n, sd, col, kind='wool'):
    yy, xx = (np.mgrid[0:n, 0:n] + .5) / n; c = np.ones((n, n, 3), np.float32) * col
    if kind == 'wool': h = noise(n, (sd, 1), 5, 26, .3) * .5 + noise(n, (sd, 2), 14, n / 2, .2) * .5; return c * (1 + .075 * h)[..., None] * shade(h, .1)[..., None]
    if kind == 'weave': h = np.sin(xx * 2 * math.pi * 32) * np.sin(yy * 2 * math.pi * 32) * .8 + noise(n, (sd, 2), 6, n / 2, .5) * .4; return c * (1 + .09 * h)[..., None]
    if kind == 'velvet': h = noise(n, (sd, 3), 1, 7, 1.0); return c * (1 + .13 * h + .04 * noise(n, (sd, 2), 12, n / 2, 0))[..., None]
    k = 14; x = xx * k; fx = x % 1; v = (yy * k * 1.0 + np.abs(fx - .5) * 1.25) % 1; h = np.sin(v * math.pi) * (.5 + .5 * np.sin(fx * math.pi)); return c * (.72 + .42 * h)[..., None] * (1 + .03 * noise(n, (sd, 4), 12, n / 2, 0))[..., None]

def metal(n, sd, col, brushed=.06, scratches=.5, blotch=.05):
    c = np.ones((n, n, 3), np.float32) * col; h = noise(n, (sd, 1), 8, n / 2, .1, 14, 1); c = c * (1 + brushed * h + blotch * noise(n, (sd, 2), 1, 6, 1.2))[..., None]
    s = noise(n, (sd, 3), 4, n / 2, .3, 1, 9); return c * (1 + .22 * scratches * sm(2.4, 3.2, s))[..., None]

def plate_edges(c, n, w=.035, hi=1.28, lo=.6):
    yy, xx = (np.mgrid[0:n, 0:n] + .5) / n; t = np.minimum(xx, yy); b = np.minimum(1 - xx, 1 - yy); c = c * lerp(hi, 1, sm(w * .6, w, t))[..., None]; return c * lerp(lo, 1, sm(w * .6, w, b))[..., None]
