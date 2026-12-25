package com.zmftech.realitycraft.core;

import java.util.Random;

/**
 * Builds an anatomically proportioned human in Minecraft model space: 16 units per block, y points down, feet at
 * y = 24 and the face looks towards -z. Meshes are built once per avatar and level of detail and then only posed.
 */
public final class HumanMesh {
	public static final int BODY = 0, HEAD = 1, R_ARM = 2, R_FORE = 3, L_ARM = 4, L_FORE = 5, R_LEG = 6, R_SHIN = 7, L_LEG = 8, L_SHIN = 9, HAIR_TAIL = 10, BONES = 11;
	/** Joint positions in the rest pose. */
	public static final float[][] JOINT = {
			{0, 7, 0}, {0, -2.1f, 0.35f}, {-3.55f, -0.85f, 0.25f}, {-4.25f, 4.6f, 0.35f}, {3.55f, -0.85f, 0.25f}, {4.25f, 4.6f, 0.35f},
			{-1.6f, 8.6f, 0}, {-1.75f, 15.9f, -0.1f}, {1.6f, 8.6f, 0}, {1.75f, 15.9f, -0.1f}, {0, -4.4f, 2.2f}};
	public static final int[] PARENT = {-1, BODY, BODY, R_ARM, BODY, L_ARM, -1, R_LEG, -1, L_LEG, HEAD};

	public final MeshData mesh = new MeshData();
	/** Quad ranges that are drawn only sometimes. */
	public int hairFirst, hairEnd, hatFirst, hatEnd, blinkFirst, blinkEnd;

	private final AvatarSpec spec;
	private final int seg;
	private final float headW, headL, jaw, bodyW, belly, limb;
	static final float HEAD_TOP = -7.5f, HEAD_H = 4.95f;

	/** @param lod 0 = close, 1 = medium, 2 = far */
	public HumanMesh(AvatarSpec spec, int lod) {
		this.spec = spec;
		this.seg = lod == 0 ? 32 : lod == 1 ? 18 : 10;
		headW = spec.face == AvatarSpec.Face.ROUND ? 1.06f : spec.face == AvatarSpec.Face.LONG ? 0.95f : 1f;
		headL = spec.face == AvatarSpec.Face.LONG ? 1.05f : spec.face == AvatarSpec.Face.ROUND ? 0.97f : 1f;
		jaw = spec.face == AvatarSpec.Face.SQUARE ? 1.16f : spec.face == AvatarSpec.Face.ROUND ? 1.08f : 1f;
		bodyW = spec.body == AvatarSpec.Body.SLIM ? 0.91f : spec.body == AvatarSpec.Body.BROAD ? 1.1f : spec.body == AvatarSpec.Body.SOFT ? 1.05f : 1f;
		belly = spec.body == AvatarSpec.Body.SOFT ? 0.55f : 0;
		limb = spec.body == AvatarSpec.Body.SLIM ? 0.9f : spec.body == AvatarSpec.Body.BROAD ? 1.1f : 1f;
		torso(lod);
		for (int s = -1; s <= 1; s += 2) {
			arm(s, lod);
			leg(s, lod);
			shoe(s, lod);
		}
		neck();
		head(lod);
		if (lod < 2) for (int s = -1; s <= 1; s += 2) ear(s);
		if (spec.neck == AvatarSpec.Neck.RED_SCARF || spec.neck == AvatarSpec.Neck.WINTER_SCARF || spec.neck == AvatarSpec.Neck.LONG_RED_SCARF) scarf(lod);
		if (spec.topStyle == AvatarSpec.Top.LEATHER_JACKET) collar(lod);
		if (spec.topStyle == AvatarSpec.Top.HOODIE) hood(lod);
		hairFirst = mesh.quadCount;
		hair(lod);
		hairEnd = mesh.quadCount;
		hatFirst = mesh.quadCount;
		hat(lod);
		hatEnd = mesh.quadCount;
		blinkFirst = mesh.quadCount;
		if (lod == 0) for (int s = -1; s <= 1; s += 2) eyelid(s);
		blinkEnd = mesh.quadCount;
	}

	// ---- texture atlas regions (fractions of the avatar texture), shared with AvatarBaker ----
	static final float[] UV_HEAD = {0, 0, .5f, .5f}, UV_TORSO = {.5f, 0, 1, .375f}, UV_ARM = {.5f, .375f, 1, .625f}, UV_LEG = {0, .5f, .5f, 1},
			UV_SHOE = {.5f, .625f, .75f, .8125f}, UV_HAIR = {.5f, .8125f, 1, 1}, UV_HAT = {.75f, .625f, 1, .8125f};

	private static float mix(float a, float b, float t) {
		return a + (b - a) * t;
	}

	static float smooth(float a, float b, float x) {
		float t = Math.max(0, Math.min(1, (x - a) / (b - a)));
		return t * t * (3 - 2 * t);
	}

	private static float bump(float d, float s) {
		return (float) Math.exp(-d * d / (2 * s * s));
	}

	/** Interpolates a table whose first column is the key. */
	static float table(float[][] t, float k, int col) {
		if (k <= t[0][0]) return t[0][col];
		for (int i = 1; i < t.length; i++) {
			if (k <= t[i][0]) {
				float f = (k - t[i - 1][0]) / (t[i][0] - t[i - 1][0]);
				f = f * f * (3 - 2 * f) * 0.5f + f * 0.5f;
				return mix(t[i - 1][col], t[i][col], f);
			}
		}
		return t[t.length - 1][col];
	}

	private interface Ring {
		/** Writes x, y, z into out for ring parameter t (0..1) and angle a (0 = front, positive towards +x). */
		void at(float t, float a, float[] out);
	}

	private interface Skin {
		/** Writes bone0, bone1 and the weight of bone0. */
		void at(float x, float y, float[] out);
	}

