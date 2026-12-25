package com.zmftech.realitycraft.core.show;

/** One member of the cast. Plain data so that a season can be saved, sent and tested without the game. */
public final class Guest {
	public enum Type {
		MASTERMIND("Mastermind", 5, 9, 6, 4, 8), COMP_BEAST("Comp Beast", 6, 4, 5, 9, 5), SOCIALITE("Social Butterfly", 6, 5, 9, 4, 5), LOYALIST("Loyal Friend", 9, 4, 6, 6, 5),
		WILDCARD("Wild Card", 3, 5, 5, 6, 6), FLOATER("Floater", 4, 6, 6, 4, 5), VILLAIN("Schemer", 2, 8, 5, 6, 6), UNDERDOG("Underdog", 7, 5, 4, 5, 7);

		public final String title;
		final int loyal, strategic, social, physical, mental;

		Type(String title, int loyal, int strategic, int social, int physical, int mental) {
			this.title = title;
			this.loyal = loyal;
			this.strategic = strategic;
			this.social = social;
			this.physical = physical;
			this.mental = mental;
		}
	}

	public enum Status { IN, JURY, OUT, WINNER, RUNNER_UP }

	public static final int MAX_NAME = 16;
	public String name = "", job = "", avatar = "";
	public Type type = Type.FLOATER;
	/** 1..10 */
	public int loyal = 5, strategic = 5, social = 5, physical = 5, mental = 5;
	public Status status = Status.IN;
	/** Final placing, 1 = winner. 0 while still in the house. */
	public int place, hohWins, vetoWins, nominated, seasons;
	public boolean human;

	public boolean in() {
		return status == Status.IN;
	}

	int threat() {
		return (physical + mental) * 2 + social * 2 + (hohWins + vetoWins) * 9;
	}

	/** Letters, digits and simple punctuation only; never empty. */
	public static String cleanName(String s, String fallback) {
		StringBuilder b = new StringBuilder();
		if (s != null) for (int i = 0; i < s.length() && b.length() < MAX_NAME; i++) {
			char c = s.charAt(i);
			if (Character.isLetterOrDigit(c) || c == ' ' || c == '-' || c == '\'' || c == '.' || c == '_') b.append(c);
		}
		String r = b.toString().trim();
		return r.isEmpty() ? fallback : r;
	}

	public static String cleanTitle(String s, String fallback) {
		StringBuilder b = new StringBuilder();
		if (s != null) for (int i = 0; i < s.length() && b.length() < 32; i++) {
			char c = s.charAt(i);
			if (Character.isLetterOrDigit(c) || " -'.!?&:,_#".indexOf(c) >= 0) b.append(c);
		}
		String r = b.toString().trim();
		return r.isEmpty() ? fallback : r;
	}
}
