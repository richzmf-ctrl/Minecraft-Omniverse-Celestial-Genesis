package com.zmftech.realitycraft.core;

import java.util.Arrays;

/** Growable quad mesh with up to two bone influences per vertex. Plain data: no game or GPU classes. */
public final class MeshData {
	public float[] pos = new float[3 * 512], nrm = new float[3 * 512], uv = new float[2 * 512], weight = new float[512];
	public byte[] bone0 = new byte[512], bone1 = new byte[512];
	/** Packed RGB multiplier used for baked ambient occlusion. */
	public int[] tint = new int[512];
	public int[] quads = new int[4 * 512];
	public int verts, quadCount;

	public int vertex(float x, float y, float z, float u, float v, int b0, int b1, float w) {
		if (verts == weight.length) {
			int n = verts * 2;
			pos = Arrays.copyOf(pos, n * 3);
			nrm = Arrays.copyOf(nrm, n * 3);
			uv = Arrays.copyOf(uv, n * 2);
			weight = Arrays.copyOf(weight, n);
			bone0 = Arrays.copyOf(bone0, n);
			bone1 = Arrays.copyOf(bone1, n);
			tint = Arrays.copyOf(tint, n);
		}
		int i = verts++;
		pos[i * 3] = x;
		pos[i * 3 + 1] = y;
		pos[i * 3 + 2] = z;
		uv[i * 2] = u;
		uv[i * 2 + 1] = v;
		bone0[i] = (byte) b0;
		bone1[i] = (byte) b1;
		weight[i] = w;
		tint[i] = 0xFFFFFF;
		return i;
	}

	public void quad(int a, int b, int c, int d) {
		if (quadCount * 4 + 4 > quads.length) quads = Arrays.copyOf(quads, quads.length * 2);
		int o = quadCount++ * 4;
		quads[o] = a;
		quads[o + 1] = b;
		quads[o + 2] = c;
		quads[o + 3] = d;
	}

	/** Area-weighted smooth normals for the vertex range [from, to) using quads added since firstQuad. */
	public void smoothNormals(int from, int to, int firstQuad) {
		for (int i = from * 3; i < to * 3; i++) nrm[i] = 0;
		for (int q = firstQuad; q < quadCount; q++) {
			int a = quads[q * 4], b = quads[q * 4 + 1], c = quads[q * 4 + 2], d = quads[q * 4 + 3];
			float ux = pos[c * 3] - pos[a * 3], uy = pos[c * 3 + 1] - pos[a * 3 + 1], uz = pos[c * 3 + 2] - pos[a * 3 + 2];
			float vx = pos[d * 3] - pos[b * 3], vy = pos[d * 3 + 1] - pos[b * 3 + 1], vz = pos[d * 3 + 2] - pos[b * 3 + 2];
			float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
			for (int k = 0; k < 4; k++) {
				int i = quads[q * 4 + k];
				if (i < from || i >= to) continue;
				nrm[i * 3] += nx;
				nrm[i * 3 + 1] += ny;
				nrm[i * 3 + 2] += nz;
			}
		}
		normalize(from, to);
	}

	public void normalize(int from, int to) {
		for (int i = from; i < to; i++) {
			float x = nrm[i * 3], y = nrm[i * 3 + 1], z = nrm[i * 3 + 2];
			float l = (float) Math.sqrt(x * x + y * y + z * z);
			if (l < 1e-8f) {
				nrm[i * 3 + 1] = -1;
				continue;
			}
			nrm[i * 3] = x / l;
			nrm[i * 3 + 1] = y / l;
			nrm[i * 3 + 2] = z / l;
		}
	}

	/** Averages normals of vertex pairs that share a position (texture seams). */
	public void weldPair(int a, int b) {
		for (int k = 0; k < 3; k++) {
			float s = nrm[a * 3 + k] + nrm[b * 3 + k];
			nrm[a * 3 + k] = s;
			nrm[b * 3 + k] = s;
		}
		normalize(a, a + 1);
		normalize(b, b + 1);
	}
}
