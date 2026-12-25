import com.zmftech.realitycraft.core.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Locale;
import javax.imageio.ImageIO;

/** Renders the inventory icons of the trees from the same meshes the game draws. */
public class TreeIcons {
	public static void main(String[] a) throws Exception {
		for (TreeShape.Variety v : TreeShape.Variety.values()) {
			TreeShape.Size s = v == TreeShape.Variety.TABLETOP ? TreeShape.Size.TABLETOP : TreeShape.Size.MEDIUM;
			MeshData m = TreeShape.foliage(v, s, 0);
			BufferedImage t = ImageIO.read(new File(a[0], "tree/" + v.name().toLowerCase(Locale.ROOT) + ".png"));
			int n = 512, out = 128;
			float[] z = new float[n * n];
			int[] c = new int[n * n];
			java.util.Arrays.fill(z, 1e9f);
			float k = n * .93f / s.height, tilt = .2f;
			float[] x = new float[m.verts], y = new float[m.verts], d = new float[m.verts], l = new float[m.verts];
			for (int i = 0; i < m.verts; i++) {
				x[i] = n / 2f + m.pos[i * 3] * k;
				y[i] = n * .965f - (m.pos[i * 3 + 1] - m.pos[i * 3 + 2] * tilt * .5f) * k;
				d[i] = -m.pos[i * 3 + 2];
				l[i] = .62f + .5f * Math.max(0, m.nrm[i * 3] * -.45f + m.nrm[i * 3 + 1] * .5f + m.nrm[i * 3 + 2] * .5f);
			}
			for (int q = 0; q < m.quadCount; q++) for (int h = 0; h < 2; h++) {
				int i0 = m.quads[q * 4], i1 = m.quads[q * 4 + 1 + h], i2 = m.quads[q * 4 + 2 + h];
				float ar = (x[i1] - x[i0]) * (y[i2] - y[i0]) - (x[i2] - x[i0]) * (y[i1] - y[i0]);
				if (Math.abs(ar) < 1e-6) continue;
				int xa = (int) Math.max(0, Math.min(x[i0], Math.min(x[i1], x[i2]))), xb = (int) Math.min(n - 1, Math.max(x[i0], Math.max(x[i1], x[i2])) + 1), ya = (int) Math.max(0, Math.min(y[i0], Math.min(y[i1], y[i2]))), yb = (int) Math.min(n - 1, Math.max(y[i0], Math.max(y[i1], y[i2])) + 1);
				for (int py = ya; py <= yb; py++) for (int px = xa; px <= xb; px++) {
					float w1 = ((px - x[i0]) * (y[i2] - y[i0]) - (x[i2] - x[i0]) * (py - y[i0])) / ar, w2 = ((x[i1] - x[i0]) * (py - y[i0]) - (px - x[i0]) * (y[i1] - y[i0])) / ar, w0 = 1 - w1 - w2;
					if (w0 < 0 || w1 < 0 || w2 < 0) continue;
					float dd = w0 * d[i0] + w1 * d[i1] + w2 * d[i2];
					if (dd >= z[py * n + px]) continue;
					float u = w0 * m.uv[i0 * 2] + w1 * m.uv[i1 * 2] + w2 * m.uv[i2 * 2], vv = w0 * m.uv[i0 * 2 + 1] + w1 * m.uv[i1 * 2 + 1] + w2 * m.uv[i2 * 2 + 1];
					int p = t.getRGB(Math.min(t.getWidth() - 1, (int) (u * t.getWidth())), Math.min(t.getHeight() - 1, (int) (vv * t.getHeight())));
					if (p >>> 24 < 100) continue;
					z[py * n + px] = dd;
					float sh = (w0 * l[i0] + w1 * l[i1] + w2 * l[i2]) * (w0 * (m.tint[i0] & 255) + w1 * (m.tint[i1] & 255) + w2 * (m.tint[i2] & 255)) / 255f * 1.25f;
					c[py * n + px] = 0xFF000000 | Math.min(255, (int) ((p >> 16 & 255) * sh)) << 16 | Math.min(255, (int) ((p >> 8 & 255) * sh)) << 8 | Math.min(255, (int) ((p & 255) * sh));
				}
			}
			BufferedImage o = new BufferedImage(out, out, BufferedImage.TYPE_INT_ARGB);
			int f = n / out;
			for (int py = 0; py < out; py++) for (int px = 0; px < out; px++) {
				int r = 0, g = 0, b = 0, cnt = 0;
				for (int j = 0; j < f * f; j++) {
					int p = c[(py * f + j / f) * n + px * f + j % f];
					if (p == 0) continue;
					cnt++;
					r += p >> 16 & 255;
					g += p >> 8 & 255;
					b += p & 255;
				}
				if (cnt * 3 > f * f) o.setRGB(px, py, 0xFF000000 | r / cnt << 16 | g / cnt << 8 | b / cnt);
			}
			ImageIO.write(o, "png", new File(a[0], "item/" + v.id() + ".png"));
			System.out.println(v.id() + " " + m.quadCount + " quads");
		}
	}
}
