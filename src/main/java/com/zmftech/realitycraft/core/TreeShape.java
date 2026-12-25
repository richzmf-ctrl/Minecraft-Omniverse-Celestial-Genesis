package com.zmftech.realitycraft.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Geometry shared by client and server: tree sizes, filler cells and the fixed attachment points for ornaments. Units are blocks. */
public final class TreeShape {
	public enum Size {
		TABLETOP(0.95f, .34f, 16), SMALL(1.95f, .62f, 30), MEDIUM(2.95f, 1.0f, 60), LARGE(4.9f, 1.65f, 120), EXTRA_LARGE(7.9f, 2.6f, 220);

		public final float height, radius;
		public final int points;

		Size(float h, float r, int n) {
			height = h;
			radius = r;
			points = n;
		}
	}

	public enum Variety {
		FRASER_FIR(1f, 1f), BALSAM_FIR(1.02f, 1.05f), DOUGLAS_FIR(1.06f, 1.12f), NORWAY_SPRUCE(.92f, .95f), BLUE_SPRUCE(1f, 1.05f), ARTIFICIAL_GREEN(1f, 1.15f), ARTIFICIAL_WHITE(1f, 1.1f), SNOWY(1.04f, 1f), TABLETOP(1f, 1f), PUBLIC(1f, 1.1f);

		/** Width and foliage density relative to the average tree. */
		public final float width, density;

		Variety(float w, float d) {
			width = w;
			density = d;
		}

		public String id() {
			return switch (this) {
			case TABLETOP -> "tabletop_christmas_tree";
			case PUBLIC -> "public_christmas_tree";
			case SNOWY -> "snowy_christmas_tree";
			default -> name().toLowerCase(java.util.Locale.ROOT) + "_christmas_tree";
			};
		}
	}

	/** One place where an ornament can hang; yaw is the outward direction in radians. */
	public record Point(float x, float y, float z, float yaw) {
	}

	private static final Point[][] POINTS = new Point[Size.values().length][];

	private TreeShape() {
	}

	/** Height where the foliage starts. */
	public static float base(Size s) {
		return s == Size.TABLETOP ? .14f : s == Size.SMALL ? .2f : s == Size.MEDIUM ? .28f : .4f;
	}

	/** Foliage radius at a height. */
	public static float radius(Size s, float y) {
		float t = (y - base(s)) / (s.height - base(s));
		if (t < 0 || t > 1) return 0;
		return s.radius * (float) (Math.pow(1 - t, .86) * (1 - .12 * Math.exp(-t * 18)));
	}

	public static Point[] points(Size s) {
		Point[] p = POINTS[s.ordinal()];
		if (p != null) return p;
		p = new Point[s.points];
		float lo = base(s) + .12f * s.height / 3, hi = s.height * .93f;
		for (int i = 0; i < p.length; i++) {
			// equal area per point on the cone, golden angle around it
			float f = 1 - (float) Math.sqrt(1 - (i + .5f) / p.length * .985f), y = lo + (hi - lo) * f;
			float a = (float) (i * 2.399963229728653 % (2 * Math.PI)), r = radius(s, y) * .97f;
			p[i] = new Point((float) Math.sin(a) * r, y, (float) Math.cos(a) * r, a);
		}
		return POINTS[s.ordinal()] = p;
	}

	/** Nearest attachment point to a position relative to the trunk base centre, or -1 when nothing is within reach. */
	public static int nearest(Size s, double x, double y, double z, java.util.function.IntPredicate allowed) {
		Point[] p = points(s);
		int best = -1;
		double bd = s == Size.TABLETOP ? .25 : s == Size.SMALL ? .6 : 1.3;
		bd *= bd;
		for (int i = 0; i < p.length; i++) {
			if (!allowed.test(i)) continue;
			double dx = p[i].x - x, dy = p[i].y - y, dz = p[i].z - z, d = dx * dx + dy * dy + dz * dz;
			if (d < bd) {
				bd = d;
				best = i;
			}
		}
		return best;
	}

