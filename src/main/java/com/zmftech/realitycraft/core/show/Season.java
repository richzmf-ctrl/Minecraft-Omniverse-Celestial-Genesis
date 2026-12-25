package com.zmftech.realitycraft.core.show;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * The rules of one season: a cast lives together, competes for power, nominates, votes and finally crowns a winner. AI houseguests
 * decide from their personality, relationships, pacts and how dangerous somebody looks. The class never asks for input by itself:
 * {@link #need()} says what the person in front of the screen has to decide, and {@link #advance()} plays the next step.
 */
public final class Season {
	public enum Phase {
		PREMIERE("Move-in day"), HOH_COMP("Head of House competition"), NOMINATE("Nominations"), VETO_COMP("Veto competition"), VETO_MEETING("Veto meeting"), CAMPAIGN("Campaigning"), EVICTION("Live eviction"),
		FINAL_COMP("Final competition"), FINAL_EVICT("The last eviction"), JURY("Jury vote"), FINISHED("Season over");

		public final String title;

		Phase(String t) {
			title = t;
		}
	}

	public enum Need { NONE, COMP, NOMINATE, VETO_USE, REPLACEMENT, VOTE, TIE, FINAL_EVICT, SPEECH, JURY_VOTE, HOST_VOTE }

	public enum Kind { NEWS, COMP, HOUSE, DIARY, VOTE }

	public enum Talk { CHAT, DEEP_TALK, PACT, ASK_TARGET, ASK_VOTE, CAMPAIGN, RUMOR, ARGUE }

	public enum Stir { RUMOR, DATE, MISSION }

	public enum Twist { DOUBLE_EVICTION, THIRD_NOMINEE, IMMUNITY, HOST_VOTE, COMEBACK }

	public static final class Entry {
		public int week;
		public Kind kind;
		public String text;
		/** Speaker for diary lines, otherwise -1. */
		public int who = -1;
	}

	/** A secret alliance. */
	public static final class Pact {
		public String name;
		public List<Integer> members = new ArrayList<>();
	}

	/** What happened in one round, used for recaps and quiz questions. */
	public static final class Round {
		public int week, hoh = -1, veto = -1, out = -1, votesFor, votesAgainst;
		public Comp comp;
	}

	public static final int MIN = 6, MAX = 16, MAX_LOG = 400;
	private static final String[] PACT_NAMES = {"The Night Shift", "The Pantry", "Team Pajama", "The Quiet Ones", "Pinky Promise", "The Coffee Club", "Three Blind Mice", "The Backyard Bunch", "The Snack Pact", "Room Service", "The Long Game", "Lights Out"};

	public String title = "";
	public int number = 1, difficulty = 1, jurySize = 5;
	/** True when the person hosts and every houseguest is played by the computer. */
	public boolean host, twists;
	public List<Guest> cast = new ArrayList<>();
	/** rel[a][b]: how a feels about b, -100..100. */
	public int[][] rel, push;
	public List<Pact> pacts = new ArrayList<>();
	public Phase phase = Phase.PREMIERE;
	public int week = 1, hoh = -1, lastHoh = -1, veto = -1, immune = -1, saved = -1, energy = 4, speech = -1;
	public List<Integer> nominees = new ArrayList<>(), players = new ArrayList<>();
	public boolean vetoUsed, replacementDue, fast, doubleNight, thirdNominee, hostVote, comebackUsed, tie;
	public Comp comp;
	public float[] scores = {};
	public int[] votes = {};
	public List<Entry> log = new ArrayList<>();
	public List<Round> rounds = new ArrayList<>();
	public int favourite = -1;
	long seed;
	int step;
	private transient Random rnd;

	private Season() {
	}

	private Random r() {
		// every step has its own generator so that a loaded season continues exactly like an unsaved one
		if (rnd == null) rnd = new Random(seed * 1_000_003L + step);
		return rnd;
	}

	private void next() {
		step++;
		rnd = null;
	}

	/** @param human the person's houseguest, or null to host */
	public static Season create(String title, int number, int size, Guest human, List<Guest> returning, boolean twists, int difficulty, long seed) {
		Season s = new Season();
		s.title = Guest.cleanTitle(title, "The ZMF House");
		s.number = Math.max(1, number);
		s.host = human == null;
		s.twists = twists;
		s.difficulty = Math.max(0, Math.min(2, difficulty));
		s.seed = seed;
		size = Math.max(MIN, Math.min(MAX, size));
		Set<String> taken = new HashSet<>();
		if (human != null) {
			human.human = true;
			s.cast.add(human);
			taken.add(human.name.toLowerCase(java.util.Locale.ROOT));
		}
		if (returning != null) for (Guest g : returning) {
			if (s.cast.size() >= size || !taken.add(g.name.toLowerCase(java.util.Locale.ROOT))) continue;
			Guest c = new Guest();
			c.name = g.name;
			c.job = g.job;
			c.avatar = g.avatar;
			c.type = g.type;
			c.loyal = g.loyal;
			c.strategic = Math.min(10, g.strategic + 1);
			c.social = g.social;
			c.physical = g.physical;
			c.mental = g.mental;
			c.seasons = g.seasons + 1;
			s.cast.add(c);
		}
		while (s.cast.size() < size) s.cast.add(Names.make(s.r(), taken));
		s.jurySize = size >= 11 ? 7 : size >= 8 ? 5 : 3;
		int n = s.cast.size();
		s.rel = new int[n][n];
		s.push = new int[n][n];
		for (int a = 0; a < n; a++) for (int b = 0; b < n; b++) if (a != b) s.rel[a][b] = s.r().nextInt(31) - 10 + s.cast.get(b).social;
		s.add(Kind.NEWS, "Season " + s.number + " of " + s.title + " begins. " + n + " houseguests move in.", -1);
		return s;
	}

	// ---- small helpers ----

	public Guest guest(int i) {
		return cast.get(i);
	}

	public String name(int i) {
		return i < 0 || i >= cast.size() ? "nobody" : cast.get(i).name;
	}

	/** Index of the person's own houseguest, or -1 for a host. */
	public int me() {
		return host ? -1 : 0;
	}

	public boolean meIn() {
		return !host && cast.get(0).in();
	}

	public List<Integer> house() {
		List<Integer> l = new ArrayList<>();
		for (int i = 0; i < cast.size(); i++) if (cast.get(i).in()) l.add(i);
		return l;
	}

	public List<Integer> jury() {
		List<Integer> l = new ArrayList<>();
		for (int i = 0; i < cast.size(); i++) if (cast.get(i).status == Guest.Status.JURY) l.add(i);
		return l;
	}

	private void add(Kind k, String text, int who) {
		Entry e = new Entry();
		e.week = week;
		e.kind = k;
		e.text = text;
		e.who = who;
		log.add(e);
		if (log.size() > MAX_LOG) log.remove(0);
	}

	private void diary(int who, String topic, int a, int b) {
		if (who == me()) return;
		String t = "";
		for (int k = 0; k < 5; k++) {
			t = Lines.diary(cast.get(who), topic, name(a), name(b), r());
			String u = t;
			if (log.subList(Math.max(0, log.size() - 25), log.size()).stream().noneMatch(e -> e.text.equals(u))) break;
		}
		add(Kind.DIARY, t, who);
	}

	private void feel(int a, int b, int d) {
		if (a != b && a >= 0 && b >= 0) rel[a][b] = Math.max(-100, Math.min(100, rel[a][b] + d));
	}

	private void both(int a, int b, int d) {
		feel(a, b, d);
		feel(b, a, d);
	}

	public boolean allied(int a, int b) {
		for (Pact p : pacts) if (p.members.contains(a) && p.members.contains(b)) return true;
		return false;
	}

	private int threat(int g) {
		int t = cast.get(g).threat(), n = 0, sum = 0;
		for (int o : house()) if (o != g) {
			sum += rel[o][g];
			n++;
		}
		return t + (n == 0 ? 0 : sum / n / 3);
	}

	/** How much {@code who} wants {@code target} gone. */
	private float wants(int who, int target) {
		Guest g = cast.get(who);
		float w = -rel[who][target] + threat(target) * g.strategic / 11f + push[who][target] + (r().nextFloat() - .5f) * (g.type == Guest.Type.WILDCARD ? 60 : 22);
		if (allied(who, target)) w -= 18 + g.loyal * 6;
		if (difficulty == 2 && target == me()) w += 8;
		if (difficulty == 0 && target == me()) w -= 12;
		return w;
	}

	private int worst(int who, List<Integer> from) {
		int best = -1;
		float bw = -1e9f;
		for (int t : from) {
			float w = wants(who, t);
			if (w > bw) {
				bw = w;
				best = t;
			}
		}
		return best;
	}

	private String names(List<Integer> l) {
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < l.size(); i++) b.append(i == 0 ? "" : i == l.size() - 1 ? " and " : ", ").append(name(l.get(i)));
		return b.toString();
	}

	private List<Integer> nominable() {
		List<Integer> l = house();
		l.remove((Integer) hoh);
		l.removeAll(nominees);
		if (immune >= 0 && l.size() > 2) l.remove((Integer) immune);
		return l;
	}

	public int nomineeCount() {
		return thirdNominee && house().size() >= 6 ? 3 : 2;
	}

	// ---- what the person has to do ----

	public Need need() {
		int me = me();
		boolean in = meIn();
		return switch (phase) {
		case HOH_COMP, VETO_COMP, FINAL_COMP -> in && players.contains(me) ? Need.COMP : Need.NONE;
		case NOMINATE -> in && hoh == me ? Need.NOMINATE : Need.NONE;
		case VETO_MEETING -> replacementDue ? (in && hoh == me ? Need.REPLACEMENT : Need.NONE) : in && veto == me ? Need.VETO_USE : Need.NONE;
		case EVICTION -> tie ? (in && hoh == me ? Need.TIE : Need.NONE) : in && hoh != me && !nominees.contains(me) ? Need.VOTE : host && hostVote ? Need.HOST_VOTE : Need.NONE;
		case FINAL_EVICT -> in && hoh == me ? Need.FINAL_EVICT : Need.NONE;
		case JURY -> in && speech < 0 ? Need.SPEECH : !host && cast.get(0).status == Guest.Status.JURY ? Need.JURY_VOTE : Need.NONE;
		default -> Need.NONE;
		};
	}

	/** Houseguests the current decision may pick from. */
	public List<Integer> options() {
		return switch (need()) {
		case NOMINATE, REPLACEMENT -> replacementDue ? replacements() : nominable();
		case VETO_USE, VOTE, TIE, HOST_VOTE -> new ArrayList<>(nominees);
		case FINAL_EVICT -> {
			List<Integer> l = house();
			l.remove((Integer) hoh);
			yield l;
		}
		case JURY_VOTE -> house();
		default -> new ArrayList<>();
		};
	}

	private List<Integer> replacements() {
		List<Integer> l = nominable();
		l.remove((Integer) veto);
		l.remove((Integer) saved);
		return l;
	}

	// ---- playing on ----

	/** Plays the next step. Does nothing while a decision is still open. */
	public boolean advance() {
		if (need() != Need.NONE) return false;
		next();
		switch (phase) {
		case PREMIERE -> startHoh();
		case HOH_COMP, VETO_COMP, FINAL_COMP -> finishComp(-1);
		case NOMINATE -> {
			List<Integer> from = nominable(), picks = new ArrayList<>();
			while (picks.size() < nomineeCount() && !from.isEmpty()) {
				int t = worst(hoh, from);
				picks.add(t);
				from.remove((Integer) t);
			}
			nominate(picks);
		}
		case VETO_MEETING -> {
			if (replacementDue) replace(worst(hoh, replacements()));
			else useVeto(aiVeto());
		}
		case CAMPAIGN -> {
			houseLife(3);
			phase = Phase.EVICTION;
			for (int n : nominees) if (n != me()) add(Kind.VOTE, name(n) + ": \"" + Lines.plea(cast.get(n), r()) + "\"", n);
		}
		case EVICTION -> {
			if (tie) breakTie(worst(hoh, nominees));
			else vote(-1);
		}
		case FINAL_EVICT -> {
			List<Integer> l = house();
			l.remove((Integer) hoh);
			// strategic players take the one they can beat, loyal ones take a friend
			Guest g = cast.get(hoh);
			int a = l.get(0), b = l.get(1);
			float wa = juryAppeal(a) * g.strategic - rel[hoh][a] * g.loyal * .5f, wb = juryAppeal(b) * g.strategic - rel[hoh][b] * g.loyal * .5f;
			finalEvict(wa > wb ? a : b);
		}
		case JURY -> juryVote(-1);
		case FINISHED -> {
			return false;
		}
		}
		return true;
	}

	/** Carries out the person's decision. Returns false when it is not allowed. */
	public boolean decide(int a, int b, int c) {
		List<Integer> ok = options();
		switch (need()) {
		case NOMINATE -> {
			List<Integer> l = new ArrayList<>(List.of(a, b));
			if (nomineeCount() == 3) l.add(c);
			if (new HashSet<>(l).size() != l.size() || !ok.containsAll(l)) return false;
			next();
			nominate(l);
		}
		case VETO_USE -> {
			if (a >= 0 && !ok.contains(a)) return false;
			if (a >= 0 && replacementsAfter(a) == 0) return false;
			next();
			useVeto(a);
		}
		case REPLACEMENT -> {
			if (!ok.contains(a)) return false;
			next();
			replace(a);
		}
		case VOTE, HOST_VOTE -> {
			if (!ok.contains(a)) return false;
			next();
			vote(a);
		}
		case TIE -> {
			if (!ok.contains(a)) return false;
			next();
			breakTie(a);
		}
		case FINAL_EVICT -> {
			if (!ok.contains(a)) return false;
			next();
			finalEvict(a);
		}
		case SPEECH -> {
			if (a < 0 || a > 2) return false;
			speech = a;
		}
		case JURY_VOTE -> {
			if (!ok.contains(a)) return false;
			next();
			juryVote(a);
		}
		default -> {
			return false;
		}
		}
		return true;
	}

	/** Ends the current competition with the person's score. */
	public boolean compete(float score) {
		if (need() != Need.COMP || Float.isNaN(score)) return false;
		next();
		finishComp(Math.max(0, Math.min(100, score)));
		return true;
	}

	// ---- competitions ----

	private void startHoh() {
		hoh = -1;
		veto = -1;
		immune = -1;
		saved = -1;
		nominees.clear();
		vetoUsed = replacementDue = tie = false;
		votes = new int[0];
		for (int[] p : push) Arrays.fill(p, 0);
		List<Integer> in = house();
		if (in.size() <= 3) {
			phase = Phase.FINAL_COMP;
			players = in;
		} else {
			phase = Phase.HOH_COMP;
			if (lastHoh >= 0) in.remove((Integer) lastHoh);
			players = in;
			if (twists && !host) randomTwist();
		}
		pickComp(null);
	}

	private void randomTwist() {
		if (week < 2 || fast) return;
		int k = r().nextInt(9), n = house().size();
		if (k == 0 && n >= 7) twist(Twist.DOUBLE_EVICTION, -1);
		else if (k == 1 && n >= 7) twist(Twist.THIRD_NOMINEE, -1);
		else if (k == 2 && n >= 6 && !comebackUsed) twist(Twist.COMEBACK, -1);
	}

	/** Chooses a competition (null = surprise) and secretly settles how well every computer player will do. */
	public void pickComp(Comp want) {
		Comp old = comp;
		if (want != null) comp = want;
		else do comp = Comp.values()[r().nextInt(Comp.values().length)];
		while (comp == old);
		scores = new float[players.size()];
		for (int i = 0; i < scores.length; i++) {
			Guest g = cast.get(players.get(i));
			float skill = g.physical * comp.physical + g.mental * (1 - comp.physical);
			scores[i] = g.human ? 0 : Math.max(2, Math.min(97, 36 + difficulty * 7 + (skill - 5) * 5.5f + (float) r().nextGaussian() * 15));
		}
	}

	private void finishComp(float mine) {
		int best = 0;
		for (int i = 0; i < scores.length; i++) {
			if (cast.get(players.get(i)).human && mine >= 0) scores[i] = mine;
			if (scores[i] > scores[best] || scores[i] == scores[best] && cast.get(players.get(i)).human) best = i;
		}
		int w = players.get(best);
		Guest g = cast.get(w);
		add(Kind.COMP, g.name + " wins " + comp.title + "!", w);
		if (phase == Phase.VETO_COMP) {
			veto = w;
			g.vetoWins++;
			round().veto = w;
			add(Kind.NEWS, g.name + " holds the power of veto.", w);
			diary(w, "veto", -1, -1);
			houseLife(1);
			phase = Phase.VETO_MEETING;
			energy = 3;
			return;
		}
		hoh = w;
		g.hohWins++;
		Round o = new Round();
		o.week = week;
		o.hoh = w;
		o.comp = comp;
		rounds.add(o);
		if (phase == Phase.FINAL_COMP) {
			add(Kind.NEWS, g.name + " wins the final competition and chooses who sits next to them at the end.", w);
			phase = Phase.FINAL_EVICT;
			return;
		}
		add(Kind.NEWS, g.name + " is the new Head of House.", w);
		diary(w, "hoh", -1, -1);
		houseLife(fast ? 0 : 2);
		phase = Phase.NOMINATE;
		energy = fast ? 0 : 4;
	}

	private Round round() {
		return rounds.get(rounds.size() - 1);
	}

	// ---- ceremonies ----

	private void nominate(List<Integer> l) {
		nominees = new ArrayList<>(l);
		add(Kind.NEWS, name(hoh) + " nominates " + names(l) + ".", hoh);
		for (int n : l) {
			cast.get(n).nominated++;
			feel(n, hoh, -(allied(n, hoh) ? 55 : 30));
			if (n != me()) diary(n, "nominated", hoh, -1);
		}
		diary(hoh, "nominate", l.get(0), l.get(1));
		players = new ArrayList<>(l);
		players.add(hoh);
		List<Integer> rest = house();
		rest.removeAll(players);
		java.util.Collections.shuffle(rest, r());
		while (players.size() < 6 && !rest.isEmpty()) players.add(rest.remove(0));
		houseLife(1);
		phase = Phase.VETO_COMP;
		energy = fast ? 0 : 3;
		pickComp(null);
	}

	private int replacementsAfter(int saved) {
		List<Integer> l = house();
		l.remove((Integer) hoh);
		l.removeAll(nominees);
		l.remove((Integer) veto);
		if (immune >= 0 && l.size() > 1) l.remove((Integer) immune);
		return l.size();
	}

	private int aiVeto() {
		if (nominees.contains(veto)) return replacementsAfter(veto) > 0 ? veto : -1;
		int best = -1, bw = 38;
		for (int n : nominees) {
			int w = rel[veto][n] + (allied(veto, n) ? 12 + cast.get(veto).loyal * 3 : -15);
			if (w > bw && replacementsAfter(n) > 0) {
				bw = w;
				best = n;
			}
		}
		return best;
	}

	private void useVeto(int who) {
		saved = who;
		if (saved < 0) {
			add(Kind.NEWS, name(veto) + " does not use the veto. Nominations stay the same.", veto);
			for (int n : nominees) if (n != veto) feel(n, veto, -8);
			toCampaign();
			return;
		}
		vetoUsed = true;
		nominees.remove((Integer) saved);
		add(Kind.NEWS, saved == veto ? name(veto) + " uses the veto to come off the block." : name(veto) + " uses the veto on " + name(saved) + ".", veto);
		if (saved != veto) {
			feel(saved, veto, 45);
			feel(hoh, veto, -12);
		}
		replacementDue = true;
	}

	private void replace(int n) {
		nominees.add(n);
		replacementDue = false;
		cast.get(n).nominated++;
		feel(n, hoh, -(allied(n, hoh) ? 60 : 35));
		add(Kind.NEWS, name(hoh) + " names " + name(n) + " as the replacement nominee.", hoh);
		diary(n, "nominated", hoh, -1);
		toCampaign();
	}

	private void toCampaign() {
		houseLife(1);
		if (fast) {
			phase = Phase.EVICTION;
			energy = 0;
		} else {
			phase = Phase.CAMPAIGN;
			energy = 6;
		}
	}

	private void vote(int mine) {
		List<Integer> voters = house();
		voters.remove((Integer) hoh);
		voters.removeAll(nominees);
		votes = new int[cast.size()];
		Arrays.fill(votes, -1);
		int[] count = new int[cast.size()];
		for (int v : voters) {
			votes[v] = v == me() ? mine : worst(v, nominees);
			count[votes[v]]++;
		}
		// some people would rather be on the winning side
		int lead = lead(count);
		for (int v : voters) if (v != me() && votes[v] != lead && cast.get(v).strategic + cast.get(v).loyal < 11 && r().nextInt(3) == 0) {
			count[votes[v]]--;
			votes[v] = lead;
			count[lead]++;
		}
		if (host && hostVote && mine >= 0) {
			count[mine]++;
			add(Kind.VOTE, "The host's vote goes to evicting " + name(mine) + ".", -1);
		}
		hostVote = false;
		lead = lead(count);
		List<Integer> top = new ArrayList<>();
		for (int n : nominees) if (count[n] == count[lead]) top.add(n);
		int total = 0;
		for (int n : nominees) total += count[n];
		round().votesFor = count[lead];
		round().votesAgainst = total - count[lead];
		if (top.size() > 1) {
			nominees = top;
			tie = true;
			add(Kind.VOTE, "The vote is tied! " + name(hoh) + " has to break it.", hoh);
			return;
		}
		add(Kind.VOTE, "By a vote of " + round().votesFor + " to " + round().votesAgainst + "...", -1);
		evict(lead);
	}

	private int lead(int[] count) {
		int l = nominees.get(0);
		for (int n : nominees) if (count[n] > count[l]) l = n;
		return l;
	}

	private void breakTie(int n) {
		tie = false;
		feel(n, hoh, -40);
		evict(n);
	}

	private void leave(int n) {
		int p = house().size();
		Guest g = cast.get(n);
		g.place = p;
		g.status = p <= jurySize + 2 ? Guest.Status.JURY : Guest.Status.OUT;
		round().out = n;
		add(Kind.NEWS, g.name + " has been evicted" + (g.status == Guest.Status.JURY ? " and joins the jury." : "."), n);
		diary(n, "evicted", hoh, -1);
		for (Pact q : pacts) q.members.remove((Integer) n);
		pacts.removeIf(q -> q.members.size() < 2);
	}

	private void evict(int n) {
		for (int v = 0; v < votes.length; v++) if (votes[v] == n) feel(n, v, allied(n, v) ? -45 : -18);
		leave(n);
		lastHoh = hoh;
		thirdNominee = false;
		boolean again = doubleNight;
		doubleNight = false;
		if (again) {
			fast = true;
			add(Kind.NEWS, "It is a double eviction night! The house plays another full round right now.", -1);
		} else {
			fast = false;
			week++;
		}
		houseLife(again ? 0 : 3);
		energy = 4;
		startHoh();
	}

	private void finalEvict(int n) {
		feel(n, hoh, allied(n, hoh) ? -50 : -25);
		add(Kind.NEWS, name(hoh) + " evicts " + name(n) + " in third place.", hoh);
		leave(n);
		phase = Phase.JURY;
		nominees = house();
		add(Kind.NEWS, names(nominees) + " face the jury.", -1);
	}

	private float juryAppeal(int f) {
		float s = 0;
		int n = 0;
		for (int j : jury()) {
			s += rel[j][f];
			n++;
		}
		return (n == 0 ? 0 : s / n) + (cast.get(f).hohWins + cast.get(f).vetoWins) * 6 + cast.get(f).social * 2;
	}

	private void juryVote(int mine) {
		int a = nominees.get(0), b = nominees.get(1), va = 0, vb = 0;
		votes = new int[cast.size()];
		Arrays.fill(votes, -1);
		for (int j : jury()) {
			Guest g = cast.get(j);
			float d = 0;
			for (int f : new int[]{a, b}) {
				Guest q = cast.get(f);
				float w = rel[j][f] + (q.hohWins + q.vetoWins) * (2 + g.strategic * .8f) + q.social * 2 + (r().nextFloat() - .5f) * 24;
				if (f == me() && speech >= 0) w += speech == 0 ? (g.loyal - 4) * 4 : speech == 1 ? (g.strategic - 4) * 4 : (g.social - 4) * 4;
				d += f == a ? w : -w;
			}
			votes[j] = j == me() ? mine : d >= 0 ? a : b;
			if (votes[j] == a) va++;
			else vb++;
			add(Kind.VOTE, name(j) + " votes for " + name(votes[j]) + ".", j);
		}
		int w = va >= vb ? a : b, l = w == a ? b : a;
		cast.get(w).status = Guest.Status.WINNER;
		cast.get(w).place = 1;
		cast.get(l).status = Guest.Status.RUNNER_UP;
		cast.get(l).place = 2;
		add(Kind.NEWS, "By a vote of " + Math.max(va, vb) + " to " + Math.min(va, vb) + ", " + name(w) + " wins season " + number + " of " + title + "!", w);
		diary(w, "winner", -1, -1);
		int best = -1, bs = Integer.MIN_VALUE;
		for (int i = 0; i < cast.size(); i++) if (i != w) {
			int s = 0;
			for (int o = 0; o < cast.size(); o++) s += rel[o][i];
			if (s > bs) {
				bs = s;
				best = i;
			}
		}
		favourite = best;
		add(Kind.NEWS, name(best) + " is the fan favourite.", best);
		phase = Phase.FINISHED;
	}

	// ---- life in the house ----

	private void houseLife(int amount) {
		List<Integer> in = house();
		if (in.size() < 3) return;
		int shown = 0;
		for (int k = 0; k < amount * in.size(); k++) {
			int a = in.get(r().nextInt(in.size())), b = in.get(r().nextInt(in.size()));
			if (a == b || a == me() || b == me()) continue;
			Guest g = cast.get(a), h = cast.get(b);
			int mood = rel[a][b] / 9 + g.social + h.social - 9 + r().nextInt(17) - 8;
			both(a, b, mood > 9 ? 7 : mood > 0 ? 4 : mood > -6 ? -3 : -11);
			boolean tell = shown < 2 && r().nextInt(4) == 0;
			if (mood <= -6 && tell) {
				shown++;
				add(Kind.HOUSE, Lines.fill(Lines.say(r(), "{a} and {b} argue about the dishes. It is not about the dishes.", "{a} calls out {b} in the kitchen, and the whole house goes quiet.", "{b} walks out of the room when {a} walks in."), g.name, h.name), a);
			} else if (mood > 9 && tell) {
				shown++;
				add(Kind.HOUSE, Lines.fill(Lines.say(r(), "{a} and {b} talk under the tree until three in the morning.", "{a} teaches {b} a card trick. They laugh a lot.", "{a} and {b} cook together and burn everything."), g.name, h.name), a);
			}
			if (rel[a][b] > 34 && rel[b][a] > 34 && !allied(a, b) && r().nextInt(12) < g.strategic) join(a, b);
		}
		if (amount > 0 && r().nextBoolean()) {
			int a = in.get(r().nextInt(in.size())), b = in.get(r().nextInt(in.size()));
			if (a != b && a != me()) diary(a, "house", b, -1);
		}
	}

	private void join(int a, int b) {
		for (Pact p : pacts) if (p.members.size() < 4 && (p.members.contains(a) || p.members.contains(b))) {
			int x = p.members.contains(a) ? b : a;
			boolean fits = true;
			for (int m : p.members) if (rel[m][x] < 15) fits = false;
			if (fits) {
				p.members.add(x);
				return;
			}
		}
		if (pacts.size() >= 6) return;
		Pact p = new Pact();
		p.name = PACT_NAMES[Math.floorMod((int) seed + rounds.size() * 5 + pacts.size() * 7, PACT_NAMES.length)];
		p.members.add(a);
		p.members.add(b);
		pacts.add(p);
	}

	// ---- the person's own social game ----

	/** @return what the houseguest answers, or null when the action is not possible now */
	public String talk(Talk what, int g, int about) {
		int me = me();
		if (!meIn() || g < 0 || g >= cast.size() || g == me || !cast.get(g).in() || phase == Phase.FINISHED) return null;
		boolean needs = what == Talk.CAMPAIGN || what == Talk.RUMOR;
		if (needs && (about < 0 || about >= cast.size() || about == g || about == me || !cast.get(about).in())) return null;
		if (what == Talk.CAMPAIGN && !nominees.contains(about)) return null;
		if (energy <= 0) return "Let's talk later. The cameras want us in the living room.";
		energy--;
		next();
		Guest q = cast.get(g);
		int f = rel[g][me];
		switch (what) {
		case CHAT -> {
			both(g, me, 3 + r().nextInt(5));
			return Lines.chat(q, f, r());
		}
		case DEEP_TALK -> {
			if (f < -20) {
				feel(g, me, 2);
				return "I'm not ready to open up to you. Maybe one day.";
			}
			boolean good = r().nextInt(10) < 4 + q.social / 2;
			both(g, me, good ? 13 : -4);
			return good ? Lines.say(r(), "I've never told anybody in here that. Thank you for listening.", "You get it. You really get it.") : "Wow. That is... a lot. I need some air.";
		}
		case PACT -> {
			if (allied(g, me)) return "We already have each other's backs. Don't say it out loud!";
			if (f + q.strategic * 2 + r().nextInt(24) > 44) {
				join(me, g);
				if (allied(g, me)) {
					both(g, me, 14);
					String n = pacts.stream().filter(p -> p.members.contains(me) && p.members.contains(g)).findFirst().get().name;
					return "I was hoping you'd ask. From now on we are \"" + n + "\". Nobody hears that name.";
				}
				both(g, me, 5);
				return "I'd love to, but too many people are already watching us.";
			}
			feel(g, me, -2);
			return f < 0 ? "With you? No. Sorry. But no." : "I like you. I just don't know you well enough yet.";
		}
		case ASK_TARGET -> {
			List<Integer> l = house();
			l.remove((Integer) g);
			int t = worst(g, l);
			if (t == me) return f > 10 ? "Honestly? People keep saying your name. Watch yourself." : "I'd rather not say. To your face, anyway.";
			if (f < 0 || r().nextInt(10) >= 3 + q.loyal / 2 + (allied(g, me) ? 4 : 0)) {
				int fake = l.get(r().nextInt(l.size()));
				return fake == me ? "Me? I'm just taking it day by day." : "I guess " + name(fake) + "? I haven't really thought about it.";
			}
			return name(t) + ". And if you repeat that, I'll deny it.";
		}
		case ASK_VOTE -> {
			if (nominees.isEmpty()) return "Nobody is on the block yet. Ask me when it matters.";
			if (g == hoh) return "I'm Head of House. I only vote if there's a tie.";
			if (nominees.contains(g)) return "Me? I'm voting to stay in this house!";
			int t = worst(g, nominees);
			if (t == me && f < 25) return "You've got nothing to worry about. Probably.";
			return t == me ? "I'll be honest with you. Right now, it's you. Change my mind." : "I'm leaning towards sending " + name(t) + " home.";
		}
		case CAMPAIGN -> {
			boolean ok = f + q.social * 2 + (allied(g, me) ? 30 : 0) + r().nextInt(40) > 32;
			push[g][about] += ok ? 34 : -6;
			feel(g, me, ok ? 2 : -4);
			return ok ? "You make a good point about " + name(about) + ". I'll remember that when I vote." : "Don't tell me how to vote. I decide that by myself.";
		}
		case RUMOR -> {
			boolean ok = f + 20 - q.mental * 3 + r().nextInt(50) > 18;
			if (ok) {
				feel(g, about, -24);
				return name(about) + " said that? About me? Oh, that changes things.";
			}
			feel(g, me, -16);
			feel(about, me, -12);
			return "Funny. I just asked " + name(about) + ", and that's not what I heard.";
		}
		default -> {
			both(g, me, -22);
			for (int o : house()) if (o != g && o != me) feel(o, me, rel[o][g] < -10 ? 5 : -3);
			add(Kind.HOUSE, name(me) + " and " + q.name + " have it out in front of everybody.", me);
			return q.type == Guest.Type.VILLAIN ? "Finally! Somebody with a backbone. I still want you out." : "Are you serious right now? In front of the whole house?";
		}
		}
	}

	// ---- the host's tools ----

	public boolean mayTwist(Twist t) {
		int n = house().size();
		if (phase == Phase.FINISHED || n <= 3 || phase == Phase.JURY) return false;
		return switch (t) {
		case DOUBLE_EVICTION -> n >= 6 && !doubleNight && !fast;
		case THIRD_NOMINEE -> n >= 6 && !thirdNominee && (phase == Phase.PREMIERE || phase == Phase.HOH_COMP || phase == Phase.NOMINATE);
		case IMMUNITY -> n >= 6 && immune < 0 && phase == Phase.NOMINATE;
		case HOST_VOTE -> host && !hostVote && (phase == Phase.VETO_MEETING || phase == Phase.CAMPAIGN || phase == Phase.EVICTION && !tie);
		case COMEBACK -> !comebackUsed && n < cast.size() && n >= 4 && phase == Phase.HOH_COMP;
		};
	}

	public boolean twist(Twist t, int g) {
		if (!mayTwist(t)) return false;
		switch (t) {
		case DOUBLE_EVICTION -> {
			doubleNight = true;
			add(Kind.NEWS, "Twist: two houseguests leave on the next eviction night.", -1);
		}
		case THIRD_NOMINEE -> {
			thirdNominee = true;
			add(Kind.NEWS, "Twist: the Head of House has to nominate three people this week.", -1);
		}
		case IMMUNITY -> {
			if (g < 0 || g >= cast.size() || !cast.get(g).in() || g == hoh) return false;
			immune = g;
			add(Kind.NEWS, "Twist: " + name(g) + " cannot be nominated this week.", g);
		}
		case HOST_VOTE -> {
			hostVote = true;
			add(Kind.NEWS, "Twist: the host gets a vote at this eviction.", -1);
		}
		case COMEBACK -> {
			int best = -1;
			float bs = -1;
			for (int i = 0; i < cast.size(); i++) if (!cast.get(i).in() && i != me()) {
				float s = (g == i ? 1000 : 0) + cast.get(i).physical + cast.get(i).mental + r().nextFloat() * 12;
				if (s > bs) {
					bs = s;
					best = i;
				}
			}
			if (best < 0) return false;
			comebackUsed = true;
			// everybody who left later moves one place down the final list
			int old = cast.get(best).place;
			for (Guest q : cast) if (!q.in() && q.place < old) {
				q.place++;
				q.status = q.place <= jurySize + 2 ? Guest.Status.JURY : Guest.Status.OUT;
			}
			cast.get(best).status = Guest.Status.IN;
			cast.get(best).place = 0;
			players.add(best);
			pickComp(comp);
			add(Kind.NEWS, "Twist: " + name(best) + " wins a way back into the house!", best);
		}
		}
		return true;
	}

	public String stir(Stir s, int a, int b) {
		if (!host || energy <= 0 || a < 0 || a >= cast.size() || !cast.get(a).in() || phase == Phase.FINISHED) return null;
		if (s != Stir.MISSION && (b < 0 || b >= cast.size() || a == b || !cast.get(b).in())) return null;
		energy--;
		next();
		String t;
		switch (s) {
		case RUMOR -> {
			feel(a, b, -28);
			t = "A note under the pillow tells " + name(a) + " that " + name(b) + " has been talking.";
		}
		case DATE -> {
			both(a, b, rel[a][b] < -50 ? 8 : 24);
			t = name(a) + " and " + name(b) + " win a private candlelight dinner.";
		}
		default -> {
			boolean ok = r().nextInt(12) < cast.get(a).social + 1;
			for (int o : house()) if (o != a) feel(o, a, ok ? 6 : -7);
			t = ok ? name(a) + " completes a secret mission, and the whole house gets a pizza party." : name(a) + " gets caught in the middle of a secret mission. Awkward.";
		}
		}
		add(Kind.HOUSE, t, a);
		return t;
	}

	/** What the host reads out loud next. */
	public String cue() {
		return switch (phase) {
		case PREMIERE -> "Good evening! I'm your host. Tonight, " + cast.size() + " strangers move into " + title + ". Houseguests, come on in!";
		case HOH_COMP -> "Houseguests, it's time to find a new Head of House. Tonight's competition is " + comp.title + ".";
		case NOMINATE -> name(hoh) + ", as Head of House you must now nominate " + (nomineeCount() == 3 ? "three" : "two") + " people for eviction.";
		case VETO_COMP -> "Six players, one veto. " + names(players) + ", get ready for " + comp.title + ".";
		case VETO_MEETING -> replacementDue ? name(hoh) + ", please name a replacement." : name(veto) + ", will you use the power of veto?";
		case CAMPAIGN -> names(nominees) + ", you have one last evening to win your votes.";
		case EVICTION -> tie ? "We have a tie. " + name(hoh) + ", the decision is yours." : "The time has come. One by one, you will vote to evict.";
		case FINAL_COMP -> "Three houseguests are left. This is the last competition of the season.";
		case FINAL_EVICT -> name(hoh) + ", who do you want to sit next to at the end?";
		case JURY -> "Jurors, welcome back. You now decide who wins " + title + ".";
		case FINISHED -> "Congratulations, " + name(winner()) + "! You are the winner of season " + number + ". From all of us here: good night!";
		};
	}

	/** Winner's index, or -1. */
	public int winner() {
		for (int i = 0; i < cast.size(); i++) if (cast.get(i).status == Guest.Status.WINNER) return i;
		return -1;
	}

	/** Repairs or rejects data from a file. Returns null when it cannot be trusted. */
	public static Season check(Season s) {
		try {
			int n = s.cast.size();
			if (n < MIN || n > MAX || s.rel.length != n || s.push.length != n || s.phase == null || s.title == null) return null;
			for (int i = 0; i < n; i++) {
				Guest g = s.cast.get(i);
				if (s.rel[i].length != n || s.push[i].length != n || g.type == null || g.status == null || g.name == null || com.zmftech.realitycraft.core.AvatarSpec.decode(g.avatar) == null) return null;
				g.name = Guest.cleanName(g.name, "Guest " + (i + 1));
			}
			for (List<Integer> l : List.of(s.nominees, s.players)) for (int i : l) if (i < 0 || i >= n) return null;
			for (int i : new int[]{s.hoh, s.lastHoh, s.veto, s.immune, s.saved}) if (i < -1 || i >= n) return null;
			if (s.scores.length != s.players.size() && (s.phase == Phase.HOH_COMP || s.phase == Phase.VETO_COMP || s.phase == Phase.FINAL_COMP)) return null;
			if (s.phase != Phase.PREMIERE && s.phase != Phase.FINISHED && s.comp == null) return null;
			s.pacts.removeIf(p -> p == null || p.name == null || p.members.stream().anyMatch(i -> i < 0 || i >= n));
			s.log.removeIf(e -> e == null || e.text == null || e.kind == null);
			s.need();
			s.cue();
			return s;
		} catch (RuntimeException e) {
			return null;
		}
	}
}