	/** Lofts a closed tube. u wraps around with the front in the middle; v runs along the tube. */
	private void loft(Ring f, Skin s, int rings, int around, float[] uv) {
		int v0 = mesh.verts, q0 = mesh.quadCount;
		float[] p = new float[3], b = new float[3];
		for (int r = 0; r <= rings; r++) {
			float t = r / (float) rings;
			for (int i = 0; i <= around; i++) {
				float k = i / (float) around, a = (k - 0.5f) * 2 * (float) Math.PI;
				f.at(t, a, p);
				s.at(p[0], p[1], b);
				mesh.vertex(p[0], p[1], p[2], mix(uv[0], uv[2], 0.004f + k * 0.992f), mix(uv[1], uv[3], 0.004f + t * 0.992f), (int) b[0], (int) b[1], b[2]);
			}
		}
		int st = around + 1;
		for (int r = 0; r < rings; r++) {
			for (int i = 0; i < around; i++) {
				int a = v0 + r * st + i;
				mesh.quad(a, a + st, a + st + 1, a + 1);
			}
		}
		mesh.smoothNormals(v0, mesh.verts, q0);
		for (int r = 0; r <= rings; r++) mesh.weldPair(v0 + r * st, v0 + r * st + around);
	}

	private static Skin fixed(int bone) {
		return (x, y, o) -> {
			o[0] = bone;
			o[1] = bone;
			o[2] = 1;
		};
	}

	// y, half width, front depth, back depth, z centre
	private static final float[][] TORSO = {
			{-2.35f, .98f, .85f, .95f, .5f}, {-1.85f, 1.5f, 1.05f, 1.2f, .42f}, {-1.4f, 2.6f, 1.25f, 1.4f, .3f}, {-.75f, 3.3f, 1.5f, 1.6f, .22f}, {1f, 3.35f, 1.85f, 1.75f, .12f},
			{2.6f, 3.1f, 1.95f, 1.65f, .05f}, {4.6f, 2.72f, 1.65f, 1.45f, .0f}, {6.2f, 2.68f, 1.6f, 1.45f, 0f}, {7.8f, 3.0f, 1.8f, 1.95f, 0f}, {9.4f, 3.28f, 1.86f, 2.1f, 0f}, {10.1f, 3.24f, 1.8f, 2.05f, 0f}};

	private void torso(int lod) {
		boolean puffy = spec.topStyle == AvatarSpec.Top.WINTER_JACKET;
		boolean loose = puffy || spec.topStyle == AvatarSpec.Top.HOODIE || spec.topStyle == AvatarSpec.Top.SWEATER || spec.topStyle == AvatarSpec.Top.CHRISTMAS_SWEATER;
		boolean leather = spec.topStyle == AvatarSpec.Top.LEATHER_JACKET, bare = spec.topStyle == AvatarSpec.Top.BARE;
		float grow = puffy ? 0.38f : leather ? .3f : loose ? 0.2f : bare ? 0f : 0.08f;
		loft((t, a, o) -> {
			float y = mix(-2.35f, 10.1f, t);
			float w = table(TORSO, y, 1) * bodyW, fd = table(TORSO, y, 2), bd = table(TORSO, y, 3);
			float g = grow * smooth(-2.1f, -.6f, y) + (bare ? .36f * smooth(8.1f, 8.3f, y) : 0);
			if (puffy) g += 0.16f * Math.abs((float) Math.sin(y * 1.9f)) * smooth(-.5f, .8f, y);
			if (loose) g += 0.16f * bump(y - 9.0f, .45f) - 0.1f * smooth(9.3f, 10.1f, y);
			float bl = belly * bump(y - 5.6f, 2f);
			float s = (float) Math.sin(a), c = (float) Math.cos(a);
			float ex = 0.86f;
			float sx = Math.signum(s) * (float) Math.pow(Math.abs(s), ex), cz = Math.signum(c) * (float) Math.pow(Math.abs(c), ex);
			o[0] = sx * (w + g + bl * .5f);
			o[1] = y;
			o[2] = table(TORSO, y, 4) - cz * ((c > 0 ? fd + bl : bd) + g);
			// chest, shoulder blades and the hollow of the spine
			if (c > 0) o[2] -= 0.2f * bump(y - 1.5f, 1.2f) * bump(Math.abs(o[0]) - 1.45f, .9f);
			else o[2] -= 0.16f * bump(o[0], .5f) * smooth(-1f, 1f, y);
		}, (x, y, o) -> {
			// hem follows the thighs a little
			float k = smooth(8.4f, 10.4f, y) * 0.45f;
			o[0] = BODY;
			o[1] = x < 0 ? R_LEG : L_LEG;
			o[2] = 1 - k * smooth(0f, 1.2f, Math.abs(x));
		}, lod == 0 ? 26 : lod == 1 ? 14 : 7, seg, UV_TORSO);
	}

	// distance along the arm (0 = shoulder top, 12 = finger tips), x offset, z, radius x, radius z
	private static final float[][] ARM = {
			{0f, .35f, .25f, .25f, .3f}, {.35f, .16f, .25f, .66f, .85f}, {1f, .06f, .25f, .92f, 1.08f}, {2.2f, -.12f, .27f, .98f, 1.12f}, {4.2f, -.5f, .32f, .92f, 1.02f}, {5.7f, -.68f, .36f, .8f, .86f},
			{6.8f, -.76f, .3f, .86f, .9f}, {8.4f, -.86f, .12f, .7f, .72f}, {9.7f, -.92f, -.02f, .5f, .54f}, {10.1f, -.93f, -.05f, .47f, .6f}};

	private void arm(int side, int lod) {
		float jx = side * 3.5f * (0.55f + 0.45f * bodyW), jy = -1.2f;
		int up = side < 0 ? R_ARM : L_ARM, lo = side < 0 ? R_FORE : L_FORE;
		boolean noSleeve = spec.topStyle == AvatarSpec.Top.BARE, bareLook = noSleeve || spec.topStyle == AvatarSpec.Top.TSHIRT;
		boolean puffy = spec.topStyle == AvatarSpec.Top.WINTER_JACKET;
		float cloth = puffy ? 0.32f : bareLook ? 0f : spec.topStyle == AvatarSpec.Top.LEATHER_JACKET ? .25f : 0.14f;
		Skin sk = (x, y, o) -> {
			o[0] = up;
			o[1] = lo;
			o[2] = 1 - smooth(4.2f, 5.9f, y);
		};
		float len = 10.1f;
		loft((t, a, o) -> {
			float d = t * len;
			float g = cloth * smooth(0.2f, 1f, d) + (bareLook && !noSleeve ? 0.16f * (1 - smooth(4.0f, 4.15f, d)) * smooth(.3f, 1.2f, d) : 0);
			if (!bareLook) g += (puffy ? .12f : .1f) * bump(d - 9.2f, .3f) - g * smooth(9.55f, 9.85f, d);
			if (puffy) g += 0.12f * Math.abs((float) Math.sin(d * 2.1f)) * (1 - smooth(8.8f, 9.4f, d));
			float s = (float) Math.sin(a), c = (float) Math.cos(a);
			o[0] = jx - side * table(ARM, d, 1) * 1f + s * (table(ARM, d, 3) * limb + g);
			o[1] = jy + d * 0.985f + (d < .4f ? .0f : 0);
			o[2] = table(ARM, d, 2) - c * (table(ARM, d, 4) * limb + g);
		}, sk, lod == 0 ? 22 : lod == 1 ? 11 : 6, Math.max(8, seg * 5 / 8), new float[]{UV_ARM[0], UV_ARM[1], UV_ARM[2], mix(UV_ARM[1], UV_ARM[3], .8f)});
		hand(jx + side * .93f, jy + 9.85f, -.05f, side, lod, lo);
	}

