package com.zmftech.realitycraft.core.show;

/** Competitions. Scores run from 0 to 100 and the highest wins. */
public enum Comp {
	WALL("Hang Tight", "Stay on your ledge while the wall pushes you off. The last one standing wins.", .85f, true),
	RACE("Yard Dash", "Run the course: over the hurdles, along the beams and back to the red button.", .8f, true),
	HUNT("Token Hunt", "Eight golden tokens are hidden in the yard. Find them faster than anyone else.", .45f, true),
	QUIZ("House History", "How closely have you watched this season? Answer seven questions.", .05f, false),
	MEMORY("Signal", "Repeat the light sequence. It grows by one every round.", .1f, false),
	BUZZER("Buzz In", "Hit the buzzer the moment the light turns green. Too early costs you.", .5f, false);

	public final String title, rules;
	/** Share of physical skill; the rest is mental. */
	final float physical;
	/** Played in the yard instead of on a screen. */
	public final boolean world;

	Comp(String title, String rules, float physical, boolean world) {
		this.title = title;
		this.rules = rules;
		this.physical = physical;
		this.world = world;
	}

	/** Seconds until a contestant with this score is done (or falls, for the wall). */
	public float seconds(float score) {
		return switch (this) {
		case WALL -> 8 + score * .95f;
		case RACE -> 34 - score * .2f;
		default -> 95 - score * .7f;
		};
	}

	/** Score for a time in seconds; the inverse of {@link #seconds}. */
	public float score(float s) {
		return Math.max(0, Math.min(100, switch (this) {
		case WALL -> (s - 8) / .95f;
		case RACE -> (34 - s) / .2f;
		default -> (95 - s) / .7f;
		}));
	}
}
