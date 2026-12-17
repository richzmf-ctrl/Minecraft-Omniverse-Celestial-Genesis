package com.zmftech.omniverse.core.witch;

import java.util.Random;

/** Tarot / oracle / pendulum draws for role-play. Entertainment only: never a real prediction. */
public final class Divination {
	private Divination() {
	}

	public static final String DISCLAIMER = "For entertainment and reflection only - not a real prediction.";

	/** The 22 Major Arcana with commonly published upright themes (paraphrased). */
	public static final String[][] MAJOR = {
			{"The Fool", "new beginnings and spontaneity"}, {"The Magician", "skill and willpower"}, {"The High Priestess", "intuition and mystery"},
			{"The Empress", "nurturing and abundance"}, {"The Emperor", "structure and authority"}, {"The Hierophant", "tradition and learning"},
			{"The Lovers", "choices and partnership"}, {"The Chariot", "determination"}, {"Strength", "courage and patience"},
			{"The Hermit", "reflection and solitude"}, {"Wheel of Fortune", "cycles and change"}, {"Justice", "fairness and truth"},
			{"The Hanged Man", "pause and new perspective"}, {"Death", "endings that make room for change (not literal death)"},
			{"Temperance", "balance and moderation"}, {"The Devil", "habits and attachments"}, {"The Tower", "sudden upheaval"},
			{"The Star", "hope and renewal"}, {"The Moon", "uncertainty and dreams"}, {"The Sun", "joy and success"},
			{"Judgement", "reflection and awakening"}, {"The World", "completion and wholeness"}};

	public static final String[] ORACLE = {"Rest before you rush.", "Tend what you have planted.", "Ask a friend for help.", "Try something new today.",
			"Let go of an old worry.", "Celebrate a small win.", "Listen more than you speak.", "Clear one cluttered corner.", "Spend time outside.", "Write it down."};

	public static String tarot(Random r) {
		String[] c = MAJOR[r.nextInt(MAJOR.length)];
		boolean rev = r.nextInt(4) == 0;
		return c[0] + (rev ? " (reversed)" : "") + " - traditionally read as " + c[1] + (rev ? ", blocked or turned inward" : "") + ". " + DISCLAIMER;
	}

	public static String oracle(Random r) {
		return ORACLE[r.nextInt(ORACLE.length)] + " " + DISCLAIMER;
	}

	public static String pendulum(Random r) {
		return new String[] {"The pendulum swings: yes.", "The pendulum swings: no.", "The pendulum circles: unclear."}[r.nextInt(3)] + " " + DISCLAIMER;
	}

	/** Crystal names with folklore associations (not physical properties). */
	public static final String[][] CRYSTALS = {{"Amethyst", "calm and clarity in crystal folklore"}, {"Rose Quartz", "love and friendship in crystal folklore"},
			{"Clear Quartz", "focus in crystal folklore"}, {"Citrine", "optimism in crystal folklore"}, {"Moonstone", "the Moon and new beginnings in crystal folklore"}};
}
