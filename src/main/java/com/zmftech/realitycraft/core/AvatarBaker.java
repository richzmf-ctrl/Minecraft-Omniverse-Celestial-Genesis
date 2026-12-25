package com.zmftech.realitycraft.core;

/** Paints the avatar texture (skin, face, fabric, hair) for a resolved {@link AvatarSpec}. Pure CPU work, safe on worker threads. */
public final class AvatarBaker {
	private final AvatarSpec s;
	private final SkinAnalyzer.Result r;
	private final int size;
	private final HumanMesh shape;
	private final int[] out;

	private AvatarBaker(AvatarSpec spec, SkinAnalyzer.Result r, int size) {
		this.s = spec;
		this.r = r;
		this.size = size;
		this.shape = new HumanMesh(spec, 2);
		this.out = new int[size * size];
	}

	/** Fills in AUTO choices from the skin. Colours are taken from the skin only when the avatar follows it. */
	public static AvatarSpec resolve(AvatarSpec in, SkinAnalyzer.Result r) {
		AvatarSpec s = in.copy();
		if (s.fromSkin && r != null) {
			s.skin = plausibleSkin(r.skin);
			s.hair = r.hair;
			s.eyes = r.eyes;
			s.top = r.top;
			s.bottom = r.bottom;
			s.shoes = r.shoes;
		}
		if (s.topStyle == AvatarSpec.Top.AUTO && s.fromSkin && r != null) {
			int bare = 0;
			for (int i = 5; i < 12; i++) if (r.armBare[i]) bare++;
			if (bare >= 4) s.topStyle = AvatarSpec.Top.TSHIRT;
		}
		if (s.bottomStyle == AvatarSpec.Bottom.AUTO) {
			int bare = 0;
			if (s.fromSkin && r != null) for (int i = 5; i < 10; i++) if (r.legBare[i]) bare++;
			s.bottomStyle = bare >= 3 ? AvatarSpec.Bottom.SHORTS : AvatarSpec.Bottom.JEANS;
		}
		if (s.shoeStyle == AvatarSpec.Shoes.AUTO) s.shoeStyle = AvatarSpec.Shoes.SNEAKERS;
		return s;
	}

	/** Fantasy skins keep their colour, but pure white, black or neon values are pulled in so shading stays visible. */
	static int plausibleSkin(int c) {
		float l = SkinAnalyzer.luma(c);
		if (l > .88f) return mix(c, 0xE8BC9C, .55f);
		if (l < .12f) return mix(c, 0x4A3024, .55f);
		return c;
	}

	/** @return size*size ARGB pixels */
	public static int[] bake(AvatarSpec resolved, SkinAnalyzer.Result r, int size) {
		AvatarBaker b = new AvatarBaker(resolved, r, size);
		b.region(HumanMesh.UV_HEAD, b::head);
		b.region(HumanMesh.UV_TORSO, b::torso);
		b.region(HumanMesh.UV_ARM, b::arm);
		b.region(HumanMesh.UV_LEG, b::leg);
		b.region(HumanMesh.UV_SHOE, b::shoe);
		b.region(HumanMesh.UV_HAIR, b::hair);
		b.region(HumanMesh.UV_HAT, b::hat);
		return b.out;
	}

	private interface Paint {
		int at(float u, float v);
	}

