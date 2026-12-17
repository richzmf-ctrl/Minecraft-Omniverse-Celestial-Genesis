package com.zmftech.omniverse.core.witch;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.zmftech.omniverse.core.sky.Astronomy;

/** Real Moon phases and the Sun's solstices/equinoxes for the Ritual Calendar (astronomy, not magic). */
public final class LunarCalendar {
	private LunarCalendar() {
	}

	public static final String[] PHASES = {"New Moon", "Waxing Crescent", "First Quarter", "Waxing Gibbous", "Full Moon", "Waning Gibbous", "Last Quarter", "Waning Crescent"};

	/** Index 0..7 into {@link #PHASES}: principal phases occupy +-1.85 days around their exact moment. */
	public static int phaseIndex(Instant t) {
		double age = Astronomy.preciseMoonAge(t), m = Astronomy.SYNODIC_MONTH;
		double[] centers = {0, m / 4, m / 2, 3 * m / 4};
		for (int k = 0; k < 4; k++) {
			double d = Math.abs(age - centers[k]);
			d = Math.min(d, m - d);
			if (d <= 1.85) return k * 2;
		}
		if (age < m / 4) return 1;
		if (age < m / 2) return 3;
		if (age < 3 * m / 4) return 5;
		return 7;
	}

	public static String phase(Instant t) {
		return PHASES[phaseIndex(t)];
	}

	public record Event(Instant when, String name) {
	}

	/** Exact times of the next principal phases (new, first quarter, full, last quarter), found by bisection on moon age. */
	public static List<Event> nextPrincipalPhases(Instant from, int count) {
		List<Event> out = new ArrayList<>();
		double m = Astronomy.SYNODIC_MONTH;
		Instant t = from;
		while (out.size() < count) {
			double age = Astronomy.preciseMoonAge(t);
			int next = (int) Math.floor(age / (m / 4)) + 1;
			double target = (next % 4) * m / 4;
			double daysAhead = ((next * m / 4) - age);
			Instant guess = t.plusSeconds((long) (daysAhead * 86400));
			// refine around guess
			Instant lo = guess.minusSeconds(86400 * 2), hi = guess.plusSeconds(86400 * 2);
			for (int i = 0; i < 40; i++) {
				Instant mid = Instant.ofEpochMilli((lo.toEpochMilli() + hi.toEpochMilli()) / 2);
				double a = Astronomy.preciseMoonAge(mid);
				double diff = a - target;
				if (diff > m / 2) diff -= m;
				if (diff < -m / 2) diff += m;
				if (diff < 0) lo = mid;
				else hi = mid;
			}
			Instant exact = Instant.ofEpochMilli((lo.toEpochMilli() + hi.toEpochMilli()) / 2);
			out.add(new Event(exact, PHASES[(next % 4) * 2]));
			t = exact.plusSeconds(3600 * 6);
		}
		return out;
	}

	static double sunLon(Instant t) {
		return Astronomy.sun(Astronomy.julianDay(t))[0]; // right ascension equals ecliptic longitude at 0/90/180/270
	}

	/** Next solstices and equinoxes (within a few minutes). */
	public static List<Event> nextSeasons(Instant from, int count) {
		String[] names = {"March Equinox", "June Solstice", "September Equinox", "December Solstice"};
		List<Event> out = new ArrayList<>();
		Instant t = from;
		while (out.size() < count) {
			double l0 = sunLon(t);
			int q = (int) Math.floor(l0 / 90.0) + 1;
			double target = (q % 4) * 90.0;
			Instant lo = t, hi = t.plusSeconds(86400L * 100);
			for (int i = 0; i < 50; i++) {
				Instant mid = Instant.ofEpochMilli((lo.toEpochMilli() + hi.toEpochMilli()) / 2);
				double d = sunLon(mid) - target;
				double rel = ((sunLon(mid) - l0) % 360 + 360) % 360;
				double need = ((target - l0) % 360 + 360) % 360;
				if (rel < need) lo = mid;
				else hi = mid;
			}
			Instant exact = Instant.ofEpochMilli((lo.toEpochMilli() + hi.toEpochMilli()) / 2);
			out.add(new Event(exact, names[q % 4]));
			t = exact.plusSeconds(86400);
		}
		return out;
	}
}
