package com.zmftech.omniverse.client;

import java.awt.image.BufferedImage;
import java.io.InputStream;

import javax.imageio.ImageIO;

/**
 * 720 x 360 (0.5 degree) land fraction map of the real Earth used by the opening cinematic, derived
 * from the NOAA GLOBE 1 km dataset via the MIT-licensed global-land-mask package (tools/make_earth_mask.py).
 */
public final class EarthMask {
	public static final int W = 720, H = 360;
	private static byte[] land;

	private EarthMask() {
	}

	public static synchronized byte[] data() {
		if (land != null) return land;
		byte[] out = new byte[W * H];
		try (InputStream in = EarthMask.class.getResourceAsStream("/assets/zmf_omniverse/earthdna/landmask_720x360.png")) {
			if (in != null) {
				BufferedImage img = ImageIO.read(in);
				for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) out[y * W + x] = (byte) (img.getRGB(x, y) & 0xff);
			}
		} catch (Exception ignored) {
		}
		land = out;
		return out;
	}

	/** Land fraction 0..1 at a coordinate. */
	public static float land(double lat, double lon) {
		byte[] d = data();
		int x = (int) Math.floor((lon + 180) / 360 * W);
		int y = (int) Math.floor((90 - lat) / 180 * H);
		x = Math.floorMod(x, W);
		y = Math.max(0, Math.min(H - 1, y));
		return (d[y * W + x] & 0xff) / 255f;
	}
}