	private void hand(float x, float y, float z, int side, int lod, int bone) {
		float[] uvPalm = {UV_ARM[0], mix(UV_ARM[1], UV_ARM[3], .8f), mix(UV_ARM[0], UV_ARM[2], .5f), UV_ARM[3]};
		float[] uvF = {mix(UV_ARM[0], UV_ARM[2], .52f), uvPalm[1], mix(UV_ARM[0], UV_ARM[2], .98f), UV_ARM[3]};
		float g = spec.gloves ? 0.07f : 0;
		// palm: thin in x (palm faces the thigh), wide in z
		loft((t, a, o) -> {
			float w = mix(.52f, .74f, smooth(0, .55f, t)) * (1 - .15f * smooth(.8f, 1f, t)) + g, th = mix(.4f, .28f, t) + g;
			float s = (float) Math.sin(a), c = (float) Math.cos(a);
			float end = t > .93f ? (1 - t) / .07f : 1;
			o[0] = x + side * .03f * t + s * th * end;
			o[1] = y + t * 1.45f;
			o[2] = z - .02f - c * w * end;
		}, fixed(bone), lod == 0 ? 8 : 4, lod == 2 ? 6 : 10, uvPalm);
		if (lod == 2) {
			finger(x, y + 1.3f, z, 0, 1.2f, .5f, side, bone, uvF, 3);
			return;
		}
		float[][] fg = {{-.5f, 1.12f, .185f}, {-.17f, 1.27f, .195f}, {.16f, 1.2f, .185f}, {.46f, .95f, .165f}};
		for (float[] f : fg) finger(x + side * .02f, y + 1.32f, z + f[0], side * -.1f, f[1], f[2] + g * .6f, side, bone, uvF, lod == 0 ? 6 : 3);
		// thumb points forward and inward
		int n = lod == 0 ? 6 : 3;
		loft((t, a, o) -> {
			float r = (.24f - .06f * t + g * .6f) * (t > .85f ? (float) Math.sqrt(Math.max(0, 1 - Math.pow((t - .85) / .15, 2))) : 1);
			float s = (float) Math.sin(a), c = (float) Math.cos(a);
			o[0] = x - side * (.12f + .2f * t) + s * r;
			o[1] = y + .3f + t * 1.15f;
			o[2] = z - .5f - .38f * (float) Math.sin(t * 1.7f) - c * r;
		}, fixed(bone), n, 6, uvF);
	}

	private void finger(float x, float y, float z, float lean, float len, float r0, int side, int bone, float[] uv, int rings) {
		loft((t, a, o) -> {
			float r = r0 * (1 - .22f * t) * (t > .86f ? (float) Math.sqrt(Math.max(0, 1 - Math.pow((t - .86) / .14, 2))) : 1);
			float curl = t * t * .42f;
			o[0] = x + lean * t - side * curl + (float) Math.sin(a) * r;
			o[1] = y + t * len * (1 - .08f * t);
			o[2] = z - (float) Math.cos(a) * r;
		}, fixed(bone), rings, 6, uv);
	}

	// y, x centre, z centre, half width, front depth, back depth
	private static final float[][] LEG = {
			{8.3f, 1.42f, 0f, 1.5f, 1.45f, 1.7f}, {9.6f, 1.52f, 0f, 1.58f, 1.5f, 1.75f}, {11.5f, 1.62f, -.05f, 1.42f, 1.42f, 1.45f}, {14.2f, 1.7f, -.1f, 1.1f, 1.15f, 1.12f}, {15.9f, 1.73f, -.1f, 1.0f, 1.08f, .98f},
			{17.6f, 1.76f, .05f, 1.0f, .92f, 1.22f}, {19.4f, 1.78f, .1f, .84f, .8f, 1.0f}, {21.4f, 1.8f, .15f, .64f, .64f, .7f}, {22.6f, 1.8f, .15f, .62f, .66f, .74f}};

	private void leg(int side, int lod) {
		int up = side < 0 ? R_LEG : L_LEG, lo = side < 0 ? R_SHIN : L_SHIN;
		boolean shorts = spec.bottomStyle == AvatarSpec.Bottom.SHORTS || spec.bottomStyle == AvatarSpec.Bottom.SWIM_SHORTS;
		boolean wide = spec.bottomStyle == AvatarSpec.Bottom.CARGO || spec.bottomStyle == AvatarSpec.Bottom.PAJAMAS;
		loft((t, a, o) -> {
			float y = mix(8.3f, 22.6f, t);
			float g = shorts ? .3f * (1 - smooth(14.6f, 14.75f, y)) : mix(.0f, wide ? .4f : .24f, smooth(9.5f, 20f, y));
			if (!shorts) g += .07f * (float) Math.sin(y * 3.1f) * smooth(19f, 21f, y) + .04f * (float) Math.sin(y * 5f) * bump(y - 15.9f, .8f);
			float s = (float) Math.sin(a), c = (float) Math.cos(a);
			o[0] = side * table(LEG, y, 1) + s * (table(LEG, y, 3) * limb + g);
			if (o[0] * side < .02f) o[0] = side * .02f;
			o[1] = y;
			o[2] = table(LEG, y, 2) - c * ((c > 0 ? table(LEG, y, 4) : table(LEG, y, 5)) * limb + g);
		}, (x, y, o) -> {
			o[0] = up;
			o[1] = lo;
			o[2] = 1 - smooth(14.9f, 16.9f, y);
		}, lod == 0 ? 22 : lod == 1 ? 12 : 6, Math.max(8, seg * 5 / 8), UV_LEG);
	}

