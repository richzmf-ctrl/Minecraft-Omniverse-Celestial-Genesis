package com.zmftech.omniverse.core.witch;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.zmftech.omniverse.core.util.Json;

/**
 * A player-designed in-game spell (ZMF SpellCreator V1). Effects are fictional game mechanics mapped to
 * Minecraft effects; nothing here claims real-world supernatural power.
 */
public final class Spell {
	public enum Category { PROTECTION, LUCK, PROSPERITY, GARDEN_GROWTH, CONFIDENCE, CLEANSING, PEACEFUL_HOME, LIGHT, WEATHER, PLANT, WATER, ELEMENTAL, CUSTOM }

	public enum Effect {
		PROTECTION("Resistance (take less damage)"), LUCK("Luck (better loot)"), PROSPERITY("Hero of the Village (better trades)"),
		GARDEN_GROWTH("Your gardens within 16 blocks grow 25% closer to harvest"), CONFIDENCE("Strength and Speed"),
		CLEANSING("Removes all status effects"), PEACEFUL_HOME("Regeneration"), LIGHT("Night Vision and Glowing"),
		CLEAR_SKIES("Clears the weather"), SUMMON_RAIN("Starts rain (waters gardens)"), PLANT_GROWTH("Bone-meal effect around you"),
		WATER_BREATHING("Water Breathing and Dolphin's Grace"), FIRE_WARD("Fire Resistance"), SLOW_FALL("Slow Falling");

		public final String description;

		Effect(String d) {
			description = d;
		}
	}

	public enum Target { SELF, AREA }

	public enum Place { ANYWHERE, HOME, GARDEN, OUTDOORS, AT_NIGHT }

	public String id = "";
	public String name = "";
	public String description = "";
	public String intention = "";
	public Category category = Category.CUSTOM;
	public String folder = "General";
	/** item id -> count; consumed on cast. */
	public Map<String, Integer> ingredients = new LinkedHashMap<>();
	/** item ids that must be carried, not consumed (wand, candle ...). */
	public List<String> tools = new ArrayList<>();
	public String incantation = "";
	public int ritualSeconds = 0;
	public Place place = Place.ANYWHERE;
	/** -1 = any phase, else index into LunarCalendar.PHASES. */
	public int moonPhase = -1;
	public Target target = Target.SELF;
	public Effect effect = Effect.LUCK;
	public int effectSeconds = 120;
	public int cooldownSeconds = 60;
	public String particles = "enchant";
	public String sound = "amethyst";

