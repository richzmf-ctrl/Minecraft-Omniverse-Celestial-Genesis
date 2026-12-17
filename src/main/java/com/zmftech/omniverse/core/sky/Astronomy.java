package com.zmftech.omniverse.core.sky;

import java.time.Instant;
import java.time.ZonedDateTime;

/**
 * Low-precision astronomy for the real-time sky and the Observatory (accuracy noted per method).
 * Algorithms: standard low-precision solar/lunar formulas (Astronomical Almanac style, ~0.01 deg sun, ~0.3-1 deg moon).
 */
public final class Astronomy {
	public static final double SYNODIC_MONTH = 29.530588853;
	/** Reference new moon: 2000-01-06 18:14 UTC (JD 2451550.26). */
	private static final double NEW_MOON_JD = 2451550.26;

	private Astronomy() {
	}

	public static double julianDay(Instant t) {
		return t.toEpochMilli() / 86_400_000.0 + 2440587.5;
	}

	/** Days since the last new moon, 0 .. 29.53. */
	public static double moonAge(Instant t) {
		double a = (julianDay(t) - NEW_MOON_JD) % SYNODIC_MONTH;
		return a < 0 ? a + SYNODIC_MONTH : a;
	}

	/**
	 * Moon-Sun elongation in ecliptic longitude, 0..360 (0 new, 180 full), using the main lunar perturbation
	 * terms (Meeus ch. 47 leading terms) — accurate to well under a degree, i.e. phase times within ~1 hour.
	 */
	public static double elongation(double jd) {
		double T = (jd - 2451545.0) / 36525.0;
		double Lp = norm(218.3164477 + 481267.88123421 * T);
		double D = Math.toRadians(norm(297.8501921 + 445267.1114034 * T));
		double M = Math.toRadians(norm(357.5291092 + 35999.0502909 * T));
		double Mp = Math.toRadians(norm(134.9633964 + 477198.8675055 * T));
		double F = Math.toRadians(norm(93.2720950 + 483202.0175233 * T));
		double lm = Lp + 6.288774 * Math.sin(Mp) + 1.274027 * Math.sin(2 * D - Mp) + 0.658314 * Math.sin(2 * D) + 0.213618 * Math.sin(2 * Mp)
				- 0.185116 * Math.sin(M) - 0.114332 * Math.sin(2 * F) + 0.058793 * Math.sin(2 * D - 2 * Mp) + 0.057066 * Math.sin(2 * D - M - Mp)
				+ 0.053322 * Math.sin(2 * D + Mp) + 0.045758 * Math.sin(2 * D - M) - 0.040923 * Math.sin(M - Mp) - 0.034720 * Math.sin(D) - 0.030383 * Math.sin(M + Mp);
		double L0 = 280.46646 + 36000.76983 * T;
		double ls = L0 + (1.914602 - 0.004817 * T) * Math.sin(M) + 0.019993 * Math.sin(2 * M);
		return norm(lm - ls);
	}

	/** Precise moon age in days from the elongation (0 new .. 29.53). */
	public static double preciseMoonAge(Instant t) {
		return elongation(julianDay(t)) / 360.0 * SYNODIC_MONTH;
	}

	/** Illuminated fraction 0..1. */
	public static double moonIllumination(Instant t) {
		return (1 - Math.cos(2 * Math.PI * moonAge(t) / SYNODIC_MONTH)) / 2;
	}

	/** Minecraft moon phase index: 0 full, 1 waning gibbous, ..., 4 new, ..., 7 waxing gibbous. */
	public static int minecraftMoonPhase(Instant t) {
		int k = (int) Math.round(moonAge(t) / SYNODIC_MONTH * 8) % 8; // 0 new .. 4 full
		return (k + 4) % 8;
	}

	/** Minecraft day-time matching the local clock (0 = 06:00, 6000 = noon) on a day whose moon phase matches reality. */
	public static long minecraftDayTime(ZonedDateTime now) {
		double hours = now.getHour() + now.getMinute() / 60.0 + now.getSecond() / 3600.0;
		long timeOfDay = (long) (((hours - 6 + 24) % 24) * 1000);
		int phase = minecraftMoonPhase(now.toInstant());
		long epochDays = now.toLocalDate().toEpochDay();
		long day = (epochDays / 8) * 8 + phase;
		return day * 24000L + timeOfDay;
	}

	/** Equatorial coordinates {ra (deg), dec (deg)} of the Sun. */
	public static double[] sun(double jd) {
		double n = jd - 2451545.0;
		double L = norm(280.460 + 0.9856474 * n), g = Math.toRadians(norm(357.528 + 0.9856003 * n));
		double lambda = Math.toRadians(L + 1.915 * Math.sin(g) + 0.020 * Math.sin(2 * g));
		double eps = Math.toRadians(23.439 - 0.0000004 * n);
		double ra = Math.toDegrees(Math.atan2(Math.cos(eps) * Math.sin(lambda), Math.cos(lambda)));
		double dec = Math.toDegrees(Math.asin(Math.sin(eps) * Math.sin(lambda)));
		return new double[] {norm(ra), dec};
	}