	private void shoe(int side, int lod) {
		int bone = side < 0 ? R_SHIN : L_SHIN;
		boolean boot = spec.shoeStyle == AvatarSpec.Shoes.WINTER_BOOTS, bare = spec.shoeStyle == AvatarSpec.Shoes.BAREFOOT;
		float g = boot ? .2f : bare ? -.12f : .06f;
		float cx = side * 1.86f;
		// lofted from heel to toe
		int v0 = mesh.verts, q0 = mesh.quadCount, rings = lod == 0 ? 14 : lod == 1 ? 8 : 5, around = lod == 2 ? 8 : 14;
		for (int r = 0; r <= rings; r++) {
			float t = r / (float) rings;
			float z = mix(1.35f + g, -3.0f - g, t);
			float w = (mix(.72f, 1.02f, smooth(.25f, .72f, t)) + g) * (float) Math.sqrt(Math.max(0.0004, 1 - Math.pow(Math.max(0, (t - .72) / .28), 2.4))) * (float) Math.sqrt(Math.max(.0004, 1 - Math.pow(Math.max(0, (.14 - t) / .14), 2)));
			float top = mix(22.15f, 23.25f, smooth(.36f, .95f, t)) - g * .5f;
			if (r == 0 || r == rings) w = .02f;
			for (int i = 0; i <= around; i++) {
				float k = i / (float) around, a = k * 2 * (float) Math.PI;
				float s = (float) Math.sin(a), c = (float) Math.cos(a);
				float hh = (24f - top) / 2, y = 24f - hh - Math.signum(c) * (float) Math.pow(Math.abs(c), .6) * hh;
				if (r == 0 || r == rings) y = 24f - hh * .8f - c * .02f;
				mesh.vertex(cx + side * -.12f * t * t + s * w, y, z, mix(UV_SHOE[0], UV_SHOE[2], .01f + .98f * k), mix(UV_SHOE[1], UV_SHOE[3], .01f + .98f * t), bone, bone, 1);
			}
		}
		int st = around + 1;
		for (int r = 0; r < rings; r++) for (int i = 0; i < around; i++) {
			int a = v0 + r * st + i;
			mesh.quad(a, a + 1, a + st + 1, a + st);
		}
		mesh.smoothNormals(v0, mesh.verts, q0);
		if (!bare) {
			float top = boot ? 19.4f : 21.7f;
			loft((t, a, o) -> {
				float y = mix(top, 22.9f, t), rr = boot ? 1.02f + .1f * bump(t - .03f, .06f) : .84f;
				o[0] = side * 1.8f + (float) Math.sin(a) * rr;
				o[1] = y;
				o[2] = .16f - (float) Math.cos(a) * rr * 1.08f;
			}, fixed(bone), lod == 2 ? 2 : 5, Math.max(8, seg / 2), new float[]{UV_SHOE[0], UV_SHOE[1], UV_SHOE[2], mix(UV_SHOE[1], UV_SHOE[3], .32f)});
		}
	}

	private void neck() {
		loft((t, a, o) -> {
			float y = mix(-3.7f, -1.5f, t), r = mix(.9f, .98f, t) + .45f * smooth(.65f, 1f, t);
			o[0] = (float) Math.sin(a) * r * (spec.body == AvatarSpec.Body.BROAD ? 1.1f : 1f);
			o[1] = y;
			o[2] = mix(.5f, .42f, t) - (float) Math.cos(a) * r * .98f;
		}, (x, y, o) -> {
			o[0] = HEAD;
			o[1] = BODY;
			o[2] = 1 - smooth(-3.4f, -1.9f, y);
		}, 6, Math.max(10, seg * 5 / 8), new float[]{0, .452f, .5f, .497f});
	}

	// t (0 = crown, 1 = under the chin), half width, front depth, back depth
	private static final float[][] HEAD_T = {
			{0f, .05f, .05f, .05f}, {.03f, .62f, .66f, .72f}, {.09f, 1.1f, 1.2f, 1.36f}, {.18f, 1.5f, 1.66f, 1.95f}, {.3f, 1.76f, 1.94f, 2.3f}, {.42f, 1.84f, 2.02f, 2.36f}, {.54f, 1.8f, 1.95f, 2.2f},
			{.66f, 1.62f, 1.9f, 1.82f}, {.77f, 1.36f, 1.84f, 1.35f}, {.87f, 1.03f, 1.72f, .95f}, {.94f, .74f, 1.55f, .75f}, {.98f, .48f, 1.25f, .6f}, {1f, .3f, .85f, .5f}};

	/** Surface point of the bare head; also used to place hair, ears and eyelids. */
	void headPoint(float t, float a, float[] o) {
		float jw = mix(1f, jaw, smooth(.6f, .85f, t));
		float w = table(HEAD_T, t, 1) * headW * jw, f = table(HEAD_T, t, 2), b = table(HEAD_T, t, 3);
		float s = (float) Math.sin(a), c = (float) Math.cos(a);
		float x = s * w, z = c > 0 ? -c * f : -c * b;
		float y = HEAD_TOP + t * HEAD_H * headL;
		if (c > 0) {
			float ax = Math.abs(x);
			z += .30f * bump(ax - .8f, .34f) * bump(t - .50f, .045f);              // eye sockets
			z -= .12f * bump(ax - .78f, .24f) * bump(t - .505f, .028f);            // eyeball under the lids
			z -= .14f * bump(ax - .7f, .6f) * bump(t - .425f, .03f);               // brow ridge
			z += .10f * bump(x, .22f) * bump(t - .47f, .03f);                      // bridge of the nose
			float n = smooth(.45f, .635f, t) * (1 - smooth(.645f, .69f, t));
			z -= (.17f + .58f * n) * bump(x, .125f + .075f * smooth(.55f, .65f, t)) * smooth(.44f, .5f, t) * (1 - smooth(.655f, .7f, t));
			z -= .15f * bump(ax - .24f, .085f) * bump(t - .645f, .02f);             // nostril wings
			z -= .10f * bump(ax - 1.12f, .34f) * bump(t - .6f, .06f);              // cheekbones
			z -= .15f * bump(x, .34f) * bump(t - .75f, .02f);                    // upper lip
			z -= .17f * bump(x, .3f) * bump(t - .797f, .021f);                      // lower lip
			z += .08f * bump(x, .45f) * bump(t - .772f, .007f);                    // mouth line
			z += .06f * bump(x, .32f) * bump(t - .84f, .024f);                      // below the lip
			z -= .15f * bump(x, .42f) * bump(t - .915f, .05f);                      // chin
		}
		o[0] = x;
		o[1] = y;
		o[2] = z + .3f;
	}

