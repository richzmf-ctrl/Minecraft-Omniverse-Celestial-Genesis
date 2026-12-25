package com.zmftech.realitycraft.core;

import java.time.DateTimeException;
import java.time.MonthDay;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Decides whether a wrapped present may be opened yet. Dates and time zone come from the server config. */
public enum GiftLock {
	NONE, CHRISTMAS_EVE, CHRISTMAS_DAY;

	/**
	 * A locked present opens on its day and stays openable for the rest of the season (until 31 January), so a gift can never be
	 * stuck for a year because its owner was away on the day.
	 */
	public boolean canOpen(ZonedDateTime now, MonthDay eve, MonthDay day) {
		if (this == NONE) return true;
		MonthDay today = MonthDay.from(now), from = this == CHRISTMAS_EVE ? eve : day;
		MonthDay end = MonthDay.of(1, 31);
		if (from.isAfter(end)) return !today.isBefore(from) || !today.isAfter(end);
		return !today.isBefore(from) && !today.isAfter(end);
	}

	public static ZoneId zone(String id) {
		try {
			return id == null || id.isBlank() || id.equalsIgnoreCase("system") ? ZoneId.systemDefault() : ZoneId.of(id);
		} catch (DateTimeException e) {
			return ZoneId.systemDefault();
		}
	}

	public static MonthDay day(String mmdd, MonthDay fallback) {
		try {
			return MonthDay.parse("--" + mmdd);
		} catch (DateTimeException e) {
			return fallback;
		}
	}

	public static GiftLock byOrdinal(int i) {
		return i < 0 || i > 2 ? NONE : values()[i];
	}
}
