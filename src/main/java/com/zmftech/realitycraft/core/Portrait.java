package com.zmftech.realitycraft.core;

/** Draws the head and shoulders of an avatar into a small picture on the processor, once per person. */
public final class Portrait {
	private Portrait() {
	}

	/** @return size*size ARGB pixels */
	public static int[] render(HumanMesh hm, int[] tex, int ts, int size, boolean grey) {
		int n = size * 2;
		float[] zb = new float[n * n];
		int[] fb = new int[n * n];
		java.util.Arrays.fill(zb, 1e9f);
		for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
			float d = Math.min(1, (float) Math.hypot(x / (float) n - .5, y / (float) n - .42) * 1.5f);
			fb[y * n + x] = AvatarBaker.mix(0x5F7FA8, 0x1B2740, d);
		}
		MeshData m = hm.mesh;
		float[] sx = new float[m.verts], sy = new float[m.verts], sz = new float[m.verts], li = new float[m.verts];
		float yaw = .32f, sc = n / 8.6f, cs = (float) Math.cos(yaw), sn = (float) Math.sin(yaw);
		for (int i = 0; i < m.verts; i++) {
			float x = m.pos[i * 3], y = m.pos[i * 3 + 1], z = m.pos[i * 3 + 2];
			sx[i] = n * .5f + (x * cs + z * sn) * sc;
			sy[i] = n * .5f + (y + 4.3f) * sc;
			sz[i] = -x * sn + z * cs;
			float nx = m.nrm[i * 3] * cs + m.nrm[i * 3 + 2] * sn, ny = -m.nrm[i * 3 + 1], nz = m.nrm[i * 3] * sn - m.nrm[i * 3 + 2] * cs;
			li[i] = Math.min(1.08f, .52f + .5f * Math.max(0, (nx * -.45f + ny * .55f + nz * .7f)) + .16f * Math.max(0, nx));
		}
		for (int q = 0; q < m.quadCount; q++) {
			if (q >= hm.blinkFirst && q < hm.blinkEnd) continue;
			int[] v = m.quads;
			tri(m, tex, ts, sx, sy, sz, li, v[q * 4], v[q * 4 + 1], v[q * 4 + 2], fb, zb, n);
			tri(m, tex, ts, sx, sy, sz, li, v[q * 4], v[q * 4 + 2], v[q * 4 + 3], fb, zb, n);
		}
		int[] out = new int[size * size];
		for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
			int r = 0, g = 0, b = 0;
			for (int k = 0; k < 4; k++) {
				int c = fb[(y * 2 + k / 2) * n + x * 2 + k % 2];
				r += c >> 16 & 255;
				g += c >> 8 & 255;
				b += c & 255;
			}
			if (grey) r = g = b = (int) ((r * .3f + g * .59f + b * .11f) * .72f);
			out[y * size + x] = 0xFF000000 | r / 4 << 16 | g / 4 << 8 | b / 4;
		}
		return out;
	}

	private static void tri(MeshData m, int[] tex, int ts, float[] sx, float[] sy, float[] sz, float[] li, int a, int b, int c, int[] fb, float[] zb, int n) {
		float d = (sx[b] - sx[a]) * (sy[c] - sy[a]) - (sx[c] - sx[a]) * (sy[b] - sy[a]);
		if (Math.abs(d) < 1e-6f) return;
		int x0 = Math.max(0, (int) Math.floor(Math.min(sx[a], Math.min(sx[b], sx[c])))), x1 = Math.min(n - 1, (int) Math.ceil(Math.max(sx[a], Math.max(sx[b], sx[c]))));
		int y0 = Math.max(0, (int) Math.floor(Math.min(sy[a], Math.min(sy[b], sy[c])))), y1 = Math.min(n - 1, (int) Math.ceil(Math.max(sy[a], Math.max(sy[b], sy[c]))));
		for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
			float px = x + .5f, py = y + .5f;
			float w1 = ((px - sx[a]) * (sy[c] - sy[a]) - (sx[c] - sx[a]) * (py - sy[a])) / d, w2 = ((sx[b] - sx[a]) * (py - sy[a]) - (px - sx[a]) * (sy[b] - sy[a])) / d, w0 = 1 - w1 - w2;
			if (w0 < -.001f || w1 < -.001f || w2 < -.001f) continue;
			float z = sz[a] * w0 + sz[b] * w1 + sz[c] * w2;
			if (z >= zb[y * n + x]) continue;
			int u = (int) ((m.uv[a * 2] * w0 + m.uv[b * 2] * w1 + m.uv[c * 2] * w2) * ts), v = (int) ((m.uv[a * 2 + 1] * w0 + m.uv[b * 2 + 1] * w1 + m.uv[c * 2 + 1] * w2) * ts);
			int t = tex[Math.max(0, Math.min(ts - 1, v)) * ts + Math.max(0, Math.min(ts - 1, u))];
			if ((t >>> 24) < 128) continue;
			zb[y * n + x] = z;
			fb[y * n + x] = AvatarBaker.mul(tint(t & 0xFFFFFF, m.tint[a]), li[a] * w0 + li[b] * w1 + li[c] * w2);
		}
	}

	private static int tint(int c, int t) {
		return (c >> 16 & 255) * (t >> 16 & 255) / 255 << 16 | (c >> 8 & 255) * (t >> 8 & 255) / 255 << 8 | (c & 255) * (t & 255) / 255;
	}
}