	private void head(int lod) {
		// rings are denser over the face
		int rings = lod == 0 ? 50 : lod == 1 ? 24 : 10, around = lod == 0 ? 44 : lod == 1 ? 24 : 12;
		int v0 = mesh.verts, q0 = mesh.quadCount;
		float[] p = new float[3];
		for (int r = 0; r <= rings; r++) {
			float t = r / (float) rings;
			for (int i = 0; i <= around; i++) {
				float k = i / (float) around, q = (k - .5f) * 2;
				float a = (float) Math.PI * (q * .62f + q * q * q * .38f); // more columns at the front
				headPoint(t, a, p);
				mesh.vertex(p[0], p[1], p[2], (.004f + .992f * headU(a)) * .5f, (.004f + .894f * t) * .5f, HEAD, HEAD, 1);
			}
		}
		int st = around + 1;
		for (int r = 0; r < rings; r++) for (int i = 0; i < around; i++) {
			int a = v0 + r * st + i;
			mesh.quad(a, a + st, a + st + 1, a + 1);
		}
		mesh.smoothNormals(v0, mesh.verts, q0);
		for (int r = 0; r <= rings; r++) mesh.weldPair(v0 + r * st, v0 + r * st + around);
	}

	/** Texture u (0..1) for a head angle: the face gets most of the texture width. */
	static float headU(float a) {
		float q = a / (float) Math.PI;
		return .5f + .5f * Math.signum(q) * (1 - (float) Math.pow(1 - Math.abs(q), 1.7));
	}

	/** Inverse of {@link #headU}. */
	static float headA(float u) {
		float q = (u - .5f) * 2;
		return (float) Math.PI * Math.signum(q) * (1 - (float) Math.pow(1 - Math.abs(q), 1 / 1.7));
	}

	private void ear(int side) {
		float[] p = new float[3];
		headPoint(.55f, side * 1.62f, p);
		float ex = p[0], ey = p[1], ez = p[2];
		int v0 = mesh.verts, q0 = mesh.quadCount, n = 8, m = 8;
		for (int r = 0; r <= n; r++) for (int i = 0; i <= m; i++) {
			float th = (float) Math.PI * r / n, ph = 2 * (float) Math.PI * i / m;
			float yy = -(float) Math.cos(th), rr = (float) Math.sin(th);
			float dy = yy * .62f, dz = rr * (float) Math.cos(ph) * (.36f - .1f * yy), dx = rr * (float) Math.sin(ph) * .15f;
			mesh.vertex(ex + side * (.1f + .16f * (dz > 0 ? dz : 0)) + dx, ey + dy, ez + .1f + dz + dy * -.12f, (.17f + .05f * i / m) * .5f, (.6f + .06f * r / n) * .5f, HEAD, HEAD, 1);
		}
		for (int r = 0; r < n; r++) for (int i = 0; i < m; i++) {
			int a = v0 + r * (m + 1) + i;
			mesh.quad(a, a + m + 1, a + m + 2, a + 1);
		}
		mesh.smoothNormals(v0, mesh.verts, q0);
	}

	private void eyelid(int side) {
		int v0 = mesh.verts, q0 = mesh.quadCount;
		float[] p = new float[3];
		for (int r = 0; r <= 4; r++) for (int i = 0; i <= 8; i++) {
			float t = .478f + .052f * r / 4, a = side * .44f + (i / 8f - .5f) * .42f;
			headPoint(t, a, p);
			// uv: the eyelid strip painted at the bottom of the head region
			mesh.vertex(p[0], p[1], p[2] - .045f, (.02f + .1f * i / 8) * .5f, (.905f + 0f + .0f * r) * .5f + (.03f * r / 4) * .0f, HEAD, HEAD, 1);
		}
		for (int r = 0; r < 4; r++) for (int i = 0; i < 8; i++) {
			int a = v0 + r * 9 + i;
			mesh.quad(a, a + 9, a + 10, a + 1);
		}
		mesh.smoothNormals(v0, mesh.verts, q0);
	}

	// ---- hair: a scalp cap plus combed ribbons ("hair cards") ----

	private float hairline(float a) {
		float q = Math.abs(a) / (float) Math.PI;
		// forehead, temple, sideburn, nape
		return q < .22f ? mix(.235f, .27f, q / .22f) : q < .36f ? mix(.27f, .43f, (q - .22f) / .14f) : q < .47f ? mix(.43f, .56f, (q - .36f) / .11f) : q < .56f ? mix(.56f, .5f, (q - .47f) / .09f) : mix(.5f, .75f, smooth(.56f, .75f, q));
	}

	private void hair(int lod) {
		AvatarSpec.Hair h = spec.hairStyle;
		if (h == AvatarSpec.Hair.BALD) return;
		float cap = h == AvatarSpec.Hair.BUZZ ? .05f : h == AvatarSpec.Hair.TOUSLED ? .26f : h == AvatarSpec.Hair.CURLY ? .34f : .16f;
		int rings = lod == 0 ? 12 : 7, around = lod == 0 ? 32 : lod == 1 ? 20 : 12, v0 = mesh.verts, q0 = mesh.quadCount;
		float[] p = new float[3];
		for (int r = 0; r <= rings; r++) for (int i = 0; i <= around; i++) {
			float k = i / (float) around, a = (k - .5f) * 2 * (float) Math.PI, edge = hairline(a), t = edge * r / rings;
			headPoint(t, a, p);
			float g = cap * (1 - smooth(.8f, 1f, r / (float) rings));
			if (h == AvatarSpec.Hair.CURLY) g += .07f * (float) (Math.sin(a * 9 + r * 2.1) * Math.cos(r * 1.7 + a * 4));
			push(p, g + .02f);
			mesh.vertex(p[0], p[1], p[2], mix(UV_HAIR[0], UV_HAIR[2], .01f + .23f * ((k * 6) % 1f)), mix(UV_HAIR[1], UV_HAIR[3], .05f + .5f * r / rings), HEAD, HEAD, 1);
		}
		for (int r = 0; r < rings; r++) for (int i = 0; i < around; i++) {
			int a = v0 + r * (around + 1) + i;
			mesh.quad(a, a + around + 1, a + around + 2, a + 1);
		}
		mesh.smoothNormals(v0, mesh.verts, q0);
		if (h == AvatarSpec.Hair.BUZZ) return;
		int count = lod == 0 ? 190 : lod == 1 ? 80 : 30;
		if (h == AvatarSpec.Hair.CURLY || h == AvatarSpec.Hair.TOUSLED) count = count * 3 / 2;
		Random rnd = new Random(1337);
		boolean tied = h == AvatarSpec.Hair.PONYTAIL || h == AvatarSpec.Hair.BRAID;
		for (int i = 0; i < count; i++) {
			// even spread over the scalp from crown to hairline
			float a = (float) (i * 2.39996323 % (2 * Math.PI) - Math.PI) + (rnd.nextFloat() - .5f) * .2f;
			float s = (float) Math.sqrt((i + .5f) / count);
			float t = hairline(a) * s * .97f;
			if (spec.hat != AvatarSpec.Hat.NONE) {
				// hair under a hat only shows below its rim
				if (hairline(a) < .3f) continue;
				t = Math.max(t, .31f);
			}
			strand(h, a, t, s, rnd, lod, tied);
		}
		if (tied) tail(h, lod);
	}

