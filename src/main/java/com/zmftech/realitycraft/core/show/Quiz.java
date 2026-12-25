package com.zmftech.realitycraft.core.show;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;

/** Questions about what really happened this season. The right answer stays on the server. */
public final class Quiz {
	public record Question(String text, List<String> answers, int right) {
	}

	private Quiz() {
	}

	public static List<Question> make(Season s, int count, long seed) {
		Random r = new Random(seed);
		List<Question> all = new ArrayList<>();
		List<String> names = new ArrayList<>(), jobs = new ArrayList<>(), comps = new ArrayList<>();
		for (Guest g : s.cast) {
			names.add(g.name);
			if (!g.human) jobs.add(g.job);
		}
		for (Comp c : Comp.values()) comps.add(c.title);
		for (Season.Round o : s.rounds) {
			String w = o.week == 1 ? "in week 1" : "in week " + o.week;
			boolean once = s.rounds.stream().filter(q -> q.week == o.week).count() == 1;
			if (!once) continue;
			if (o.hoh >= 0) all.add(ask(r, "Who was Head of House " + w + "?", s.name(o.hoh), names));
			if (o.veto >= 0) all.add(ask(r, "Who won the veto " + w + "?", s.name(o.veto), names));
			if (o.out >= 0) all.add(ask(r, "Who was evicted " + w + "?", s.name(o.out), names));
			if (o.comp != null) all.add(ask(r, "Which competition decided the Head of House " + w + "?", o.comp.title, comps));
		}
		Collections.shuffle(all, r);
		if (all.size() > count - 2) all = new ArrayList<>(all.subList(0, count - 2));
		List<Guest> g = new ArrayList<>(s.cast);
		g.removeIf(q -> q.human);
		Collections.shuffle(g, r);
		for (Guest q : g) if (all.size() < count) all.add(ask(r, "What does " + q.name + " do for a living?", q.job, jobs));
		// a small cast can run out of facts
		for (Guest q : g) if (all.size() < count) all.add(ask(r, "Who works as a " + q.job + "?", q.name, names));
		Collections.shuffle(all, r);
		return all;
	}

	private static Question ask(Random r, String q, String right, List<String> pool) {
		List<String> p = new ArrayList<>(new LinkedHashSet<>(pool));
		p.remove(right);
		Collections.shuffle(p, r);
		List<String> a = new ArrayList<>(p.subList(0, Math.min(3, p.size())));
		a.add(right);
		Collections.shuffle(a, r);
		return new Question(q, a, a.indexOf(right));
	}
}
