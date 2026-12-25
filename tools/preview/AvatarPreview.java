import com.zmftech.realitycraft.core.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Developer tool: renders avatars to a PNG without the game, with Minecraft's entity lighting formula. */
public class AvatarPreview {
	static int W, H;
	static float[] zb;
	static int[] fb;

	public static void main(String[] a) throws Exception {
		String mode = a.length > 1 ? a[1] : "body";
		AvatarSpec[] specs = specs();
		int cw = 330, ch = mode.equals("face") ? 420 : 640, ss = 2;
		W = cw * specs.length * ss;
		H = ch * ss;
		zb = new float[W * H];
		fb = new int[W * H];
		java.util.Arrays.fill(zb, 1e9f);
		java.util.Arrays.fill(fb, 0x8d949c);
		for (int i = 0; i < specs.length; i++) {
			int[] skin = demoSkin(i);
			SkinAnalyzer.Result r = SkinAnalyzer.analyze(skin, 64, 64, false);
			AvatarSpec s = AvatarBaker.resolve(specs[i], specs[i].fromSkin ? r : null);
			long t = System.nanoTime();
			HumanMesh m = new HumanMesh(s, 0);
			int[] tex = AvatarBaker.bake(s, r, 512);
			System.out.println("avatar " + i + " quads=" + m.mesh.quadCount + " lod1=" + new HumanMesh(s, 1).mesh.quadCount + " lod2=" + new HumanMesh(s, 2).mesh.quadCount + " ms=" + (System.nanoTime() - t) / 1000000);
			if (i == 0) {
				BufferedImage ti = new BufferedImage(512, 512, 2);
				ti.setRGB(0, 0, 512, 512, tex, 0, 512);
				ImageIO.write(ti, "png", new File(a[0].replace(".png", "_tex.png")));
			}
			float yaw = a.length > 2 ? Float.parseFloat(a[2]) : (i % 2 == 0 ? .45f : -.5f);
			boolean face = mode.equals("face");
			draw(m, tex, 512, (i + .5f) * cw * ss, (face ? .56f : .245f) * H, (face ? 58 : 18.5f) * ss, yaw, face ? 4.9f : 0f);
		}
		BufferedImage o = new BufferedImage(W / ss, H / ss, 1);
		for (int y = 0; y < H / ss; y++) for (int x = 0; x < W / ss; x++) {
			int r = 0, g = 0, b = 0;
			for (int j = 0; j < ss * ss; j++) {
				int c = fb[(y * ss + j / ss) * W + x * ss + j % ss];
				r += c >> 16 & 255;
				g += c >> 8 & 255;
				b += c & 255;
			}
			o.setRGB(x, y, r / 4 << 16 | g / 4 << 8 | b / 4);
		}
		ImageIO.write(o, "png", new File(a[0]));
	}

