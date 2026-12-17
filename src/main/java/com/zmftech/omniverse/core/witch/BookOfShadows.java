package com.zmftech.omniverse.core.witch;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.zmftech.omniverse.core.util.Json;
import com.zmftech.omniverse.core.util.JsonFile;

/** A player's Book of Shadows: spells, journal, discovered herbs, lunar notes, casting history. One file per player. */
public final class BookOfShadows {
	public final Path file;
	public final List<Spell> spells = new ArrayList<>();
	public final List<String> journal = new ArrayList<>();
	public final List<String> herbs = new ArrayList<>();
	public final List<String> lunarNotes = new ArrayList<>();
	public final List<String> history = new ArrayList<>();
	public final Map<String, Long> cooldownUntil = new LinkedHashMap<>();

	public BookOfShadows(Path file) {
		this.file = file;
		Map<String, Object> m = Json.obj(JsonFile.read(file));
		if (m == null) {
			spells.addAll(Spell.starters());
			journal.add("This Book of Shadows belongs to an in-game character. Spells here are fictional game mechanics.");
			return;
		}
		List<Object> s = Json.arr(m.get("spells"));
		if (s != null) for (Object o : s) spells.add(Spell.fromMap(Json.obj(o)));
		strings(m.get("journal"), journal);
		strings(m.get("herbs"), herbs);
		strings(m.get("lunarNotes"), lunarNotes);
		strings(m.get("history"), history);
		Map<String, Object> cd = Json.obj(m.get("cooldownUntil"));
		if (cd != null) cd.forEach((k, v) -> cooldownUntil.put(k, (long) Json.num(v, 0)));
	}

	static void strings(Object o, List<String> into) {
		List<Object> l = Json.arr(o);
		if (l != null) for (Object x : l) into.add(String.valueOf(x));
	}

	public Spell byId(String id) {
		for (Spell s : spells) if (s.id.equals(id)) return s;
		return null;
	}

	/** The best-matching spell for spoken/typed words, or null if none scores at least {@code threshold}. */
	public Spell matchIncantation(String said, double threshold) {
		Spell best = null;
		double bs = threshold;
		for (Spell s : spells) {
			double m = s.match(said);
			if (m >= bs) {
				bs = m;
				best = s;
			}
		}
		return best;
	}

	public void addSpell(Spell s) {
		if (s.id.isBlank()) s.id = Spell.normalize(s.name).replace(' ', '_');
		String base = s.id;
		int n = 2;
		while (byId(s.id) != null && byId(s.id) != s) s.id = base + "_" + n++;
		if (!spells.contains(s)) spells.add(s);
	}

	public void log(String entry, List<String> list, int max) {
		list.add(entry);
		while (list.size() > max) list.remove(0);
	}

	public void save() {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("version", 1);
		List<Object> s = new ArrayList<>();
		for (Spell x : spells) s.add(x.toMap());
		m.put("spells", s);
		m.put("journal", new ArrayList<Object>(journal));
		m.put("herbs", new ArrayList<Object>(herbs));
		m.put("lunarNotes", new ArrayList<Object>(lunarNotes));
		m.put("history", new ArrayList<Object>(history));
		m.put("cooldownUntil", new LinkedHashMap<String, Object>(cooldownUntil));
		JsonFile.write(file, m);
	}
}
