package com.zmftech.omniverse.core.geo;

/** Standard XYZ (slippy map) tile math used by the elevation and OSM tile caches. */
public final class WebMercator {
	public static final double MAX_LAT = 85.05112878;

	private WebMercator() {
	}

	public static double clampLat(double lat) {
		return Math.max(-MAX_LAT, Math.min(MAX_LAT, lat));
	}

	/** Global pixel X at zoom z for a tile size. */
	public static double pixelX(double lon, int z, int tileSize) {
		return (lon + 180.0) / 360.0 * (1L << z) * tileSize;
	}

	public static double pixelY(double lat, int z, int tileSize) {
		double phi = Math.toRadians(clampLat(lat));
		double y = (1 - Math.log(Math.tan(phi) + 1 / Math.cos(phi)) / Math.PI) / 2;
		return y * (1L << z) * tileSize;
	}

	public static int tileX(double lon, int z) {
		int n = 1 << z;
		int t = (int) Math.floor((lon + 180.0) / 360.0 * n);
		return Math.floorMod(t, n);
	}

	public static int tileY(double lat, int z) {
		int n = 1 << z;
		int t = (int) Math.floor(pixelY(lat, z, 1));
		return Math.max(0, Math.min(n - 1, t));
	}

	public static double tileLon(int x, int z) {
		return x / (double) (1 << z) * 360.0 - 180.0;
	}

	public static double tileLat(int y, int z) {
		double n = Math.PI - 2.0 * Math.PI * y / (1 << z);
		return Math.toDegrees(Math.atan(Math.sinh(n)));
	}

	/** {south, west, north, east} of a tile. */
	public static double[] tileBounds(int x, int y, int z) {
		return new double[] {tileLat(y + 1, z), tileLon(x, z), tileLat(y, z), tileLon(x + 1, z)};
	}

	public static long key(int z, int x, int y) {
		return ((long) z << 58) | ((long) x << 29) | (long) y;
	}

	public static int keyZ(long k) {
		return (int) (k >>> 58);
	}

	public static int keyX(long k) {
		return (int) ((k >>> 29) & ((1L << 29) - 1));
	}

	public static int keyY(long k) {
		return (int) (k & ((1L << 29) - 1));
	}
}