	static AvatarSpec[] specs() {
		AvatarSpec a = new AvatarSpec();
		a.hairStyle = AvatarSpec.Hair.MESSY;
		AvatarSpec b = new AvatarSpec();
		b.fromSkin = false;
		b.hairStyle = AvatarSpec.Hair.LONG;
		b.topStyle = AvatarSpec.Top.CHRISTMAS_SWEATER;
		b.hair = 0x6B3F22;
		b.body = AvatarSpec.Body.SLIM;
		b.shoeStyle = AvatarSpec.Shoes.WINTER_BOOTS;
		b.eyes = 0x4F7F5A;
		b.skin = 0xE6B796;
		b.freckles = true;
		AvatarSpec c = new AvatarSpec();
		c.fromSkin = false;
		c.skin = 0x8A5A3C;
		c.hair = 0x1C1512;
		c.hairStyle = AvatarSpec.Hair.CURLY;
		c.topStyle = AvatarSpec.Top.WINTER_JACKET;
		c.top = 0x2F4F6B;
		c.eyes = 0x5A3A20;
		c.neck = AvatarSpec.Neck.RED_SCARF;
		c.facialHair = AvatarSpec.FacialHair.STUBBLE;
		c.gloves = true;
		AvatarSpec d = new AvatarSpec();
		d.fromSkin = false;
		d.hat = AvatarSpec.Hat.SANTA;
		d.hairStyle = AvatarSpec.Hair.SIDE_PART;
		d.hair = 0xB9894F;
		d.topStyle = AvatarSpec.Top.HOODIE;
		d.top = 0x55614F;
		d.facialHair = AvatarSpec.FacialHair.BEARD;
		d.body = AvatarSpec.Body.BROAD;
		AvatarSpec e = new AvatarSpec();
		e.fromSkin = false;
		e.hairStyle = AvatarSpec.Hair.MIDDLE_PART;
		e.hair = 0x2A1C14;
		e.skin = 0xD8A47F;
		e.topStyle = AvatarSpec.Top.TSHIRT;
		e.top = 0xE8E4DA;
		e.neck = AvatarSpec.Neck.NECKLACE;
		AvatarSpec f = new AvatarSpec();
		f.fromSkin = false;
		f.hairStyle = AvatarSpec.Hair.TOUSLED;
		f.hair = 0x4B3221;
		f.streaks = AvatarSpec.Streaks.HIGHLIGHTS;
		f.skin = 0xD79C74;
		f.eyes = 0x6B7F8A;
		f.topStyle = AvatarSpec.Top.BARE;
		f.bottomStyle = AvatarSpec.Bottom.SWIM_SHORTS;
		f.bottom = 0xE9DFA8;
		f.shoeStyle = AvatarSpec.Shoes.BAREFOOT;
		f.neck = AvatarSpec.Neck.SILVER_CHAIN;
		AvatarSpec g = new AvatarSpec();
		g.fromSkin = false;
		g.hairStyle = AvatarSpec.Hair.LONG;
		g.hair = 0xC9A468;
		g.skin = 0xDDA17C;
		g.eyes = 0x5C8FB0;
		g.hat = AvatarSpec.Hat.CAP;
		g.topStyle = AvatarSpec.Top.LEATHER_JACKET;
		g.top = 0x4A2A22;
		g.neck = AvatarSpec.Neck.LONG_RED_SCARF;
		return new AvatarSpec[]{f, g, a, b, c, d, e};
	}

	/** A made-up test skin: teal shirt with short sleeves, blue trousers. */
	static int[] demoSkin(int i) {
		int[] p = new int[4096];
		fill(p, 0, 0, 32, 16, 0xff4a2f1e);
		fill(p, 8, 10, 8, 6, 0xffd9a27e);
		fill(p, 0, 12, 24, 4, 0xffd9a27e);
		p[12 * 64 + 9] = 0xffffffff;
		p[12 * 64 + 10] = 0xff3f63a8;
		p[12 * 64 + 13] = 0xff3f63a8;
		p[12 * 64 + 14] = 0xffffffff;
		fill(p, 16, 16, 24, 16, 0xff1f8f92);
		fill(p, 20, 24, 8, 2, 0xffe9e2d0);
		fill(p, 32, 24, 8, 2, 0xffe9e2d0);
		fill(p, 40, 16, 16, 16, 0xffd9a27e);
		fill(p, 40, 16, 16, 8, 0xff1f8f92);
		fill(p, 0, 16, 16, 16, 0xff33417a);
		fill(p, 0, 30, 16, 2, 0xff4a4a4e);
		return p;
	}

	static void fill(int[] p, int x, int y, int w, int h, int c) {
		for (int j = 0; j < h; j++) for (int k = 0; k < w; k++) p[(y + j) * 64 + x + k] = c;
	}