	private void region(float[] uv, Paint p) {
		int x0 = Math.round(uv[0] * size), y0 = Math.round(uv[1] * size), x1 = Math.round(uv[2] * size), y1 = Math.round(uv[3] * size);
		for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) out[y * size + x] = p.at((x - x0 + .5f) / (x1 - x0), (y - y0 + .5f) / (y1 - y0));
	}

	// ---- colour and noise helpers ----

	static int mix(int a, int b, float t) {
		t = Math.max(0, Math.min(1, t));
		int o = 0;
		for (int sh = 0; sh <= 16; sh += 8) o |= Math.round((a >> sh & 255) + ((b >> sh & 255) - (a >> sh & 255)) * t) << sh;
		return o;
	}

	static int mul(int c, float k) {
		int o = 0;
		for (int sh = 0; sh <= 16; sh += 8) o |= Math.max(0, Math.min(255, Math.round((c >> sh & 255) * k))) << sh;
		return o;
	}

	static int mul(int c, float kr, float kg, float kb) {
		return clamp((c >> 16 & 255) * kr) << 16 | clamp((c >> 8 & 255) * kg) << 8 | clamp((c & 255) * kb);
	}

	private static int clamp(float v) {
		return Math.max(0, Math.min(255, Math.round(v)));
	}

	static float hash(int x, int y) {
		int h = x * 374761393 + y * 668265263;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFFFF) / (float) 0xFFFFFF;
	}

	static float noise(float x, float y) {
		int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
		float fx = x - ix, fy = y - iy;
		fx = fx * fx * (3 - 2 * fx);
		fy = fy * fy * (3 - 2 * fy);
		float a = hash(ix, iy), b = hash(ix + 1, iy), c = hash(ix, iy + 1), d = hash(ix + 1, iy + 1);
		return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
	}

	static float fbm(float x, float y) {
		return noise(x, y) * .5f + noise(x * 2.1f + 7, y * 2.1f) * .3f + noise(x * 4.3f, y * 4.3f + 3) * .2f;
	}

	private static float bump(float d, float w) {
		return (float) Math.exp(-d * d / (2 * w * w));
	}

	private static float st(float a, float b, float x) {
		return HumanMesh.smooth(a, b, x);
	}

	// ---- body regions ----

	private int skinTone(float px, float py) {
		int c = mul(s.skin, .97f + .06f * fbm(px * 9, py * 9));
		c = mul(c, .985f + .03f * hash((int) (px * 997), (int) (py * 991)));
		return c;
	}

	private int rosy(int c, float k) {
		return mix(c, mul(c, 1.06f, .78f, .74f), k);
	}

	private int head(float u, float v) {
		if (v > .9f) { // neck strip, also used by the closed eyelids
			float y = (v - .904f) / .09f;
			return 0xFF000000 | mul(skinTone(u * 3, v), .8f + .16f * st(0f, .75f, y));
		}
		float t = Math.min(1, v / .894f), a = HumanMesh.headA(u);
		float[] p = new float[3];
		shape.headPoint(t, a, p);
		float x = p[0], ax = Math.abs(x), y = t * 4.95f;
		boolean front = Math.cos(a) > 0;
		int c = skinTone(u * 5, v * 5);
		int hairC = mul(s.hair, .8f);
		if (front) {
			// warm and cool facial colour zones
			c = rosy(c, .42f * bump(ax - 1.08f, .36f) * bump(t - .635f, .065f));
			c = rosy(c, .38f * bump(x, .28f) * bump(t - .62f, .045f));
			c = mul(c, 1 + .045f * bump(x, .9f) * bump(t - .33f, .09f));
			// soft baked shadows
			c = mul(c, 1 - .15f * bump(ax - .42f, .13f) * bump(t - .485f, .035f));
			c = mul(c, 1 - .13f * bump(ax - .8f, .42f) * bump(t - .565f, .022f));
			c = mul(c, 1 - .12f * bump(ax - .25f, .07f) * bump(t - .6f, .045f));
			c = mul(c, 1 - .15f * bump(x, .17f) * bump(t - .69f, .011f));
			c = mul(c, 1 - .1f * bump(x, .28f) * bump(t - .848f, .015f));
			c = mul(c, 1 - .06f * bump(ax - (.5f + (t - .66f) * 1.6f), .06f) * st(.64f, .67f, t) * (1 - st(.74f, .78f, t)));
			c = mul(c, 1 + .1f * bump(x, .09f) * st(.46f, .52f, t) * (1 - st(.63f, .65f, t)));
			c = mul(c, 1 - .7f * bump(ax - .135f, .048f) * bump(t - .672f, .0055f));
			c = lips(c, x, ax, t);
			if (s.freckles) {
				float f = bump(ax - .8f, .6f) * bump(t - .6f, .06f);
				float k = noise(x * 21 + 40, y * 21);
				c = mix(c, mul(s.skin, .7f, .55f, .45f), f * st(.68f, .8f, k) * .75f);
			}
			c = facialHair(c, x, ax, y, t);
			c = brows(c, x, ax, t, y);
			c = eye(c, x, ax, y);
		}
		c = mul(c, 1 - .3f * st(.955f, 1f, t));
		// scalp colour under the hair, with a soft hairline
		if (s.hairStyle != AvatarSpec.Hair.BALD) {
			float q = Math.abs(a) / (float) Math.PI;
			float line = q < .22f ? .225f + .035f * q / .22f : q < .36f ? .26f + .16f * (q - .22f) / .14f : q < .47f ? .42f + .13f * (q - .36f) / .11f : q < .56f ? .5f : .5f + .25f * st(.56f, .75f, q);
			float k = 1 - st(line - .035f, line + .02f, t + .02f * (noise(a * 26, t * 40) - .5f));
			c = mix(c, hairC, k * .92f);
			if (q > .56f) c = mix(c, hairC, .5f * (1 - st(line, line + .09f, t)));
		}
		return 0xFF000000 | c;
	}

	private int lips(int c, float x, float ax, float t) {
		float half = .58f;
		if (ax > half) return c;
		float e = ax / half, curve = .006f * e * e;
		float mid = .772f - .004f * bump(x, .1f) - .011f * e * e;
		float top = mid - (.032f - .006f * bump(x, .06f) + .005f * bump(ax - .15f, .08f)) * (float) Math.sqrt(1 - e * e);
		float bot = mid + .040f * (float) Math.sqrt(Math.max(0, 1 - e * e * 1.05f));
		float in = st(top - .004f, top + .004f, t) * (1 - st(bot - .006f, bot + .005f, t));
		int lip = mix(mul(s.skin, .93f, .66f, .64f), 0xBE5F5E, .36f);
		lip = mul(lip, t < mid ? .88f : 1.05f + .1f * bump(t - (mid + .013f), .006f) * bump(x, .28f));
		lip = mul(lip, .96f + .08f * noise(x * 34, 1));
		c = mix(c, lip, in * .88f);
		float line = bump(t - mid, .0034f) * st(half + .03f, half - .12f, ax);
		c = mix(c, mul(s.skin, .32f, .2f, .19f), line * .85f);
		return mul(c, 1 - .16f * bump(ax - half, .05f) * bump(t - .772f, .009f));
	}

	private int facialHair(int c, float x, float ax, float y, float t) {
		AvatarSpec.FacialHair f = s.facialHair;
		if (f == AvatarSpec.FacialHair.NONE) return c;
		float moustache = bump(ax - .25f, .34f) * bump(t - .728f, .014f) * 1.3f;
		float jaw = st(.70f, .80f, t + .055f * (ax - .9f)) * (1 - bump(x, .62f) * bump(t - .776f, .03f) * 1.25f) + moustache;
		float k = f == AvatarSpec.FacialHair.MOUSTACHE ? moustache : Math.max(0, Math.min(1, jaw));
		float grain = noise(x * 46, y * 26);
		if (f == AvatarSpec.FacialHair.STUBBLE) return mix(c, mul(s.hair, .6f), k * (.16f + .3f * st(.5f, .8f, grain)));
		return mix(c, mul(s.hair, .55f + .45f * grain), Math.min(1, k * 1.15f) * .93f);
	}

	private int brows(int c, float x, float ax, float t, float y) {
		float e = (ax - .34f) / .98f;
		if (e < -.05f || e > 1.05f) return c;
		float mid = .429f - .010f * (float) Math.sin(Math.max(0, Math.min(1, e)) * 2.7f) + .006f * Math.max(0, e - .6f), w = .0155f * (1 - .62f * e * e);
		float k = (1 - st(w * .55f, w * 1.25f, Math.abs(t - mid))) * st(-.05f, .1f, e) * (1 - st(.86f, 1.05f, e));
		float hairs = noise((ax * 1.1f + y * .85f) * 30, (y - ax * .5f) * 9);
		int browC = mul(s.hair, SkinAnalyzer.luma(s.hair) > .55f ? .62f : .62f);
		return mix(c, browC, k * (.5f + .5f * st(.25f, .7f, hairs)));
	}

	private int eye(int c, float x, float ax, float y) {
		float cx = .78f, cy = .505f * 4.95f, hw = .45f;
		float ex = (ax - cx) / hw, dy = y - cy - .02f * ex; // outer corner sits slightly higher
		if (Math.abs(ex) > 1.35f || Math.abs(dy) > .45f) return c;
		float q = Math.max(0, 1 - ex * ex);
		float top = -.178f * (float) Math.pow(q, .6f), bot = .118f * (float) Math.pow(q, .8f);
		// crease and lid
		float lid = bump(dy - (top - .085f), .016f) * st(1.25f, .7f, Math.abs(ex));
		c = mul(c, 1 - .3f * lid);
		c = mul(c, 1 - .1f * st(top - .09f, top, dy) * (1 - st(top, top + .01f, dy)) * st(1.2f, .8f, Math.abs(ex)));
		boolean in = Math.abs(ex) < 1 && dy > top && dy < bot;
		if (in) {
			int white = mix(0xE9E4DF, 0xC89A90, .3f * st(.6f, 1f, Math.abs(ex)));
			white = mul(white, .70f + .30f * st(top, top + .12f, dy));
			float ix = ax - cx + .015f, iy = dy + .022f, d = (float) Math.sqrt(ix * ix + iy * iy);
			int iris = s.eyes;
			float il = SkinAnalyzer.luma(iris);
			if (il < .2f) iris = mix(iris, 0x5B3A22, .6f);
			if (il > .75f) iris = mul(iris, .72f);
			float ang = (float) Math.atan2(iy, ix);
			iris = mul(iris, .8f + .5f * noise(ang * 7 + 30, d * 14) + .28f * st(-.05f, .12f, iy));
			iris = mix(iris, mul(iris, .28f), st(.13f, .168f, d));
			int e = mix(iris, white, st(.162f, .178f, d));
			e = mix(0x0C0A0A, e, st(.066f, .08f, d));
			e = mul(e, .68f + .32f * st(top, top + .06f, dy));
			float gx = x < 0 ? ax - cx - .055f : ax - cx + .055f; // both highlights on the same side
			e = mix(e, 0xFFFFFF, .95f * (1 - st(.022f, .042f, (float) Math.hypot(gx, iy + .062f))));
			c = e;
		}
		float lash = bump(dy - top, ex > .2f ? .024f : .018f) * st(1.1f, .92f, Math.abs(ex));
		c = mix(c, mul(s.hair, .22f), lash * .92f);
		float low = bump(dy - bot, .011f) * st(1.05f, .85f, Math.abs(ex));
		c = mul(c, 1 - .3f * low);
		// wing of the outer lashes and tear duct
		c = mix(c, mul(s.hair, .22f), .6f * bump(dy + .045f + (ex - 1) * .16f, .016f) * st(.86f, 1f, ex) * (1 - st(1.06f, 1.2f, ex)));
		return mix(c, mul(s.skin, 1f, .66f, .62f), .75f * bump(ex + .98f, .07f) * bump(dy, .04f));
	}

	/** Colour of an original clothing grid with softened pixel borders, so a pixel outfit reads as printed or dyed cloth. */
	private int cloth(int[] g, int w, float col, float row, float px, float py) {
		col += (noise(px * 22, py * 22) - .5f) * .35f;
		row += (noise(px * 22 + 50, py * 22) - .5f) * .35f;
		float fx = col - .5f, fy = row - .5f;
		int ix = (int) Math.floor(fx), iy = (int) Math.floor(fy);
		float tx = st(.28f, .72f, fx - ix), ty = st(.28f, .72f, fy - iy);
		int y0 = Math.max(0, Math.min(11, iy)), y1 = Math.max(0, Math.min(11, iy + 1)), x0 = Math.floorMod(ix, w), x1 = Math.floorMod(ix + 1, w);
		return mix(mix(g[y0 * w + x0], g[y0 * w + x1], tx), mix(g[y1 * w + x0], g[y1 * w + x1], tx), ty);
	}

	private static float knit(float u, float v, float cols, float rows) {
		float x = u * cols, y = v * rows, fx = x - (float) Math.floor(x);
		float yy = y + Math.abs(fx - .5f) * 1.3f, fy = yy - (float) Math.floor(yy);
		return .8f + .2f * (float) Math.sin(fy * Math.PI) * (.6f + .4f * (float) Math.sin(fx * Math.PI)) + .05f * (float) Math.abs(fx - .5f);
	}

	private static float folds(float x, float y) {
		float n = fbm(x * 3.2f + y * 1.2f, y * 1.4f - x * .6f);
		return .84f + .3f * n;
	}

	private static int plaid(int base, float x, float y) {
		float fx = x - (float) Math.floor(x), fy = y - (float) Math.floor(y);
		int c = base;
		if (fx < .5f) c = mul(c, .62f);
		if (fy < .5f) c = mul(c, .62f);
		if (Math.abs(fx - .75f) < .035f || Math.abs(fy - .75f) < .035f) c = mix(c, 0xF0E2C8, .62f);
		if (Math.abs(fx - .25f) < .03f || Math.abs(fy - .25f) < .03f) c = mix(c, 0x2F5D3A, .7f);
		return c;
	}

	/** Fair Isle bands: motif index by row, in knit stitches. */
	private static int christmasKnit(int base, float u, float v, float cols, float rows) {
		int x = (int) Math.floor(u * cols), y = (int) Math.floor(v * rows);
		int m = Math.floorMod(x, 12), row = Math.floorMod(y, 34);
		int cream = 0xF1E7D3, green = 0x2C5B3B;
		if (row == 0 || row == 12 || row == 20) return cream;
		if (row >= 2 && row <= 10) { // eight-pointed snowflake, 9 stitches wide
			int dx = Math.abs(m - 5), dy = Math.abs(row - 6);
			if (dx <= 4 && (dx == dy || dx == 0 || dy == 0) && dx + dy < 7) return cream;
			return base;
		}
		if (row >= 14 && row <= 18) { // small trees
			int dx = Math.abs(Math.floorMod(x, 8) - 3), d = row - 14;
			return dx <= d * .8f && d < 4 ? green : dx == 0 && d == 4 ? 0x6B4A2E : cream;
		}
		if (row == 22 || row == 24) return Math.floorMod(x + (row == 22 ? 0 : 1), 2) == 0 ? green : base;
		return row > 26 && Math.floorMod(x, 6) == 0 && row % 4 == 0 ? cream : base;
	}

	private int fabricTop(float u, float v, float px, float py, int base) {
		int c = base;
		switch (s.topStyle) {
		case CHRISTMAS_SWEATER -> c = mul(christmasKnit(base, u, v, 84, 58), knit(u, v, 84, 58));
		case SWEATER, AUTO -> c = mul(base, knit(u, v, 96, 64) + .02f);
		case PAJAMAS -> c = plaid(base, u * 12, v * 8);
		case WINTER_JACKET -> c = mul(base, .93f + .1f * noise(u * 50, v * 14));
		case LEATHER_JACKET -> {
			// worn, glossy leather: broad soft reflections over a fine grain
			float sheen = st(.52f, .8f, fbm(px * 1.5f + 11, py * .8f)), crease = st(.62f, .72f, noise(px * 5 + 3, py * 2.4f));
			c = mul(mix(base, 0x2B1B16, .6f), .9f + .1f * noise(u * 120, v * 120) - .14f * crease);
			c = mix(c, 0xB79A8C, .34f * sheen);
		}
		default -> c = mul(base, .95f + .08f * hash((int) (u * 260), (int) (v * 200)));
		}
		return mul(c, folds(px, py));
	}

	private int torso(float u, float v) {
		float a = (u - .5f) * 2 * (float) Math.PI, y = -2.35f + 12.45f * v;
		if (s.topStyle == AvatarSpec.Top.BARE) return 0xFF000000 | necklace(bareTorso(u, v, a, y), u, a, y);
		boolean pattern = (s.topStyle == AvatarSpec.Top.AUTO || s.topStyle == AvatarSpec.Top.TSHIRT) && s.fromSkin && r != null;
		int base = pattern ? cloth(r.torso, 24, 4 + a / (2 * (float) Math.PI) * 24, (y + 1.4f) / 11f * 12, u * 2, v) : s.top;
		int c = fabricTop(u, v, u * 6, v * 4, base);
		float ab = Math.abs(a);
		boolean open = s.topStyle == AvatarSpec.Top.LEATHER_JACKET, zip = open || s.topStyle == AvatarSpec.Top.WINTER_JACKET;
		if (open && y > -1.4f && ab < .13f + .30f * (1 - st(-1.4f, 9f, y))) c = mul(0xD9D4CB, .86f + .12f * fbm(u * 20, v * 9));
		if (zip && Math.abs(ab - (open ? .13f + .30f * (1 - st(-1.4f, 9f, y)) : 0)) < .018f) c = 0x9A968E;
		if (s.topStyle == AvatarSpec.Top.HOODIE && y > 5.4f && y < 8.2f && ab < 1.0f) {
			float edge = Math.min(Math.min(y - 5.4f, 8.2f - y), (1.0f - ab) * 2.6f - (8.2f - y) * .1f);
			c = mul(c, edge < .09f ? .68f : 1.05f);
		}
		if (s.topStyle == AvatarSpec.Top.HOODIE && Math.abs(ab - .19f) < .022f && y > -.7f && y < 2.3f) c = 0xE8E3DA;
		if (s.topStyle == AvatarSpec.Top.PAJAMAS && ab < .02f) c = mul(c, .6f);
		if (s.topStyle == AvatarSpec.Top.PAJAMAS && ab < .035f && Math.abs((y + 20) % 1.6f - .8f) < .1f) c = 0xEFE7D6;
		// hem ribbing, side shading, armpits
		if (y > 9.0f && !open) c = mul(c, .84f + .1f * (float) Math.sin(u * 420));
		c = mul(c, 1 - .24f * bump(ab - 1.57f, .4f) * (1 - st(1f, 6.5f, y)));
		c = mul(c, 1 - .1f * bump(a, .07f) * bump(y - 2f, 2f));
		// neckline
		float neck = (s.topStyle == AvatarSpec.Top.TSHIRT || s.topStyle == AvatarSpec.Top.LEATHER_JACKET ? -1.3f : -1.72f) - .8f * (1 - (float) Math.cos(a)) * .5f + (s.topStyle == AvatarSpec.Top.PAJAMAS ? 1.5f * bump(a, .2f) : 0);
		if (y < neck) c = mul(skinTone(u * 4, v * 3), .9f);
		else if (y < neck + .28f) c = mul(s.topStyle == AvatarSpec.Top.CHRISTMAS_SWEATER ? 0xE9DEC9 : base, .76f + .12f * (float) Math.sin(u * 300));
		return 0xFF000000 | necklace(c, u, a, y);
	}

	/** Neutral, athletic upper body with swimwear waistband. */
	private int bareTorso(float u, float v, float a, float y) {
		if (y > 8.27f) {
			int w = mul(s.bottom, y < 8.95f ? .86f + .12f * (float) Math.sin(u * 330) : .9f + .16f * fbm(u * 26, v * 40));
			float ab = Math.abs(a);
			if (y > 8.5f && Math.abs(ab - .06f - .02f * (float) Math.sin(y * 5)) < .022f) w = 0xE9E2D6;
			return w;
		}
		float ab = Math.abs(a), front = (float) Math.max(0, Math.cos(a)), back = (float) Math.max(0, -Math.cos(a));
		int c = skinTone(u * 6, v * 5);
		c = mul(c, 1 - .2f * front * bump(y - 3.0f - .35f * bump(ab - .55f, .3f), .22f) * st(.05f, .2f, ab) * (1 - st(.95f, 1.2f, ab)));
		c = mul(c, 1 + .08f * front * bump(y - 1.4f, 1f) * bump(ab - .5f, .3f));
		c = mul(c, 1 - .17f * front * bump(a, .04f) * st(.2f, 1.4f, y) * (1 - st(7.4f, 8.2f, y)));
		for (float r0 : new float[]{4.35f, 5.45f, 6.5f}) c = mul(c, 1 - .09f * front * bump(y - r0, .12f) * st(.02f, .1f, ab) * (1 - st(.34f, .5f, ab)));
		c = mul(c, 1 - .11f * front * bump(ab - .5f, .07f) * st(3.6f, 4.6f, y) * (1 - st(7.6f, 8.6f, y)));
		c = mul(c, 1 - .35f * bump(a, .03f) * bump(y - 7.1f, .11f));
		c = mul(c, 1 - .13f * back * bump(ab - (float) Math.PI, .06f) * st(-.5f, 1f, y));
		c = mul(c, 1 - .07f * back * bump(ab - 2.45f, .16f) * bump(y - 2.2f, 1f));
		c = mul(c, 1 - .15f * bump(y + .95f, .13f) * front * st(.12f, .25f, ab) * (1 - st(1f, 1.3f, ab)));
		c = rosy(c, .1f * bump(y + .4f, .9f));
		c = mul(c, 1 - .1f * bump(ab - 1.57f, .35f) * (1 - st(1f, 6.5f, y)));
		return mul(c, 1 - .18f * st(7.9f, 8.27f, y));
	}

	private int necklace(int c, float u, float a, float y) {
		float ab = Math.abs(a);
		if (s.neck == AvatarSpec.Neck.SILVER_CHAIN) {
			float ly = -1.5f + 1.5f * (float) Math.cos(Math.min(1.57f, ab * 1.7f)), d = Math.abs(y - ly);
			if (ab < .95f && d < .05f) return hash((int) (u * 420), 5) > .45f ? 0xF2F3F4 : 0x9DA3A8;
			if (ab < .95f && y > ly && y - ly < .13f) return mul(c, .82f);
		}
		if (s.neck == AvatarSpec.Neck.NECKLACE) {
			float ly = -1.25f + 1.7f * (float) Math.cos(Math.min(1.57f, ab * 1.9f));
			if (ab < .8f && Math.abs(y - ly) < .07f) c = hash((int) (u * 300), 3) > .4f ? 0xE6C36A : 0x9F7C32;
			if (Math.hypot(a * 3, y - ly - .2f) < .22f && ab < .1f) c = 0xF0D27C;
		}
		return c;
	}

	private int arm(float u, float v) {
		float a = (u - .5f) * 2 * (float) Math.PI;
		if (v > .8f) {
			float k = (v - .8f) / .2f;
			if (s.gloves) return 0xFF000000 | mul(0x7A1F22, knit(u, k, 60, 12));
			int c = rosy(skinTone(u * 6, v * 4), .1f + .24f * st(.5f, 1f, k));
			// finger joints and nails
			if (u > .5f) {
				c = mul(c, 1 - .1f * (bump(k - .38f, .04f) + bump(k - .7f, .035f)) * (.5f + .5f * noise(u * 40, k * 60)));
				if (Math.cos(((u - .52f) / .46f - .5f) * 2 * Math.PI) < -.72 && k > .8f && k < .95f) c = mix(c, 0xF0CDBE, .5f);
			} else c = mul(c, .95f + .07f * noise(u * 40, k * 10));
			return 0xFF000000 | c;
		}
		float d = v / .8f * 10.1f;
		float row = d / 9.9f * 12;
		boolean pattern = (s.topStyle == AvatarSpec.Top.AUTO || s.topStyle == AvatarSpec.Top.TSHIRT) && s.fromSkin && r != null;
		boolean bare = s.topStyle == AvatarSpec.Top.BARE || s.topStyle == AvatarSpec.Top.TSHIRT ? s.topStyle == AvatarSpec.Top.BARE || d > 4.07f : d > 9.8f;
		if (bare) {
			int c = skinTone(u * 4, v * 6);
			c = mul(c, 1 - (s.topStyle == AvatarSpec.Top.BARE ? 0 : .16f * (1 - st(4f, 4.7f, d))) - .07f * (float) Math.max(0, Math.sin(a)));
			c = rosy(c, .16f * bump(d - 5.8f, .5f) * (float) Math.max(0, -Math.cos(a)));
			return 0xFF000000 | c;
		}
		int base = pattern ? cloth(r.arm, 16, 6 + a / (2 * (float) Math.PI) * 16, s.topStyle == AvatarSpec.Top.TSHIRT ? Math.min(row * .7f, 3.4f) : Math.min(row, 10.4f), u * 1.4f, v * 1.2f) : s.top;
		int c = fabricTop(u * .55f, v * .9f, u * 4 + 9, v * 5, base);
		c = mul(c, 1 - .13f * Math.abs((float) Math.sin(d * 3.4f + a)) * bump(d - 5f, 1.2f));
		if (s.topStyle == AvatarSpec.Top.TSHIRT ? d > 3.85f : d > 8.9f) c = mul(c, .8f + .1f * (float) Math.sin(u * 260));
		return 0xFF000000 | c;
	}

	private int leg(float u, float v) {
		float a = (u - .5f) * 2 * (float) Math.PI, y = 8.3f + 14.3f * v;
		boolean swim = s.bottomStyle == AvatarSpec.Bottom.SWIM_SHORTS, shorts = swim || s.bottomStyle == AvatarSpec.Bottom.SHORTS;
		if (shorts && y > 14.68f) {
			int c = skinTone(u * 4, v * 6);
			c = rosy(c, .2f * bump(y - 15.9f, .6f) * (float) Math.max(0, Math.cos(a)));
			return 0xFF000000 | mul(c, 1 - .2f * (1 - st(14.6f, 15.4f, y)));
		}
		boolean pattern = s.fromSkin && r != null && s.bottomStyle != AvatarSpec.Bottom.PAJAMAS;
		int base = pattern ? mix(s.bottom, cloth(r.leg, 16, 6 + a / (2 * (float) Math.PI) * 16, Math.min(9.4f, (y - 8.3f) / 13.7f * 12), u, v), .6f) : s.bottom;
		int c;
		switch (s.bottomStyle) {
		case JEANS -> {
			float twill = .9f + .12f * hash((int) (u * 256 + v * 256), (int) (v * 256) / 2) + .05f * noise(u * 120, v * 300);
			c = mul(base, twill);
			// worn thighs and knees
			c = mix(c, mix(base, 0xC9D3DC, .5f), .26f * (float) Math.max(0, Math.cos(a)) * (bump(y - 11.5f, 1.6f) + bump(y - 16f, .9f)) * (.5f + .7f * fbm(u * 20, v * 30)));
			if (Math.abs(Math.abs(a) - 1.57f) < .03f) c = mul(c, .72f);
			if (Math.abs(Math.abs(a) - 1.66f) < .012f) c = 0xB08A4E;
			if (y > 21.9f) c = mix(c, 0xA9B6C2, .25f);
		}
		case PAJAMAS -> c = plaid(base, u * 7, v * 12);
		case CARGO -> {
			c = mul(base, .93f + .1f * hash((int) (u * 220), (int) (v * 220)));
			float ab = Math.abs(a);
			if (ab > 1.0f && ab < 2.2f && y > 13f && y < 16.4f) c = mul(c, ab < 1.06f || ab > 2.14f || y < 13.1f || y > 16.3f || Math.abs(y - 13.9f) < .06f ? .62f : 1.04f);
		}
		default -> {
			c = mul(base, .95f + .08f * hash((int) (u * 200), (int) (v * 200)));
			if (swim) c = mul(c, .88f + .22f * fbm(u * 26, v * 40)); // crinkled quick-dry cloth
			if (swim && y > 14.35f && y < 14.45f) c = mul(c, .75f);
		}
		}
		c = mul(c, folds(u * 4, v * 7));
		c = mul(c, 1 - .16f * (float) Math.abs(Math.sin(y * 2.6f + a * 1.3f)) * (bump(y - 21.2f, 1.3f) + .7f * bump(y - 15.9f, .9f) + .5f * bump(y - 9f, .7f)));
		c = mul(c, 1 - .2f * (1 - st(8.3f, 10f, y)));
		return 0xFF000000 | c;
	}

	private int shoe(float u, float v) {
		if (s.shoeStyle == AvatarSpec.Shoes.BAREFOOT) {
			int c = rosy(skinTone(u * 5, v * 5), .25f * st(.7f, 1f, v));
			float toes = (u + .5f) % 1f;
			if (v > .84f && Math.abs(toes * 14 - Math.round(toes * 14)) < .08f) c = mul(c, .75f);
			return 0xFF000000 | c;
		}
		boolean boot = s.shoeStyle == AvatarSpec.Shoes.WINTER_BOOTS;
		float top = Math.min(u, 1 - u); // 0 on the instep, 0.5 under the sole
		int c = boot ? mix(s.shoes, 0x5A3E28, .5f) : s.shoes;
		c = mul(c, .85f + .3f * fbm(u * 14, v * 10));
		if (top > .335f) c = mul(boot ? 0x2A2420 : 0xDAD5CA, .85f + .2f * noise(v * 60, 2) * (top > .36f ? 1 : .6f));
		else if (top > .322f) c = mul(c, .55f);
		if (v > .38f && v < .72f && top < .1f) {
			float l = (v * 42) % 1f;
			c = l < .5f ? mul(boot ? 0xB98F55 : 0xF1EEE8, .8f + .4f * l) : mul(c, .6f);
		}
		if (boot && v < .05f) c = mul(0xE6DCCB, .8f + .25f * fbm(u * 60, v * 60));
		return 0xFF000000 | c;
	}

	private int hairColour(float strand, float f) {
		int c = mul(s.hair, .72f + .5f * strand);
		float l = SkinAnalyzer.luma(s.hair);
		if (l < .1f) c = mix(c, 0x3A3230, .35f * strand);
		switch (s.streaks) {
		case HIGHLIGHTS -> c = mix(c, 0xD8AE78, .5f * st(.5f, .85f, strand) * st(.15f, .6f, f));
		case SILVER -> c = strand > .6f ? mix(c, 0xCBCBCF, .75f) : c;
		case DYED_RED -> c = strand > .5f ? mix(c, 0xB3202C, .7f) : c;
		case DYED_BLUE -> c = strand > .5f ? mix(c, 0x2A5FB8, .7f) : c;
		default -> {
		}
		}
		return mul(c, .8f + .26f * st(0, .3f, f) + .1f * bump(f - .35f, .1f));
	}

	private int hair(float u, float v) {
		if (u < .25f) {
			float n = noise(u * 420, v * 7), m = noise(u * 130, v * 3 + 9);
			return 0xFF000000 | mul(hairColour(n * .6f + m * .4f, .4f), .82f);
		}
		float k = (u - .25f) / .0625f;
		int card = (int) k;
		float x = (k - card) / .97f, f = Math.max(0, Math.min(1, (v - .02f) / .96f));
		float drift = x + .05f * (float) Math.sin(f * 5 + card);
		float fine = noise(drift * 13 + card * 31, f * 1.6f + card * 7), wide = noise(drift * 5 + card * 17, f * .7f);
		float edge = 1 - Math.abs(x - .5f) * 2;
		// strands thin out towards the edges and the tip
		float need = .12f + .62f * f * f * f + .55f * (1 - st(0f, .38f, edge));
		boolean solid = fine * .55f + wide * .45f + .12f > need;
		int c = hairColour(fine, f);
		return (solid ? 0xFF000000 : 0) | c;
	}

	private int hat(float u, float v) {
		if (v < .5f) { // scarf
			float k = v / .5f;
			if (s.neck == AvatarSpec.Neck.LONG_RED_SCARF) {
				// brushed wool with a twisted fringe at the ends
				boolean gap = k > .9f && Math.abs((u * 30) % 1f - .5f) > .3f;
				int w = mul(0xC2182E, (.84f + .2f * fbm(u * 46, k * 90)) * (.82f + .3f * fbm(u * 7, k * 5)) * (k > .885f && k < .9f ? .7f : 1));
				return (gap ? 0 : 0xFF000000) | w;
			}
			int c = s.neck == AvatarSpec.Neck.WINTER_SCARF ? plaid(0x7E8790, u * 5, k * 4) : 0xA5232A;
			if (s.neck == AvatarSpec.Neck.RED_SCARF && k > .9f) c = 0xE9DEC9;
			return 0xFF000000 | mul(c, knit(u, k, 40, 34) * (.8f + .3f * fbm(u * 9, k * 7)));
		}
		if (v > .83f) return 0xFF000000 | mul(0xF3EEE6, .78f + .3f * fbm(u * 40, v * 110));
		int c = s.hat == AvatarSpec.Hat.SANTA ? 0xB01F27 : s.hat == AvatarSpec.Hat.BEANIE ? mix(s.top, 0x8E2A2F, .3f) : 0x1F2B4A;
		float k = (v - .5f) / .33f;
		float tex = s.hat == AvatarSpec.Hat.BEANIE ? .72f + .3f * Math.abs((float) Math.sin(u * 110)) : .9f + .14f * fbm(u * 70, v * 120);
		return 0xFF000000 | mul(c, tex * (.84f + .26f * fbm(u * 7, k * 4)));
	}
}