	/** Pushes a head-space point outwards from the skull centre. */
	private static void push(float[] p, float g) {
		float x = p[0], y = p[1] + 5.4f, z = p[2] - .4f, l = (float) Math.sqrt(x * x + y * y + z * z) + 1e-5f;
		p[0] += x / l * g;
		p[1] += y / l * g;
		p[2] += z / l * g;
	}

	private void strand(AvatarSpec.Hair h, float a, float t, float s, Random rnd, int lod, boolean tied) {
		float[] p = new float[3];
		headPoint(t, a, p);
		push(p, .1f);
		float front = (float) Math.cos(a), sideX = (float) Math.sin(a);
		// combing direction in head space
		float dx, dy, dz, len, wave = 0, lift, wide = lod == 0 ? .3f : lod == 1 ? .46f : .8f;
		float r1 = rnd.nextFloat() - .5f, r2 = rnd.nextFloat() - .5f, r3 = rnd.nextFloat();
		switch (h) {
		case SIDE_PART -> {
			float part = p[0] - .75f;
			dx = part < 0 ? -1f : .9f;
			dy = .35f + s * .6f;
			dz = front > 0 ? -.25f : .7f;
			len = 1.5f + r3 * .5f - .5f * s;
			lift = .3f * (1 - s) + .1f;
		}
		case MIDDLE_PART, LONG, WAVY -> {
			dx = Math.signum(p[0] + r1 * .15f) * (front > .2f ? 1.0f : .45f);
			dy = .55f + s * .8f;
			dz = front > .2f ? -.12f : front < -.3f ? .5f : .1f;
			len = h == AvatarSpec.Hair.LONG ? 4.6f + r3 * 1.4f : h == AvatarSpec.Hair.WAVY ? 2.9f + r3 * .8f : 2.0f + r3 * .7f;
			if (front < -.2f) len *= h == AvatarSpec.Hair.MIDDLE_PART ? .75f : 1f;
			lift = spec.hat != AvatarSpec.Hat.NONE ? 0 : .13f;
			wave = h == AvatarSpec.Hair.WAVY ? .2f : .05f;
		}
		case CURLY -> {
			dx = sideX * .8f + r1 * 1.8f;
			dy = .15f + r2 * 1.6f + s * .3f;
			dz = -front * .8f + (rnd.nextFloat() - .5f) * 1.8f;
			len = .85f + r3 * .4f;
			lift = .75f;
			wave = .22f;
		}
		case PONYTAIL, BRAID -> {
			dx = -p[0] * .55f;
			dy = -4.4f - p[1];
			dz = 2.6f - p[2];
			len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) * .8f;
			lift = .16f;
		}
		case TOUSLED -> {
			// damp, wavy strands: volume on top, a loose fringe swept to one side
			dx = sideX * .55f + r1 * 1.3f + (front > .1f ? .55f : .1f);
			dy = .15f + s * .8f + r2 * .4f;
			dz = (front > 0 ? -.85f : .6f) + r1 * .4f;
			len = front > .1f ? 1.45f + r3 * .33f - .25f * s : 1.75f + r3 * .8f - .5f * s;
			lift = .62f * (1 - s * .6f);
			wave = .15f;
		}
		case MESSY -> {
			dx = sideX * .5f + r1 * 1.7f + .25f;
			dy = .2f + s * .75f + r2 * .7f;
			dz = (front > 0 ? -.75f : .55f) + r1 * .5f;
			len = 1.3f + r3 * .7f - .35f * s;
			lift = .42f * (1 - s * .7f);
			wave = .08f;
		}
		default -> { // SHORT
			dx = sideX * .55f + r1 * .35f;
			dy = .3f + s;
			dz = front > .1f ? -.7f : .45f;
			len = 1.05f + r3 * .35f - .45f * s;
			lift = .3f * (1 - s);
		}
		}
		float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-5f;
		dx /= l;
		dy /= l;
		dz /= l;
		int n = lod == 0 ? (len > 2.5f ? 9 : h == AvatarSpec.Hair.TOUSLED ? 7 : 5) : lod == 1 ? 4 : 3;
		float x = p[0], y = p[1], z = p[2], step = len / n;
		int first = mesh.verts;
		float column = .25f + .0625f * (rnd.nextInt(12));
		float shade = .82f + .18f * rnd.nextFloat();
		boolean freeEnd = len > 2.5f;
		for (int i = 0; i <= n; i++) {
			float f = i / (float) n;
			// outward normal of the skull at this point; keeps ribbons lying on the head
			float ox = x / 1.85f, oy = (y + 5.4f) / 2.5f, oz = (z - .45f) / 2.2f, ol = (float) Math.sqrt(ox * ox + oy * oy + oz * oz) + 1e-5f;
			float nx = ox / ol, ny = oy / ol, nz = oz / ol;
			float tx = dy * nz - dz * ny, ty = dz * nx - dx * nz, tz = dx * ny - dy * nx, tl = (float) Math.sqrt(tx * tx + ty * ty + tz * tz) + 1e-5f;
			tx /= tl;
			ty /= tl;
			tz /= tl;
			float ww = wide * (f < .15f ? .8f : 1 - .55f * f * f);
			float wv = wave * (float) Math.sin(f * len * 2.4f + column * 20) * smooth(0, .3f, f);
			float side = h == AvatarSpec.Hair.TOUSLED || h == AvatarSpec.Hair.WAVY ? wv * 1.1f : 0;
			int bone = freeEnd && z > .6f && f > .3f && !tied ? HAIR_TAIL : HEAD;
			float bw = bone == HAIR_TAIL ? 1 - smooth(-4.2f, -1.6f, y) : 1;
			float u0 = mix(UV_HAIR[0], UV_HAIR[2], column), u1 = u0 + (UV_HAIR[2] - UV_HAIR[0]) * .0605f, v = mix(UV_HAIR[1], UV_HAIR[3], .02f + .96f * f);
			for (int e = -1; e <= 1; e += 2) {
				int id = mesh.vertex(x + tx * (ww * e * .5f + side) + nx * wv, y + ty * (ww * e * .5f + side), z + tz * (ww * e * .5f + side) + nz * wv, e < 0 ? u0 : u1, v, HEAD, bone, bw);
				mesh.nrm[id * 3] = nx * .9f + tx * e * .35f;
				mesh.nrm[id * 3 + 1] = ny * .9f + ty * e * .35f;
				mesh.nrm[id * 3 + 2] = nz * .9f + tz * e * .35f;
				int g = Math.min(255, (int) (255 * shade * (.62f + .38f * smooth(0, .45f, f))));
				mesh.tint[id] = g << 16 | g << 8 | g;
			}
			// remove most of the outward motion so hair lies on the head instead of standing off it
			float hug = h == AvatarSpec.Hair.CURLY ? .45f : tied ? .5f : .9f, dot = dx * nx + dy * ny + dz * nz;
			if (dot > 0 && y < -4.6f) {
				dx -= nx * dot * hug;
				dy -= ny * dot * hug;
				dz -= nz * dot * hug;
			}
			// advance: follow the comb direction, lift near the root, then gravity
			float up = lift * (1 - f) * .55f;
			x += (dx + nx * up) * step;
			y += (dy + ny * up) * step;
			z += (dz + nz * up) * step;
			dy += (h == AvatarSpec.Hair.CURLY ? .1f : freeEnd ? .5f : .16f) * step;
			if (freeEnd && y > -4.6f) {
				dx *= .72f;
				dz *= .72f;
			}
			float dl = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-5f;
			dx /= dl;
			dy /= dl;
			dz /= dl;
			// stay outside the skull and in front of nothing: long side hair must frame the face, not cover it
			float ex = x / 1.98f, ey = (y + 5.35f) / 2.55f, ez = (z - .45f) / 2.42f, d = (float) Math.sqrt(ex * ex + ey * ey + ez * ez);
			if (d < 1.03f) {
				float k = 1.03f / (d + 1e-5f);
				x *= k;
				y = (y + 5.35f) * k - 5.35f;
				z = (z - .45f) * k + .45f;
			}
			if (y > -5.6f && z < -.4f && Math.abs(x) < 1.72f && len > 1.8f) x = Math.signum(x == 0 ? r1 : x) * 1.72f;
			if (y > -2.4f) z = z > 0 ? Math.max(z, 1.75f) : Math.min(z, -1.35f);
		}
		mesh.normalize(first, mesh.verts);
		for (int i = 0; i < n; i++) {
			int q = first + i * 2;
			mesh.quad(q, q + 2, q + 3, q + 1);
		}
	}

	private void tail(AvatarSpec.Hair h, int lod) {
		boolean braid = h == AvatarSpec.Hair.BRAID;
		loft((t, a, o) -> {
			float len = braid ? 6.4f : 5.2f;
			float r = braid ? .52f * (1 + .24f * Math.abs((float) Math.sin(t * 19))) * (1 - .5f * t) : (.4f + .42f * (float) Math.sin(Math.min(1, t * 1.5f) * 1.9f)) * (1 - .55f * t * t);
			if (t > .9f) r *= (1 - t) / .1f * .9f + .1f;
			float sway = braid ? .16f * (float) Math.sin(t * 19 + 1) : 0;
			o[0] = sway + (float) Math.sin(a) * r;
			o[1] = -4.6f + t * len - (braid ? 0 : .5f * (float) Math.sin(t * 3.14f));
			o[2] = 2.35f + .85f * (float) Math.sin(Math.min(1, t * 2.2f) * 1.57f) - .3f * t - (float) Math.cos(a) * r * .8f;
		}, (x, y, o) -> {
			o[0] = HEAD;
			o[1] = HAIR_TAIL;
			o[2] = 1 - smooth(-4.4f, -2.4f, y);
		}, lod == 0 ? 30 : 10, lod == 0 ? 12 : 7, new float[]{UV_HAIR[0], mix(UV_HAIR[1], UV_HAIR[3], .05f), mix(UV_HAIR[0], UV_HAIR[2], .24f), mix(UV_HAIR[1], UV_HAIR[3], .6f)});
	}

	// ---- accessories ----

	/** Stand-and-fall jacket collar with points at the front. */
	private void collar(int lod) {
		loft((t, a, o) -> {
			float front = Math.max(0, (float) Math.cos(a)), open = bump(a, .3f), fall = smooth(.35f, 1f, t);
			float r = 1.28f + .75f * fall + .22f * front * fall;
			o[0] = (float) Math.sin(a) * r * 1.12f + Math.signum((float) Math.sin(a)) * .3f * open;
			o[1] = -2.75f + .75f * front - .25f * (float) Math.sin(t * 3.14f) + fall * (.85f + .9f * bump(Math.abs(a) - .55f, .28f));
			o[2] = .4f - (float) Math.cos(a) * r * 1.02f;
		}, fixed(BODY), lod == 0 ? 8 : 4, seg, new float[]{UV_TORSO[0], mix(UV_TORSO[1], UV_TORSO[3], .8f), mix(UV_TORSO[0], UV_TORSO[2], .4f), mix(UV_TORSO[1], UV_TORSO[3], .9f)});
	}

	private void scarf(int lod) {
		boolean big = spec.neck == AvatarSpec.Neck.LONG_RED_SCARF;
		Skin sk = (x, y, o) -> {
			o[0] = BODY;
			o[1] = HEAD;
			o[2] = .75f;
		};
		loft((t, a, o) -> {
			// a torus lying on the shoulders
			float th = t * 2 * (float) Math.PI, r = (big ? .74f : .52f) + (big ? .1f : .05f) * (float) Math.sin(a * 5 + (big ? th : 0));
			o[0] = (float) Math.sin(a) * (1.52f + r * (float) Math.cos(th));
			o[1] = -2.2f + .62f * (float) Math.sin(th) + .3f * (float) Math.cos(a) * .6f;
			o[2] = .35f - (float) Math.cos(a) * (1.42f + r * (float) Math.cos(th));
		}, sk, lod == 0 ? 10 : 6, seg, new float[]{UV_HAT[0], UV_HAT[1], UV_HAT[2], mix(UV_HAT[1], UV_HAT[3], big ? .43f : .5f)});
		for (int k = 0; k < 2; k++) {
			float ox = big ? (k == 0 ? -.95f : .5f) : k == 0 ? -.75f : -.1f, len = big ? (k == 0 ? 11.6f : 9.8f) : k == 0 ? 5.2f : 4.1f, wd = big ? .82f : .62f, off = big ? .42f : 0;
			loft((t, a, o) -> {
				o[0] = ox - (big ? 0 : .25f) * t + (float) Math.sin(a) * wd;
				o[1] = -1.95f + t * len;
				o[2] = -1.55f - .75f * smooth(0, big ? .22f : .45f, t) - off * (1 - .4f * smooth(.4f, .8f, t)) - (k2(ox) * .14f) - (float) Math.cos(a) * .17f;
			}, fixed(BODY), lod == 0 ? (big ? 18 : 10) : 5, 8, new float[]{UV_HAT[0], UV_HAT[1], mix(UV_HAT[0], UV_HAT[2], .4f), mix(UV_HAT[1], UV_HAT[3], .5f)});
		}
	}

	private static float k2(float ox) {
		return ox < -.5f ? 1 : 0;
	}

	private void hood(int lod) {
		loft((t, a, o) -> {
			float th = t * 2 * (float) Math.PI, back = .5f - .5f * (float) Math.cos(a);
			float r = .36f + .55f * back;
			o[0] = (float) Math.sin(a) * (1.5f + .35f * back + r * .7f * (float) Math.cos(th));
			o[1] = -2.0f + .35f * back + r * (float) Math.sin(th);
			o[2] = .4f - (float) Math.cos(a) * (1.35f + r * .8f * (float) Math.cos(th)) + .45f * back;
		}, fixed(BODY), lod == 0 ? 10 : 6, seg, new float[]{UV_TORSO[0], mix(UV_TORSO[1], UV_TORSO[3], .3f), UV_TORSO[2], mix(UV_TORSO[1], UV_TORSO[3], .45f)});
	}

	private void hat(int lod) {
		if (spec.hat == AvatarSpec.Hat.NONE) return;
		float[] red = {UV_HAT[0], mix(UV_HAT[1], UV_HAT[3], .5f), UV_HAT[2], mix(UV_HAT[1], UV_HAT[3], .82f)}, fur = {UV_HAT[0], mix(UV_HAT[1], UV_HAT[3], .84f), UV_HAT[2], UV_HAT[3]};
		int n = lod == 0 ? 14 : 7;
		float[] p = new float[3];
		if (spec.hat == AvatarSpec.Hat.SANTA) {
			loft((t, a, o) -> {
				// cone that folds over to one side
				float r = 2.2f * (1 - t) * (1 - .18f * (float) Math.sin(t * 3.1f)) + .16f, f = smooth(.35f, 1f, t);
				o[0] = 2.9f * f * f + (float) Math.sin(a) * r * (1 - .35f * f);
				o[1] = -6.75f - 2.7f * (float) Math.sin(Math.min(1, t * 1.5f) * 1.57f) + 3.1f * f * f + (float) Math.sin(a) * r * f * .5f;
				o[2] = .45f + .3f * f - (float) Math.cos(a) * r * 1.06f;
			}, fixed(HEAD), lod == 0 ? 20 : 9, Math.max(10, seg * 3 / 4), red);
			band(2.12f, 2.4f, -6.55f, .42f, .5f, fur, lod);
			ball(3.0f, -6.0f, .75f, .62f, fur, n);
		} else if (spec.hat == AvatarSpec.Hat.BEANIE) {
			loft((t, a, o) -> {
				headPoint(.37f * (1 - t) + .001f, a, p);
				push(p, .34f + .25f * smooth(.5f, 1, t));
				o[0] = p[0];
				o[1] = p[1];
				o[2] = p[2];
			}, fixed(HEAD), n, seg, red);
			band(2.02f, 2.36f, -6.05f, .34f, .5f, red, lod);
			ball(0, -8.75f, .4f, .62f, fur, n);
		} else {
			loft((t, a, o) -> {
				headPoint(.3f * (1 - t) + .001f, a, p);
				push(p, .27f);
				o[0] = p[0];
				o[1] = p[1];
				o[2] = p[2];
			}, fixed(HEAD), n, seg, red);
			loft((t, a, o) -> {
				float s = (float) Math.sin(a), c = (float) Math.cos(a), rr = mix(.02f, 1f, t);
				o[0] = s * 1.65f * rr;
				o[1] = -6.25f + .28f * (s * rr) * (s * rr) + .05f * t;
				o[2] = -1.3f - (c * .5f + .5f) * 2.5f * rr;
			}, fixed(HEAD), 5, 16, red);
		}
	}

	private void band(float rx, float rz, float y, float r, float h, float[] uv, int lod) {
		loft((t, a, o) -> {
			float th = t * 2 * (float) Math.PI;
			o[0] = (float) Math.sin(a) * (rx * headW + r * .7f * (float) Math.cos(th));
			o[1] = y + h * (float) Math.sin(th) + .3f * (float) Math.cos(a) * -.6f;
			o[2] = .45f - (float) Math.cos(a) * (rz + r * .7f * (float) Math.cos(th));
		}, fixed(HEAD), lod == 0 ? 10 : 6, seg, uv);
	}

	private void ball(float x, float y, float z, float r, float[] uv, int n) {
		loft((t, a, o) -> {
			float th = t * (float) Math.PI, s = (float) Math.sin(th) * r;
			o[0] = x + (float) Math.sin(a) * s;
			o[1] = y - (float) Math.cos(th) * r;
			o[2] = z - (float) Math.cos(a) * s;
		}, fixed(HEAD), n, n + 2, uv);
	}
}