	public static String normalize(String s) {
		return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N} ]", " ").replaceAll("\\s+", " ").trim();
	}

	/** Problems that block saving the spell; empty = valid. */
	public List<String> validate() {
		List<String> e = new ArrayList<>();
		if (name.isBlank() || name.length() > 48) e.add("Name must be 1-48 characters.");
		String inc = normalize(incantation);
		if (inc.length() < 3 || inc.length() > 160) e.add("Incantation must be 3-160 letters.");
		if (inc.split(" ").length < 2) e.add("Use at least two words so normal chat doesn't cast it by accident.");
		if (effectSeconds < 5 || effectSeconds > 1800) e.add("Effect duration must be 5-1800 seconds.");
		if (cooldownSeconds < 10 || cooldownSeconds > 86400) e.add("Cooldown must be 10 seconds to 24 hours.");
		if (ritualSeconds < 0 || ritualSeconds > 600) e.add("Ritual duration must be 0-600 seconds.");
		if (moonPhase < -1 || moonPhase > 7) e.add("Moon phase is out of range.");
		for (Map.Entry<String, Integer> i : ingredients.entrySet()) if (i.getValue() < 1 || i.getValue() > 64 || !i.getKey().contains(":")) e.add("Bad ingredient " + i.getKey());
		if (ingredients.size() > 9) e.add("At most 9 ingredients.");
		return e;
	}

	/**
	 * How well spoken/typed text matches this incantation, 0..1. Tolerant of speech-recognition slips:
	 * word-level overlap (Jaccard), with an exact normalized match scoring 1.
	 */
	public double match(String said) {
		String a = normalize(incantation), b = normalize(said);
		if (a.isEmpty() || b.isEmpty()) return 0;
		if (a.equals(b) || b.contains(a)) return 1;
		java.util.Set<String> x = new java.util.HashSet<>(List.of(a.split(" "))), y = new java.util.HashSet<>(List.of(b.split(" ")));
		java.util.Set<String> inter = new java.util.HashSet<>(x);
		inter.retainAll(y);
		java.util.Set<String> uni = new java.util.HashSet<>(x);
		uni.addAll(y);
		return uni.isEmpty() ? 0 : inter.size() / (double) uni.size();
	}

	/** Fictional lunar modifier: x1.5 duration in the preferred phase, x0.75 outside it, x1 if no preference or disabled. */
	public double moonFactor(int currentPhase, boolean enabled) {
		if (!enabled || moonPhase < 0) return 1;
		return currentPhase == moonPhase ? 1.5 : 0.75;
	}

	public Map<String, Object> toMap() {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("id", id);
		m.put("name", name);
		m.put("description", description);
		m.put("intention", intention);
		m.put("category", category.name());
		m.put("folder", folder);
		m.put("ingredients", new LinkedHashMap<String, Object>(ingredients));
		m.put("tools", new ArrayList<Object>(tools));
		m.put("incantation", incantation);
		m.put("ritualSeconds", ritualSeconds);
		m.put("place", place.name());
		m.put("moonPhase", moonPhase);
		m.put("target", target.name());
		m.put("effect", effect.name());
		m.put("effectSeconds", effectSeconds);
		m.put("cooldownSeconds", cooldownSeconds);
		m.put("particles", particles);
		m.put("sound", sound);
		return m;
	}

	static <E extends Enum<E>> E en(Class<E> c, Object v, E d) {
		try {
			return v == null ? d : Enum.valueOf(c, String.valueOf(v));
		} catch (IllegalArgumentException e) {
			return d;
		}
	}

	public static Spell fromMap(Map<String, Object> m) {
		Spell s = new Spell();
		s.id = Json.str(m.get("id"), "");
		s.name = Json.str(m.get("name"), "");
		s.description = Json.str(m.get("description"), "");
		s.intention = Json.str(m.get("intention"), "");
		s.category = en(Category.class, m.get("category"), Category.CUSTOM);
		s.folder = Json.str(m.get("folder"), "General");
		Map<String, Object> ing = Json.obj(m.get("ingredients"));
		if (ing != null) ing.forEach((k, v) -> s.ingredients.put(k, (int) Json.num(v, 1)));
		List<Object> t = Json.arr(m.get("tools"));
		if (t != null) for (Object o : t) s.tools.add(String.valueOf(o));
		s.incantation = Json.str(m.get("incantation"), "");
		s.ritualSeconds = (int) Json.num(m.get("ritualSeconds"), 0);
		s.place = en(Place.class, m.get("place"), Place.ANYWHERE);
		s.moonPhase = (int) Json.num(m.get("moonPhase"), -1);
		s.target = en(Target.class, m.get("target"), Target.SELF);
		s.effect = en(Effect.class, m.get("effect"), Effect.LUCK);
		s.effectSeconds = (int) Json.num(m.get("effectSeconds"), 120);
		s.cooldownSeconds = (int) Json.num(m.get("cooldownSeconds"), 60);
		s.particles = Json.str(m.get("particles"), "enchant");
		s.sound = Json.str(m.get("sound"), "amethyst");
		return s;
	}

	/** A copy suitable as a starter spell. */
	public static Spell starter(String name, Category cat, Effect effect, String incantation, Map<String, Integer> ingredients, int moonPhase) {
		Spell s = new Spell();
		s.id = normalize(name).replace(' ', '_');
		s.name = name;
		s.category = cat;
		s.effect = effect;
		s.incantation = incantation;
		s.ingredients.putAll(ingredients);
		s.tools.add("zmf_omniverse:wooden_wand");
		s.moonPhase = moonPhase;
		s.description = "Starter spell (fictional game effect: " + effect.description + ").";
		s.folder = "Starter spells";
		return s;
	}

	public static List<Spell> starters() {
		String ns = "zmf_omniverse:";
		return List.of(
				starter("Garden Blessing", Category.GARDEN_GROWTH, Effect.GARDEN_GROWTH, "green leaves grow strong", Map.of(ns + "garden_blessing_blend", 1), 3),
				starter("Hearth Protection", Category.PROTECTION, Effect.PROTECTION, "by hearth and stone I am kept safe", Map.of(ns + "dried_rosemary", 1, "minecraft:candle", 1), -1),
				starter("Moonlit Clarity", Category.LIGHT, Effect.LIGHT, "silver moon light my way", Map.of(ns + "dried_lavender", 1), 4),
				starter("Sunlit Courage", Category.CONFIDENCE, Effect.CONFIDENCE, "sun and thyme make me bold", Map.of(ns + "courage_blend", 1), -1),
				starter("Summer Rain", Category.WEATHER, Effect.SUMMON_RAIN, "clouds gather rain fall softly", Map.of(ns + "dried_chamomile", 1, "minecraft:water_bucket", 1), -1));
	}
}