	/** Equatorial coordinates {ra, dec} of the Moon (low precision, ~1 deg). */
	public static double[] moon(double jd) {
		double T = (jd - 2451545.0) / 36525.0;
		double Lp = Math.toRadians(norm(218.316 + 481267.881 * T));
		double M = Math.toRadians(norm(134.963 + 477198.867 * T));
		double F = Math.toRadians(norm(93.272 + 483202.017 * T));
		double lambda = Lp + Math.toRadians(6.289) * Math.sin(M);
		double beta = Math.toRadians(5.128) * Math.sin(F);
		double eps = Math.toRadians(23.439);
		double x = Math.cos(beta) * Math.cos(lambda);
		double y = Math.cos(eps) * Math.cos(beta) * Math.sin(lambda) - Math.sin(eps) * Math.sin(beta);
		double z = Math.sin(eps) * Math.cos(beta) * Math.sin(lambda) + Math.cos(eps) * Math.sin(beta);
		return new double[] {norm(Math.toDegrees(Math.atan2(y, x))), Math.toDegrees(Math.asin(z))};
	}

	/** Local sidereal time in degrees. */
	public static double lst(double jd, double lonDeg) {
		double d = jd - 2451545.0;
		return norm(280.46061837 + 360.98564736629 * d + lonDeg);
	}

	/** Horizontal coordinates {altitude, azimuth (0 = north, 90 = east)} in degrees. */
	public static double[] horizontal(double raDeg, double decDeg, double latDeg, double lonDeg, double jd) {
		double H = Math.toRadians(norm(lst(jd, lonDeg) - raDeg));
		double phi = Math.toRadians(latDeg), dec = Math.toRadians(decDeg);
		double alt = Math.asin(Math.sin(phi) * Math.sin(dec) + Math.cos(phi) * Math.cos(dec) * Math.cos(H));
		double az = Math.atan2(-Math.sin(H) * Math.cos(dec), Math.cos(phi) * Math.sin(dec) - Math.sin(phi) * Math.cos(dec) * Math.cos(H));
		return new double[] {Math.toDegrees(alt), norm(Math.toDegrees(az))};
	}

	static double norm(double d) {
		d %= 360;
		return d < 0 ? d + 360 : d;
	}

	/** JPL "Approximate Positions of the Planets" (Standish), valid 1800-2050: a, e, I, L, varpi, Omega and rates per century. */
	public static final String[] PLANETS = {"Mercury", "Venus", "Mars", "Jupiter", "Saturn"};
	private static final double[][] EL = {
			{0.38709927, 0.20563593, 7.00497902, 252.25032350, 77.45779628, 48.33076593, 0.00000037, 0.00001906, -0.00594749, 149472.67411175, 0.16047689, -0.12534081},
			{0.72333566, 0.00677672, 3.39467605, 181.97909950, 131.60246718, 76.67984255, 0.00000390, -0.00004107, -0.00078890, 58517.81538729, 0.00268329, -0.27769418},
			{1.52371034, 0.09339410, 1.84969142, -4.55343205, -23.94362959, 49.55953891, 0.00001847, 0.00007882, -0.00813131, 19140.30268499, 0.44441088, -0.29257343},
			{5.20288700, 0.04838624, 1.30439695, 34.39644051, 14.72847983, 100.47390909, -0.00011607, -0.00013253, -0.00183714, 3034.74612775, 0.21252668, 0.20469106},
			{9.53667594, 0.05386179, 2.48599187, 49.95424423, 92.59887831, 113.66242448, -0.00125060, -0.00050991, 0.00193609, 1222.49362201, -0.41897216, -0.28867794}};
	private static final double[] EARTH = {1.00000261, 0.01671123, -0.00001531, 100.46457166, 102.93768193, 0.0, 0.00000562, -0.00004392, -0.01294668, 35999.37244981, 0.32327364, 0.0};

	/** Heliocentric ecliptic x,y,z (AU) from orbital elements. */
	static double[] helio(double[] e, double T) {
		double a = e[0] + e[6] * T, ec = e[1] + e[7] * T, I = Math.toRadians(e[2] + e[8] * T), L = e[3] + e[9] * T, w = e[4] + e[10] * T, O = e[5] + e[11] * T;
		double M = Math.toRadians(norm(L - w)), om = Math.toRadians(w - O), Om = Math.toRadians(O);
		double E = M;
		for (int i = 0; i < 12; i++) E = E - (E - ec * Math.sin(E) - M) / (1 - ec * Math.cos(E));
		double xp = a * (Math.cos(E) - ec), yp = a * Math.sqrt(1 - ec * ec) * Math.sin(E);
		double co = Math.cos(om), so = Math.sin(om), cO = Math.cos(Om), sO = Math.sin(Om), cI = Math.cos(I), sI = Math.sin(I);
		return new double[] {(co * cO - so * sO * cI) * xp + (-so * cO - co * sO * cI) * yp,
				(co * sO + so * cO * cI) * xp + (-so * sO + co * cO * cI) * yp,
				(so * sI) * xp + (co * sI) * yp};
	}

	/** Geocentric equatorial {ra, dec} of planet i (index into PLANETS). Accuracy ~ arc-minutes to ~1 deg. */
	public static double[] planet(int i, double jd) {
		double T = (jd - 2451545.0) / 36525.0;
		double[] p = helio(EL[i], T), e = helio(EARTH, T);
		double x = p[0] - e[0], y = p[1] - e[1], z = p[2] - e[2];
		double eps = Math.toRadians(23.43928);
		double ye = y * Math.cos(eps) - z * Math.sin(eps), ze = y * Math.sin(eps) + z * Math.cos(eps);
		return new double[] {norm(Math.toDegrees(Math.atan2(ye, x))), Math.toDegrees(Math.atan2(ze, Math.sqrt(x * x + ye * ye)))};
	}
}
