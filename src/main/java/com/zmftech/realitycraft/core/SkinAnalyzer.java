package com.zmftech.realitycraft.core;

/**
 * Reads colours from a Minecraft skin. The result is an artistic interpretation: a 64x64 skin has no real facial
 * detail, so faces are never "reconstructed" and nothing about the person behind the skin is inferred.
 */
public final class SkinAnalyzer {
	/** Colours found on a skin. The three grids hold per-pixel clothing colours so an outfit keeps its pattern. */
	public static final class Result {
		public int skin, hair, eyes, top, bottom, shoes;
		/** 24 wide (front 8, side 4, back 8, side 4) x 12 torso; 16 x 12 arm and leg. Packed RGB. */
		public final int[] torso = new int[24 * 12], arm = new int[16 * 12], leg = new int[16 * 12];
		/** For each of the 12 arm/leg rows: true when that row is bare skin. */
		public final boolean[] armBare = new boolean[12], legBare = new boolean[12];
	}

	private final int[] px;
	private final int w, h;

	private SkinAnalyzer(int[] argb, int w, int h) {
		this.px = argb;
		this.w = w;
		this.h = h;
	}

	/** @param argb row-major ARGB pixels of a 64x64 or legacy 64x32 skin */
	public static Result analyze(int[] argb, int width, int height, boolean slim) {
		if (width != 64 || (height != 64 && height != 32) || argb.length != width * height) throw new IllegalArgumentException("not a 64x64 or 64x32 skin");
		return new SkinAnalyzer(argb, width, height).run(slim);
	}

	private int at(int x, int y) {
		return x < 0 || y < 0 || x >= w || y >= h ? 0 : px[y * w + x];
	}

	/** Base pixel with its overlay (hat, jacket, sleeve, trousers) on top where the overlay is opaque. */
	private int layered(int bx, int by, int ox, int oy) {
		int o = h == 64 || oy < 16 ? at(ox, oy) : 0;
		return (o >>> 24) > 127 ? o & 0xFFFFFF : at(bx, by) & 0xFFFFFF;
	}

	private Result run(boolean slim) {
		Result r = new Result();
		// Skin tone: median of the lower cheeks and nose bridge, where skins rarely draw hair or glasses.
		int[] face = {at(9, 13), at(10, 14), at(13, 14), at(14, 13), at(11, 13), at(12, 13), at(10, 13), at(13, 13), at(9, 14), at(14, 14)};
		r.skin = median(face);
		// Hair: most common colour on the top and back of the head including the hat layer.
		int[] hair = new int[8 * 8 + 8 * 4];
		int n = 0;
		for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) hair[n++] = layered(8 + x, y, 40 + x, y);
		for (int y = 0; y < 4; y++) for (int x = 0; x < 8; x++) hair[n++] = layered(24 + x, 8 + y, 56 + x, 8 + y);
		r.hair = median(hair);
		// Eyes: the most saturated or darkest non-skin, non-white pixel in the two eye rows.
		float best = -1;
		r.eyes = 0x5A4632;
		for (int y = 11; y <= 13; y++) {
			for (int x = 9; x <= 14; x++) {
				int c = at(x, y) & 0xFFFFFF;
				float d = distance(c, r.skin), l = luma(c);
				if (d < 0.16f || l > 0.85f || distance(c, r.hair) < 0.06f) continue;
				float score = d + saturation(c) + (y == 12 ? 0.25f : 0);
				if (score > best) {
					best = score;
					r.eyes = c;
				}
			}
		}
		for (int y = 0; y < 12; y++) {
			for (int x = 0; x < 8; x++) {
				r.torso[y * 24 + x] = layered(20 + x, 20 + y, 20 + x, 36 + y);
				r.torso[y * 24 + 12 + x] = layered(32 + x, 20 + y, 32 + x, 36 + y);
			}
			for (int x = 0; x < 4; x++) {
				r.torso[y * 24 + 8 + x] = layered(28 + x, 20 + y, 28 + x, 36 + y);
				r.torso[y * 24 + 20 + x] = layered(16 + x, 20 + y, 16 + x, 36 + y);
			}
			int aw = slim ? 14 : 16;
			int bareArm = 0, bareLeg = 0;
			for (int x = 0; x < 16; x++) {
				int ax = x * aw / 16;
				int a = layered(40 + ax, 20 + y, 40 + ax, 36 + y);
				int l = layered(x, 20 + y, x, 36 + y);
				r.arm[y * 16 + x] = a;
				r.leg[y * 16 + x] = l;
				if (distance(a, r.skin) < 0.17f) bareArm++;
				if (distance(l, r.skin) < 0.17f) bareLeg++;
			}
			r.armBare[y] = bareArm >= 10;
			r.legBare[y] = bareLeg >= 10;
		}
		r.top = median(r.torso);
		int[] upper = new int[16 * 8];
		System.arraycopy(r.leg, 0, upper, 0, upper.length);
		r.bottom = median(upper);
		int[] low = new int[16 * 2];
		System.arraycopy(r.leg, 16 * 10, low, 0, low.length);
		r.shoes = median(low);
		return r;
	}

	/** The pixel closest to the per-channel median, so the answer is always a colour that is really on the skin. */
	static int median(int[] c) {
		int n = c.length;
		int[] a = new int[n], b = new int[n], g = new int[n];
		for (int i = 0; i < n; i++) {
			a[i] = c[i] >> 16 & 255;
			g[i] = c[i] >> 8 & 255;
			b[i] = c[i] & 255;
		}
		java.util.Arrays.sort(a);
		java.util.Arrays.sort(g);
		java.util.Arrays.sort(b);
		int m = a[n / 2] << 16 | g[n / 2] << 8 | b[n / 2], best = c[0] & 0xFFFFFF;
		for (int v : c) if (distance(v, m) < distance(best, m)) best = v & 0xFFFFFF;
		return best;
	}

	public static float distance(int a, int b) {
		float r = ((a >> 16 & 255) - (b >> 16 & 255)) / 255f, g = ((a >> 8 & 255) - (b >> 8 & 255)) / 255f, l = ((a & 255) - (b & 255)) / 255f;
		return (float) Math.sqrt((r * r + g * g + l * l) / 3 * 2);
	}

	static float luma(int c) {
		return (0.3f * (c >> 16 & 255) + 0.59f * (c >> 8 & 255) + 0.11f * (c & 255)) / 255f;
	}

	static float saturation(int c) {
		int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b));
		return mx == 0 ? 0 : (mx - mn) / (float) mx;
	}
}
