package com.zmftech.realitycraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

import com.zmftech.realitycraft.core.MeshData;

/** Writes {@link MeshData} into a vertex buffer. Uses shared scratch arrays because it only runs on the render thread. */
public final class MeshEmitter {
	private static float[] p = new float[3 * 4096], n = new float[3 * 4096];

	private MeshEmitter() {
	}

	private static void reserve(int verts) {
		if (p.length < verts * 3) {
			p = new float[verts * 4];
			n = new float[verts * 4];
		}
	}

	/** Static mesh; vertices with a weight below 1 sway sideways (hanging ornaments). */
	public static void draw(MeshData m, PoseStack.Pose pose, VertexConsumer out, int light, int overlay, float swayX, float swayZ) {
		reserve(m.verts);
		Matrix4f a = pose.pose();
		Matrix3f b = pose.normal();
		for (int i = 0; i < m.verts; i++) {
			float s = 1 - m.weight[i], ph = m.bone0[i] * .7f;
			float x = m.pos[i * 3], y = m.pos[i * 3 + 1], z = m.pos[i * 3 + 2];
			if (s > 0) {
				x += s * (float) Math.sin(swayX + ph);
				z += s * (float) Math.cos(swayZ + ph);
			}
			float nx = m.nrm[i * 3], ny = m.nrm[i * 3 + 1], nz = m.nrm[i * 3 + 2];
			p[i * 3] = a.m00() * x + a.m10() * y + a.m20() * z + a.m30();
			p[i * 3 + 1] = a.m01() * x + a.m11() * y + a.m21() * z + a.m31();
			p[i * 3 + 2] = a.m02() * x + a.m12() * y + a.m22() * z + a.m32();
			n[i * 3] = b.m00() * nx + b.m10() * ny + b.m20() * nz;
			n[i * 3 + 1] = b.m01() * nx + b.m11() * ny + b.m21() * nz;
			n[i * 3 + 2] = b.m02() * nx + b.m12() * ny + b.m22() * nz;
		}
		emit(m, 0, m.quadCount, out, light, overlay);
	}

	/**
	 * Skinned mesh.
	 *
	 * @param bones 12 floats per bone: a 3x4 row-major matrix that already includes the pose and the unit scale
	 */
	public static void skin(MeshData m, float[] bones) {
		reserve(m.verts);
		for (int i = 0; i < m.verts; i++) {
			int o = i * 3, a = m.bone0[i] * 12, b = m.bone1[i] * 12;
			float x = m.pos[o], y = m.pos[o + 1], z = m.pos[o + 2], nx = m.nrm[o], ny = m.nrm[o + 1], nz = m.nrm[o + 2], w = m.weight[i], v = 1 - w, l = 0;
			for (int r = 0; r < 3; r++, a += 4, b += 4) {
				float e0 = bones[a] * w + bones[b] * v, e1 = bones[a + 1] * w + bones[b + 1] * v, e2 = bones[a + 2] * w + bones[b + 2] * v;
				p[o + r] = e0 * x + e1 * y + e2 * z + bones[a + 3] * w + bones[b + 3] * v;
				float q = e0 * nx + e1 * ny + e2 * nz;
				n[o + r] = q;
				l += q * q;
			}
			l = l > 1e-12f ? 1 / (float) Math.sqrt(l) : 0;
			n[o] *= l;
			n[o + 1] *= l;
			n[o + 2] *= l;
		}
	}

	/** Emits quads [from, to) of the mesh that was transformed last. */
	public static void emit(MeshData m, int from, int to, VertexConsumer out, int light, int overlay) {
		for (int q = from * 4; q < to * 4; q++) {
			int i = m.quads[q], o = i * 3;
			out.addVertex(p[o], p[o + 1], p[o + 2], 0xFF000000 | m.tint[i], m.uv[i * 2], m.uv[i * 2 + 1], overlay, light, n[o], n[o + 1], n[o + 2]);
		}
	}

	public static void emitQuad(MeshData m, int quad, VertexConsumer out, int light, int overlay) {
		emit(m, quad, quad + 1, out, light, overlay);
	}
}