	static void draw(HumanMesh hm, int[] tex, int ts, float ox, float oy, float sc, float yaw, float dy) {
		MeshData m = hm.mesh;
		float[] sx = new float[m.verts], sy = new float[m.verts], sz = new float[m.verts], li = new float[m.verts];
		float cs = (float) Math.cos(yaw), sn = (float) Math.sin(yaw);
		for (int i = 0; i < m.verts; i++) {
			float x = m.pos[i * 3], y = m.pos[i * 3 + 1] + dy, z = m.pos[i * 3 + 2];
			int b0 = m.bone0[i];
			sx[i] = ox + (x * cs + z * sn) * sc;
			sy[i] = oy + y * sc;
			sz[i] = -x * sn + z * cs;
			float nx = m.nrm[i * 3] * cs + m.nrm[i * 3 + 2] * sn, ny = -m.nrm[i * 3 + 1], nz = m.nrm[i * 3] * sn - m.nrm[i * 3 + 2] * cs;
			float l0 = Math.max(0, (nx * .2f + ny + nz * .7f) / 1.237f), l1 = Math.max(0, (nx * -.2f + ny + nz * -.7f) / 1.237f);
			li[i] = Math.min(1, (l0 + l1) * .6f + .4f);
		}
		for (int q = 0; q < m.quadCount; q++) {
			if (q >= hm.blinkFirst && q < hm.blinkEnd) continue;
			int[] v = m.quads;
			tri(m, tex, ts, sx, sy, sz, li, v[q * 4], v[q * 4 + 1], v[q * 4 + 2]);
			tri(m, tex, ts, sx, sy, sz, li, v[q * 4], v[q * 4 + 2], v[q * 4 + 3]);
		}
	}

	static void tri(MeshData m, int[] tex, int ts, float[] x, float[] y, float[] z, float[] l, int a, int b, int c) {
		float ar = (x[b] - x[a]) * (y[c] - y[a]) - (x[c] - x[a]) * (y[b] - y[a]);
		if (Math.abs(ar) < 1e-6) return;
		int x0 = (int) Math.max(0, Math.floor(Math.min(x[a], Math.min(x[b], x[c])))), x1 = (int) Math.min(W - 1, Math.ceil(Math.max(x[a], Math.max(x[b], x[c]))));
		int y0 = (int) Math.max(0, Math.floor(Math.min(y[a], Math.min(y[b], y[c])))), y1 = (int) Math.min(H - 1, Math.ceil(Math.max(y[a], Math.max(y[b], y[c]))));
		for (int py = y0; py <= y1; py++) for (int px = x0; px <= x1; px++) {
			float fx = px + .5f, fy = py + .5f;
			float wb = ((fx - x[a]) * (y[c] - y[a]) - (x[c] - x[a]) * (fy - y[a])) / ar, wc = ((x[b] - x[a]) * (fy - y[a]) - (fx - x[a]) * (y[b] - y[a])) / ar, wa = 1 - wb - wc;
			if (wa < 0 || wb < 0 || wc < 0) continue;
			float d = wa * z[a] + wb * z[b] + wc * z[c];
			int i = py * W + px;
			if (d >= zb[i]) continue;
			float u = wa * m.uv[a * 2] + wb * m.uv[b * 2] + wc * m.uv[c * 2], v = wa * m.uv[a * 2 + 1] + wb * m.uv[b * 2 + 1] + wc * m.uv[c * 2 + 1];
			int t = tex[Math.min(ts - 1, (int) (v * ts)) * ts + Math.min(ts - 1, (int) (u * ts))];
			if (t >>> 24 < 26) continue;
			zb[i] = d;
			float k = (wa * l[a] + wb * l[b] + wc * l[c]) * ((wa * (m.tint[a] & 255) + wb * (m.tint[b] & 255) + wc * (m.tint[c] & 255)) / 255f);
			fb[i] = Math.min(255, (int) ((t >> 16 & 255) * k)) << 16 | Math.min(255, (int) ((t >> 8 & 255) * k)) << 8 | Math.min(255, (int) ((t & 255) * k));
		}
	}
}
