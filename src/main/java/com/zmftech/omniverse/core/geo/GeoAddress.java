package com.zmftech.omniverse.core.geo;

import java.util.Locale;

/**
 * Persistent geographic address for any valid latitude/longitude on Earth.
 *
 * Format: {@code omniverse:prime/universe:local/earth/2026/q:<quadkey>} where the quadkey is
 * a 24-level quadtree key (~2.4 m cells at the equator). The same coordinate always yields the
 * same address, independent of the Minecraft world's projection origin, so addresses survive
 * across worlds, realms and future Multiverse copies of Earth.
 *
 * The spatial hierarchy prefix (omniverse / multiverse / universe / planet) is the hook for the
 * future UniverseDNA / RealmDNA / MultiverseDNA systems (see docs/FUTURE_EXPANSION.md).
 */
public record GeoAddress(String reality, String planet, int year, String quadkey) {
	public static final int LEVELS = 24;

	public static GeoAddress of(double lat, double lon) {
		return of("prime", "earth", 2026, lat, lon);
	}

	public static GeoAddress of(String reality, String planet, int year, double lat, double lon) {
		if (Double.isNaN(lat) || Double.isNaN(lon) || lat < -90 || lat > 90) throw new IllegalArgumentException("invalid coordinate");
		// Equirectangular quadtree over the full sphere (covers the poles, unlike Web Mercator).
		double u = (GeoProjection.wrapLon(lon) + 180.0) / 360.0;
		double v = (90.0 - lat) / 180.0;
		StringBuilder q = new StringBuilder(LEVELS);
		for (int i = 0; i < LEVELS; i++) {
			int d = 0;
			u *= 2;
			v *= 2;
			if (u >= 1) {
				d |= 1;
				u -= 1;
			}
			if (v >= 1) {
				d |= 2;
				v -= 1;
			}
			q.append((char) ('0' + d));
		}
		return new GeoAddress(reality, planet, year, q.toString());
	}

	/** Centre of the addressed cell: {lat, lon}. */
	public double[] center() {
		double u = 0, v = 0, size = 1;
		for (int i = 0; i < quadkey.length(); i++) {
			size /= 2;
			int d = quadkey.charAt(i) - '0';
			if ((d & 1) != 0) u += size;
			if ((d & 2) != 0) v += size;
		}
		u += size / 2;
		v += size / 2;
		return new double[] {90.0 - v * 180.0, u * 360.0 - 180.0};
	}

	public String region(int level) {
		return quadkey.substring(0, Math.min(level, quadkey.length()));
	}

	@Override
	public String toString() {
		return String.format(Locale.ROOT, "omniverse:prime/universe:local/%s:%s/%d/q:%s", planet, reality, year, quadkey);
	}
}
