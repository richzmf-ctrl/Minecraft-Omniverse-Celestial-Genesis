package com.zmftech.omniverse.core.geo;

/**
 * Maps real elevation (metres relative to mean sea level) to Minecraft Y and back.
 *
 * The Omniverse Earth dimension spans Y = -2032 .. 2031 (the maximum height Minecraft
 * 26.4 allows: 4064 blocks). Sea level is Y = 63 so oceans feel familiar.
 *
 * <pre>
 *   elevation range            mapping                       example
 *   -200 m .. +1200 m          1 block = 1 m  (true scale)   Williamson NY ~ 120 m  -> Y 183
 *   +1200 m .. +8849 m         compressed x0.0950            Everest 8849 m          -> Y 1990
 *   -200 m .. -11000 m         compressed x0.1718            Challenger Deep -10935 m -> Y -1981
 * </pre>
 *
 * Everything people normally walk on (99 % of populated land) is true 1:1 vertical scale.
 * High mountains and the deep ocean are vertically compressed because Minecraft cannot
 * represent 19.8 km of relief. This is documented in docs/PROJECTION_AND_TOLERANCES.md.
 */
public final class VerticalScale {
	public static final int MIN_Y = -2032;
	public static final int HEIGHT = 4064;
	public static final int MAX_Y = MIN_Y + HEIGHT - 1; // 2031
	public static final int SEA_LEVEL_Y = 63;

	public static final double LAND_TRUE_LIMIT = 1200.0;
	public static final double SEA_TRUE_LIMIT = -200.0;
	public static final double LAND_K = (1990.0 - (SEA_LEVEL_Y + LAND_TRUE_LIMIT)) / (8849.0 - LAND_TRUE_LIMIT);
	public static final double SEA_K = ((SEA_LEVEL_Y + SEA_TRUE_LIMIT) - (-1992.0)) / (11000.0 + SEA_TRUE_LIMIT);

	private VerticalScale() {
	}

	public static double toY(double elevation) {
		double y;
		if (elevation > LAND_TRUE_LIMIT) y = SEA_LEVEL_Y + LAND_TRUE_LIMIT + (elevation - LAND_TRUE_LIMIT) * LAND_K;
		else if (elevation < SEA_TRUE_LIMIT) y = SEA_LEVEL_Y + SEA_TRUE_LIMIT + (elevation - SEA_TRUE_LIMIT) * SEA_K;
		else y = SEA_LEVEL_Y + elevation;
		return Math.max(MIN_Y + 40, Math.min(MAX_Y - 32, y));
	}

	public static double toElevation(double y) {
		double top = SEA_LEVEL_Y + LAND_TRUE_LIMIT;
		double bottom = SEA_LEVEL_Y + SEA_TRUE_LIMIT;
		if (y > top) return LAND_TRUE_LIMIT + (y - top) / LAND_K;
		if (y < bottom) return SEA_TRUE_LIMIT + (y - bottom) / SEA_K;
		return y - SEA_LEVEL_Y;
	}

	/** True when this elevation is represented at 1 block = 1 m vertically. */
	public static boolean isTrueScale(double elevation) {
		return elevation >= SEA_TRUE_LIMIT && elevation <= LAND_TRUE_LIMIT;
	}
}
