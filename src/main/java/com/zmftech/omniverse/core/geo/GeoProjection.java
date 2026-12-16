package com.zmftech.omniverse.core.geo;

/**
 * ZMF EarthDNA Infinity projection: maps the whole Earth onto ONE continuous Minecraft
 * overworld using a sinusoidal (Sanson-Flamsteed) equal-area projection whose central
 * meridian and zero line pass through the world's chosen starting location.
 *
 * <ul>
 *   <li>Block (0, 0) is exactly the starting latitude/longitude.</li>
 *   <li>North is -Z, east is +X (Minecraft convention).</li>
 *   <li>Every parallel keeps its true length, so east-west distances are 1 block = 1 m everywhere.</li>
 *   <li>North-south distances are 1 block = 1 m along the central meridian; away from it the
 *       meridians shear. At 100 km from the central meridian at 43N the local scale error is
 *       under 0.1 %; on the far side of the planet distortion is large (documented).</li>
 *   <li>The whole planet fits inside Minecraft's +/-29,999,984 block world border
 *       (max |x| = pi * R = 20,015 km, max |z| <= 20,015 km).</li>
 *   <li>The seam is the meridian opposite the central meridian (lon0 +/- 180).</li>
 * </ul>
 */
public final class GeoProjection {
	/** IUGG mean Earth radius in metres. */
	public static final double R = 6_371_008.8;
	public static final double METERS_PER_DEG = R * Math.PI / 180.0;
	public static final int WORLD_BORDER = 29_999_984;

	private final double lat0;
	private final double lon0;

	public GeoProjection(double originLat, double originLon) {
		if (!(originLat >= -90 && originLat <= 90)) throw new IllegalArgumentException("bad origin latitude " + originLat);
		this.lat0 = originLat;
		this.lon0 = wrapLon(originLon);
	}

	public double originLat() {
		return lat0;
	}

	public double originLon() {
		return lon0;
	}

	public static double wrapLon(double lon) {
		double l = ((lon + 180.0) % 360.0 + 360.0) % 360.0 - 180.0;
		return l == -180.0 && lon > 0 ? 180.0 : l;
	}

	/** Longitude difference from the central meridian, in (-180, 180]. */
	private double dLon(double lon) {
		return wrapLon(lon - lon0);
	}

	/** Returns {x, z} in (fractional) block coordinates. */
	public double[] toBlock(double lat, double lon) {
		double phi = Math.toRadians(lat);
		double x = R * Math.toRadians(dLon(lon)) * Math.cos(phi);
		double z = -R * Math.toRadians(lat - lat0);
		return new double[] {x, z};
	}

	public double blockX(double lat, double lon) {
		return R * Math.toRadians(dLon(lon)) * Math.cos(Math.toRadians(lat));
	}

	public double blockZ(double lat) {
		return -R * Math.toRadians(lat - lat0);
	}

	/** Latitude of a block Z coordinate (may be outside [-90, 90] if off-planet). */
	public double latOf(double z) {
		return lat0 - Math.toDegrees(z / R);
	}

	/** Longitude of a block position, or NaN if the position is off the planet (beyond the seam or pole). */
	public double lonOf(double x, double z) {
		double lat = latOf(z);
		if (lat <= -90 || lat >= 90) return Double.NaN;
		double c = Math.cos(Math.toRadians(lat));
		if (c < 1e-9) return Double.NaN;
		double d = Math.toDegrees(x / (R * c));
		if (d <= -180 || d > 180) return Double.NaN;
		return wrapLon(lon0 + d);
	}

	/** Returns {lat, lon}; both NaN when the block lies outside the projected planet. */
	public double[] toGeo(double x, double z) {
		double lat = latOf(z);
		double lon = lonOf(x, z);
		if (Double.isNaN(lon)) return new double[] {Double.NaN, Double.NaN};
		return new double[] {lat, lon};
	}

	public boolean isOnPlanet(double x, double z) {
		return !Double.isNaN(lonOf(x, z));
	}

	/**
	 * Local scale factors at a geographic position: {eastWestScale, northSouthScale, shearDegrees}.
	 * East-west scale is exactly 1. North-south scale along a meridian is
	 * sqrt(1 + (dLon * sin(phi))^2) where dLon is in radians.
	 */
	public double[] distortion(double lat, double lon) {
		double phi = Math.toRadians(lat);
		double dl = Math.toRadians(dLon(lon));
		double t = dl * Math.sin(phi);
		return new double[] {1.0, Math.sqrt(1 + t * t), Math.toDegrees(Math.atan(t))};
	}
}
