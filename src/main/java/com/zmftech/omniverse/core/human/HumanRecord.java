package com.zmftech.omniverse.core.human;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.zmftech.omniverse.core.util.Json;

/** One persistent fictional AI human (LivingHumanDNA V1). Survives unloading, travel and restarts. */
public final class HumanRecord {
	public UUID id = UUID.randomUUID();
	public String universe = "prime";
	public String first = "Alex", last = "Doe";
	public int age = 30;
	public String gender = "unspecified";
	public String personality = "friendly";
	public String interests = "";
	public String occupation = "";
	public String biography = "";
	public String skin = "steve";
	public double voicePitch = 1.0;
	public String relationship = "stranger";
	public int friendship = 0;
	public String origin = "generated"; // generated | created
	public long cell = Long.MIN_VALUE; // 256-block population cell for generated strangers
	public double homeX, homeY, homeZ;
	public double homeLat, homeLon;
	public final List<String> memories = new ArrayList<>();
	public final List<String> history = new ArrayList<>();
	public boolean muted;
	public long createdMillis = System.currentTimeMillis();
	public long lastSpokeMillis;

	public String name() {
		return first + " " + last;
	}

	public void remember(String m) {
		memories.add(m);
		while (memories.size() > 60) memories.remove(0);
	}

	public void addHistory(String line) {
		history.add(line);
		while (history.size() > 24) history.remove(0);
	}

	/** Relationship evolves with friendly conversation (stranger -> acquaintance -> friend -> close friend). */
	public void bump(int amount) {
		friendship += amount;
		if (relationship.equals("family") || relationship.startsWith("custom:")) return;
		relationship = friendship >= 40 ? "close friend" : friendship >= 15 ? "friend" : friendship >= 3 ? "acquaintance" : "stranger";
	}

	public Map<String, Object> toMap() {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("id", id.toString());
		m.put("universe", universe);
		m.put("first", first);
		m.put("last", last);
		m.put("age", age);
		m.put("gender", gender);
		m.put("personality", personality);
		m.put("interests", interests);
		m.put("occupation", occupation);
		m.put("biography", biography);
		m.put("skin", skin);
		m.put("voicePitch", voicePitch);
		m.put("relationship", relationship);
		m.put("friendship", friendship);
		m.put("origin", origin);
		m.put("cell", (double) cell);
		m.put("home", List.of(homeX, homeY, homeZ));
		m.put("homeGeo", List.of(homeLat, homeLon));
		m.put("memories", new ArrayList<Object>(memories));
		m.put("history", new ArrayList<Object>(history));
		m.put("muted", muted);
		m.put("created", createdMillis);
		return m;
	}

	public static HumanRecord fromMap(Map<String, Object> m) {
		HumanRecord h = new HumanRecord();
		h.id = UUID.fromString(Json.str(m.get("id"), UUID.randomUUID().toString()));
		h.universe = Json.str(m.get("universe"), "prime");
		h.first = Json.str(m.get("first"), h.first);
		h.last = Json.str(m.get("last"), h.last);
		h.age = (int) Json.num(m.get("age"), h.age);
		h.gender = Json.str(m.get("gender"), h.gender);
		h.personality = Json.str(m.get("personality"), h.personality);
		h.interests = Json.str(m.get("interests"), "");
		h.occupation = Json.str(m.get("occupation"), "");
		h.biography = Json.str(m.get("biography"), "");
		h.skin = Json.str(m.get("skin"), "steve");
		h.voicePitch = Json.num(m.get("voicePitch"), 1.0);
		h.relationship = Json.str(m.get("relationship"), "stranger");
		h.friendship = (int) Json.num(m.get("friendship"), 0);
		h.origin = Json.str(m.get("origin"), "generated");
		h.cell = (long) Json.num(m.get("cell"), Long.MIN_VALUE);
		List<Object> home = Json.arr(m.get("home"));
		if (home != null && home.size() == 3) {
			h.homeX = Json.num(home.get(0), 0);
			h.homeY = Json.num(home.get(1), 64);
			h.homeZ = Json.num(home.get(2), 0);
		}
		List<Object> geo = Json.arr(m.get("homeGeo"));
		if (geo != null && geo.size() == 2) {
			h.homeLat = Json.num(geo.get(0), 0);
			h.homeLon = Json.num(geo.get(1), 0);
		}
		List<Object> mem = Json.arr(m.get("memories"));
		if (mem != null) for (Object o : mem) h.memories.add(String.valueOf(o));
		List<Object> his = Json.arr(m.get("history"));
		if (his != null) for (Object o : his) h.history.add(String.valueOf(o));
		h.muted = Json.bool(m.get("muted"), false);
		h.createdMillis = (long) Json.num(m.get("created"), System.currentTimeMillis());
		return h;
	}
}
