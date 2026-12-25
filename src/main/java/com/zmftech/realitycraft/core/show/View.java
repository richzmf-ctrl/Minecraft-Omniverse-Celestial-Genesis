package com.zmftech.realitycraft.core.show;

import java.util.ArrayList;
import java.util.List;

/** What the screen may know. Secrets such as other people's votes and pacts stay on the server. */
public final class View {
	public static final class Card {
		public String name, job, avatar, type;
		public Guest.Status status;
		/** -2 (hates you) .. 2 (loves you); only in compete mode. */
		public int place, mood, hohWins, vetoWins, seasons;
		public boolean ally, human;
	}

	public boolean active, host, onSet, live, fast;
	public String title = "", seriesTitle = "", phase = "", cue = "", comp = "", compRules = "";
	public Season.Need need = Season.Need.NONE;
	public Season.Phase step = Season.Phase.PREMIERE;
	public int number, week, energy, me = -1, hoh = -1, veto = -1, immune = -1, nominate = 2, compIndex = -1, difficulty = 1;
	public boolean compWorld, compPhase, canSkip;
	public List<Card> cast = new ArrayList<>();
	public List<Integer> nominees = new ArrayList<>(), players = new ArrayList<>(), options = new ArrayList<>();
	public List<Season.Entry> log = new ArrayList<>();
	public List<String> pacts = new ArrayList<>();
	public List<Integer> twists = new ArrayList<>();
	public List<Series.Past> past = new ArrayList<>();
	public int alumni;
	/** Host only: rel[a][b]. */
	public int[][] rel;

	public static View of(Series s, boolean onSet, boolean live) {
		View v = new View();
		v.seriesTitle = s.title;
		v.past = s.past;
		v.alumni = s.alumni.size();
		v.onSet = onSet;
		v.live = live;
		v.number = s.nextNumber();
		Season q = s.season;
		if (q == null) return v;
		v.active = true;
		v.host = q.host;
		v.title = q.title;
		v.number = q.number;
		v.week = q.week;
		v.step = q.phase;
		v.phase = q.phase.title;
		v.cue = q.cue();
		v.need = q.need();
		v.energy = q.energy;
		v.me = q.me();
		v.hoh = q.hoh;
		v.veto = q.veto;
		v.immune = q.immune;
		v.fast = q.fast;
		v.difficulty = q.difficulty;
		v.nominate = q.nomineeCount();
		v.nominees = q.nominees;
		v.options = q.options();
		v.compPhase = q.phase == Season.Phase.HOH_COMP || q.phase == Season.Phase.VETO_COMP || q.phase == Season.Phase.FINAL_COMP;
		if (v.compPhase) {
			v.players = q.players;
			v.comp = q.comp.title;
			v.compRules = q.comp.rules;
			v.compWorld = q.comp.world;
			v.compIndex = q.comp.ordinal();
		}
		for (Season.Twist t : Season.Twist.values()) if (q.host && q.mayTwist(t)) v.twists.add(t.ordinal());
		for (Season.Pact p : q.pacts) if (q.host || p.members.contains(q.me())) {
			StringBuilder b = new StringBuilder(p.name).append(": ");
			for (int i = 0; i < p.members.size(); i++) b.append(i == 0 ? "" : ", ").append(q.name(p.members.get(i)));
			v.pacts.add(b.toString());
		}
		int n = q.log.size();
		v.log = new ArrayList<>(q.log.subList(Math.max(0, n - 80), n));
		for (int i = 0; i < q.cast.size(); i++) {
			Guest g = q.cast.get(i);
			Card c = new Card();
			c.name = g.name;
			c.job = g.job;
			c.avatar = g.avatar;
			c.status = g.status;
			c.place = g.place;
			c.hohWins = g.hohWins;
			c.vetoWins = g.vetoWins;
			c.seasons = g.seasons;
			c.human = g.human;
			c.type = q.host || q.phase == Season.Phase.FINISHED || g.human ? g.type.title : "";
			if (!q.host && i != 0) {
				int f = q.rel[i][0];
				c.mood = f > 45 ? 2 : f > 12 ? 1 : f > -12 ? 0 : f > -45 ? -1 : -2;
				c.ally = q.allied(i, 0);
			}
			v.cast.add(c);
		}
		if (q.host) v.rel = q.rel;
		return v;
	}
}