	/** Block cells (x, y, z offsets) the tree occupies besides its trunk block. */
	public static List<int[]> cells(Size s) {
		List<int[]> out = new ArrayList<>();
		int h = (int) Math.ceil(s.height - .05f), r = (int) Math.ceil(s.radius);
		for (int y = 0; y < h; y++) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
			if (x == 0 && y == 0 && z == 0) continue;
			if (x == 0 && z == 0) {
				out.add(new int[]{x, y, z});
				continue;
			}
			// a side cell is used when the cone reaches at least a third of the way into it
			float cone = radius(s, Math.max(y + .15f, base(s) + .01f));
			double nx = Math.max(0, Math.abs(x) - .5), nz = Math.max(0, Math.abs(z) - .5);
			if (cone - Math.sqrt(nx * nx + nz * nz) > .34f) out.add(new int[]{x, y, z});
		}
		return out;
	}

	/** Boxes {x0,y0,z0,x1,y1,z1} in 0..1 cell space that approximate the cone inside one cell. */
	public static List<float[]> boxes(Size s, int cx, int cy, int cz) {
		List<float[]> out = new ArrayList<>();
		int steps = 4;
		for (int i = 0; i < steps; i++) {
			float y0 = i / (float) steps, y1 = (i + 1f) / steps, r = radius(s, Math.max(cy + (y0 + y1) / 2, 0)) * .92f;
			if (cx == 0 && cz == 0) r = Math.max(r, cy + y0 < s.height ? .07f : 0);
			if (r <= .02f) continue;
			// square with the same area as the cone's circle
			float e = r * .886f, x0 = Math.max(0, .5f - e - cx), x1 = Math.min(1, .5f + e - cx), z0 = Math.max(0, .5f - e - cz), z1 = Math.min(1, .5f + e - cz);
			if (x1 - x0 > .02f && z1 - z0 > .02f) out.add(new float[]{x0, y0, z0, x1, Math.min(y1, s.height + .05f - cy), z1});
		}
		return out;
	}

	/**
	 * Static foliage mesh. UV: the left half of the texture (u &lt; .5) is a branch sprig, the right half is split into
	 * dense inner needles (top) and bark (bottom).
	 */
	public static MeshData foliage(Variety v, Size s, int lod) {
		MeshData m = new MeshData();
		Random rnd = new Random(v.ordinal() * 31L + s.ordinal());
		float h = s.height, b = base(s), w = v.width;
		// trunk
		ring(m, 6, 0, b + .25f * h, s == Size.TABLETOP ? .035f : .03f + .022f * h, s == Size.TABLETOP ? .03f : .02f + .016f * h, .5f, .5f, 1f, 1f, 0x9A9A9A, 0x5A5A5A);
		// dark inner volume hides the gaps between branches
		int bands = lod == 0 ? 5 : 4;
		float in = lod == 0 ? .6f : .5f;
		for (int i = 0; i < bands; i++) {
			float y0 = b + (h - b) * i / bands, y1 = b + (h - b) * (i + 1) / bands;
			ring(m, lod == 0 ? 10 : 7, y0, y1, radius(s, y0 + .01f) * in * w, i == bands - 1 ? .01f : radius(s, y1) * in * w, .5f, 0, 1, .5f, 0x3C3C3C, 0x505050);
		}
		float spacing = (s == Size.TABLETOP ? .06f : s == Size.SMALL ? .1f : s == Size.MEDIUM ? .125f : s == Size.LARGE ? .17f : .235f) * (lod == 0 ? 1 : lod == 1 ? 1.3f : 2f) / v.density;
		int whorl = 0;
		for (float y = b + spacing * .3f; y < h - spacing * .4f; y += spacing, whorl++) {
			float r = radius(s, y) * w;
			float cw = Math.max(spacing * 2.1f, r * .5f) * (lod == 2 ? 1.45f : lod == 1 ? 1.2f : 1);
			int n = Math.max(5, Math.round((float) (2 * Math.PI * r / (cw * .62f))));
			n = Math.min(n, lod == 0 ? 15 : lod == 1 ? 13 : 9);
			for (int i = 0; i < n; i++) {
				float a = (float) (2 * Math.PI * (i + (whorl % 2) * .5f + (rnd.nextFloat() - .5f) * .5f) / n);
				float len = r * (.92f + .2f * rnd.nextFloat()), droop = (v == Variety.NORWAY_SPRUCE ? .34f : .16f) + .12f * rnd.nextFloat();
				float rise = v == Variety.BALSAM_FIR || v == Variety.FRASER_FIR ? .3f : .16f;
				float t = (y - b) / (h - b);
				branch(m, a, y, len, cw * (.85f + .3f * rnd.nextFloat()), rise + .5f * t * t - droop, rnd, lod);
			}
		}
		// leader shoot
		for (int k = 0; k < 3; k++) {
			float a = k * 1.047f, sx = (float) Math.sin(a) * spacing * .55f, sz = (float) Math.cos(a) * spacing * .55f, y0 = h - spacing * 2.2f, y1 = h + spacing * .35f;
			card(m, -sx, y0, -sz, sx, y0, sz, sx * .5f, y1, sz * .5f, -sx * .5f, y1, -sz * .5f, 0, 1, 0, 0xB8B8B8, 0xFFFFFF, false);
		}
		return m;
	}

	private static void branch(MeshData m, float a, float y, float len, float cw, float slope, Random rnd, int lod) {
		float s = (float) Math.sin(a), c = (float) Math.cos(a), in = len * .28f;
		float x0 = s * in, z0 = c * in, y0 = y, x1 = s * len, z1 = c * len, y1 = y + slope * (len - in);
		for (int k = 0; k < (lod == 0 ? 2 : 1); k++) {
			float roll = (k == 0 ? (rnd.nextFloat() - .5f) * (lod == 0 ? .7f : 1.9f) : 1.25f + (rnd.nextFloat() - .5f) * .5f);
			float cr = (float) Math.cos(roll) * cw * .5f, sr = (float) Math.sin(roll) * cw * .5f;
			float px = c * cr, pz = -s * cr, g = .82f + .18f * rnd.nextFloat();
			int tip = (int) (255 * g) * 0x010101, root = (int) (108 * g) * 0x010101;
			// normal: mostly outward and up, so the tree shades like one soft volume
			card(m, x0 - px, y0 - sr, z0 - pz, x0 + px, y0 + sr, z0 + pz, x1 + px, y1 + sr, z1 + pz, x1 - px, y1 - sr, z1 - pz, s * .62f, .75f, c * .62f, root, tip, rnd.nextBoolean());
		}
	}

	private static void card(MeshData m, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
			float nx, float ny, float nz, int root, int tip, boolean flip) {
		float u0 = flip ? .498f : .002f, u1 = flip ? .002f : .498f;
		int i = m.vertex(ax, ay, az, u0, .998f, 0, 0, 1);
		m.vertex(bx, by, bz, u1, .998f, 0, 0, 1);
		m.vertex(cx, cy, cz, u1, .002f, 0, 0, 1);
		m.vertex(dx, dy, dz, u0, .002f, 0, 0, 1);
		for (int k = 0; k < 4; k++) {
			m.nrm[(i + k) * 3] = nx;
			m.nrm[(i + k) * 3 + 1] = ny;
			m.nrm[(i + k) * 3 + 2] = nz;
			m.tint[i + k] = k < 2 ? root : tip;
		}
		m.normalize(i, i + 4);
		m.quad(i, i + 1, i + 2, i + 3);
	}

	/** Open cone segment. */
	static void ring(MeshData m, int n, float y0, float y1, float r0, float r1, float u0, float v0, float u1, float v1, int t0, int t1) {
		int f = m.verts;
		for (int i = 0; i <= n; i++) {
			float a = (float) (2 * Math.PI * i / n), s = (float) Math.sin(a), c = (float) Math.cos(a), u = u0 + (u1 - u0) * i / n;
			int p = m.vertex(s * r0, y0, c * r0, u, v1, 0, 0, 1), q = m.vertex(s * r1, y1, c * r1, u, v0, 0, 0, 1);
			for (int k : new int[]{p, q}) {
				m.nrm[k * 3] = s;
				m.nrm[k * 3 + 1] = .3f;
				m.nrm[k * 3 + 2] = c;
			}
			m.tint[p] = t0;
			m.tint[q] = t1;
		}
		m.normalize(f, m.verts);
		for (int i = 0; i < n; i++) m.quad(f + i * 2, f + i * 2 + 2, f + i * 2 + 3, f + i * 2 + 1);
	}

	/** Point k of n on a spiral around the foliage: used by string lights, garlands and ribbons. Writes x, y, z, yaw. */
	public static void spiral(Size s, float width, float turns, float phase, float f, float out, float[] o) {
		float b = base(s) + .1f, y = b + (s.height * .95f - b) * f, a = (float) (2 * Math.PI * (turns * (1 - (1 - f) * (1 - f)) + phase));
		float r = radius(s, y) * width * out;
		o[0] = (float) Math.sin(a) * r;
		o[1] = y;
		o[2] = (float) Math.cos(a) * r;
		o[3] = a;
	}
}
