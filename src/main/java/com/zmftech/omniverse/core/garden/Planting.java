package com.zmftech.omniverse.core.garden;

import java.util.LinkedHashMap;
import java.util.Map;

import com.zmftech.omniverse.core.util.Json;

/** Compact persistent record of one planted crop. Growth is computed from elapsed time, so the chunk can stay unloaded. */
public final class Planting {
	public String dim = "minecraft:overworld";
	public int x, y, z;
	public String plant;
	public String owner = "";
	public long plantedMillis;
	public long lastRealMillis;
	public long lastGameTime;
	public double progress; // 0..1, 1 = mature
	public double moisture = 0.6; // 0..1
	public double health = 1.0; // 0..1
	public boolean fertilized;
	public int harvests;

	public long key() {
		return key(x, y, z);
	}

	public static long key(int x, int y, int z) {
		return ((long) x & 0x3FFFFFF) << 38 | ((long) z & 0x3FFFFFF) << 12 | ((long) y & 0xFFF);
	}

	/** Crop block age 0..7 for the current progress. */
	public int age() {
		return (int) Math.max(0, Math.min(7, Math.floor(progress * 7.0 + 1e-9)));
	}

	public Map<String, Object> toMap() {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("dim", dim);
		m.put("x", x);
		m.put("y", y);
		m.put("z", z);
		m.put("plant", plant);
		m.put("owner", owner);
		m.put("planted", plantedMillis);
		m.put("lastReal", lastRealMillis);
		m.put("lastGame", lastGameTime);
		m.put("progress", progress);
		m.put("moisture", moisture);
		m.put("health", health);
		m.put("fertilized", fertilized);
		m.put("harvests", harvests);
		return m;
	}

	public static Planting fromMap(Map<String, Object> m) {
		Planting p = new Planting();
		p.dim = Json.str(m.get("dim"), p.dim);
		p.x = (int) Json.num(m.get("x"), 0);
		p.y = (int) Json.num(m.get("y"), 0);
		p.z = (int) Json.num(m.get("z"), 0);
		p.plant = Json.str(m.get("plant"), "basil");
		p.owner = Json.str(m.get("owner"), "");
		p.plantedMillis = (long) Json.num(m.get("planted"), 0);
		p.lastRealMillis = (long) Json.num(m.get("lastReal"), 0);
		p.lastGameTime = (long) Json.num(m.get("lastGame"), 0);
		p.progress = Json.num(m.get("progress"), 0);
		p.moisture = Json.num(m.get("moisture"), 0.6);
		p.health = Json.num(m.get("health"), 1);
		p.fertilized = Json.bool(m.get("fertilized"), false);
		p.harvests = (int) Json.num(m.get("harvests"), 0);
		return p;
	}
}
