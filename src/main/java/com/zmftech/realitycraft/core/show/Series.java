package com.zmftech.realitycraft.core.show;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.google.gson.Gson;

/** The franchise: the running season, every past season and the players who can return for an all-stars season. */
public final class Series {
	public static final class Past {
		public int number, size, votesFor, votesAgainst;
		public String title, winner, runnerUp, favourite;
		public boolean hosted, won;
	}

	public String title = "The ZMF House";
	public Season season;
	public List<Past> past = new ArrayList<>();
	public List<Guest> alumni = new ArrayList<>();

	private static final Gson GSON = new Gson();

	public int nextNumber() {
		return past.size() + 1;
	}

	/** Files the finished season once and remembers its best players. */
	public boolean archive() {
		if (season == null || season.phase != Season.Phase.FINISHED) return false;
		if (!past.isEmpty() && past.get(past.size() - 1).number == season.number) return false;
		Past p = new Past();
		p.number = season.number;
		p.title = season.title;
		p.size = season.cast.size();
		p.hosted = season.host;
		int w = season.winner();
		p.winner = season.name(w);
		p.won = !season.host && w == 0;
		for (Guest g : season.cast) if (g.status == Guest.Status.RUNNER_UP) p.runnerUp = g.name;
		p.favourite = season.name(season.favourite);
		for (int v : season.votes) if (v >= 0) {
			if (v == w) p.votesFor++;
			else p.votesAgainst++;
		}
		past.add(p);
		List<Guest> l = new ArrayList<>(season.cast);
		l.removeIf(g -> g.human);
		l.sort(Comparator.comparingInt(g -> g.place));
		for (int i = 0; i < Math.min(6, l.size()); i++) {
			Guest g = l.get(i);
			alumni.removeIf(o -> o.name.equalsIgnoreCase(g.name));
			alumni.add(0, g);
		}
		while (alumni.size() > 32) alumni.remove(alumni.size() - 1);
		return true;
	}

	public String save() {
		return GSON.toJson(this);
	}

	/** Never throws; anything unreadable gives a fresh series. */
	public static Series load(String json) {
		Series s = null;
		try {
			s = GSON.fromJson(json, Series.class);
		} catch (RuntimeException e) {
			// handled below
		}
		if (s == null) return new Series();
		if (s.past == null) s.past = new ArrayList<>();
		if (s.alumni == null) s.alumni = new ArrayList<>();
		s.title = Guest.cleanTitle(s.title, "The ZMF House");
		s.past.removeIf(p -> p == null || p.title == null || p.winner == null);
		s.alumni.removeIf(g -> g == null || g.name == null || g.type == null || com.zmftech.realitycraft.core.AvatarSpec.decode(g.avatar) == null);
		if (s.season != null) s.season = Season.check(s.season);
		return s;
	}
}
