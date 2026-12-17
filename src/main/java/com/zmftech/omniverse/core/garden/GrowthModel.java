package com.zmftech.omniverse.core.garden;

import com.zmftech.omniverse.core.data.OmniConfig.GrowthMode;

/**
 * BotanicalDNA growth: deterministic, elapsed-time based (works for unloaded gardens).
 * <ul>
 * <li>REAL_TIME — the plant's real days to first harvest (basil ~60 real days).</li>
 * <li>MINECRAFT — 1 Minecraft day (20 real minutes) stands for 15 real days (basil: 4 Minecraft days).</li>
 * <li>ACCELERATED — MINECRAFT speed times the configured multiplier.</li>
 * <li>CELESTIAL — fictional rapid growth: any plant matures in about 2 real minutes.</li>
 * </ul>
 * Moisture and sunlight scale the rate; moisture dries out over time and is restored by watering or rain.
 */
public final class GrowthModel {
	private GrowthModel() {
	}

	public static final double REAL_DAYS_PER_MC_DAY = 15.0;
	public static final double CELESTIAL_SECONDS = 120.0;

	/** Growth "days" that passed, in units of the plant's real growing days. */
	public static double plantDays(GrowthMode mode, double multiplier, long realMillis, long gameTicks) {
		double realDays = realMillis / 86_400_000.0, mcDays = gameTicks / 24_000.0;
		return switch (mode) {
			case REAL_TIME -> realDays;
			case MINECRAFT -> mcDays * REAL_DAYS_PER_MC_DAY;
			case ACCELERATED -> mcDays * REAL_DAYS_PER_MC_DAY * Math.max(1, multiplier);
			case CELESTIAL -> -1; // handled separately
		};
	}

	/**
	 * Advances a planting. {@code skyLight} 0..15 at the plant; {@code raining} restores moisture.
	 * Returns true if the visible stage changed.
	 */
	public static boolean advance(Planting p, BotanyCatalog.Herb herb, GrowthMode mode, double multiplier, long nowMillis, long gameTime, int skyLight, boolean raining) {
		long dReal = Math.max(0, nowMillis - p.lastRealMillis), dGame = Math.max(0, gameTime - p.lastGameTime);
		if (p.lastRealMillis == 0) dReal = 0;
		if (p.lastGameTime == 0) dGame = 0;
		p.lastRealMillis = nowMillis;
		p.lastGameTime = gameTime;
		int before = p.age();
		double days = herb == null ? 70 : herb.realDaysToHarvest();
		double rate = rate(p, herb, skyLight);
		double step;
		double elapsedPlantDays;
		if (mode == GrowthMode.CELESTIAL) {
			step = dReal / 1000.0 / CELESTIAL_SECONDS;
			elapsedPlantDays = step * days;
		} else {
			elapsedPlantDays = plantDays(mode, multiplier, dReal, dGame);
			step = elapsedPlantDays / days;
		}
		if (p.progress < 1) p.progress = Math.min(1, p.progress + step * rate);
		// moisture: rain fills; otherwise dries ~0.25 per plant-week
		if (raining) p.moisture = 1;
		else p.moisture = Math.max(0, p.moisture - elapsedPlantDays / 28.0);
		double need = herb == null ? 0.5 : herb.water();
		if (p.moisture < need * 0.25) p.health = Math.max(0.2, p.health - elapsedPlantDays / 60.0);
		else p.health = Math.min(1, p.health + elapsedPlantDays / 30.0);
		return p.age() != before;
	}

	/** Growth rate multiplier 0.15..1.25 from moisture, light, health and compost. */
	public static double rate(Planting p, BotanyCatalog.Herb herb, int skyLight) {
		double need = herb == null ? 0.5 : herb.water();
		double water = Math.max(0.15, Math.min(1, p.moisture / Math.max(0.05, need)));
		boolean full = herb == null || "FULL".equals(herb.sun());
		double light = skyLight >= (full ? 12 : 8) ? 1 : skyLight >= 6 ? 0.6 : 0.25;
		double r = water * light * (0.5 + 0.5 * p.health) * (p.fertilized ? 1.25 : 1);
		return Math.max(0.05, Math.min(1.25, r));
	}

	/** Human-readable estimate of time remaining at the current rate. */
	public static String remaining(Planting p, BotanyCatalog.Herb herb, GrowthMode mode, double multiplier, int skyLight) {
		if (p.progress >= 1) return "ready to harvest";
		double days = (herb == null ? 70 : herb.realDaysToHarvest()) * (1 - p.progress) / rate(p, herb, skyLight);
		return switch (mode) {
			case REAL_TIME -> String.format(java.util.Locale.ROOT, "about %.0f real days", days);
			case MINECRAFT -> String.format(java.util.Locale.ROOT, "about %.1f Minecraft days", days / REAL_DAYS_PER_MC_DAY);
			case ACCELERATED -> String.format(java.util.Locale.ROOT, "about %.1f Minecraft days", days / REAL_DAYS_PER_MC_DAY / Math.max(1, multiplier));
			case CELESTIAL -> String.format(java.util.Locale.ROOT, "about %.0f seconds", CELESTIAL_SECONDS * (1 - p.progress) / rate(p, herb, skyLight));
		};
	}
}
