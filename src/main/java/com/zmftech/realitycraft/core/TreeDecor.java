package com.zmftech.realitycraft.core;

import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/**
 * All decorations of one tree in one compact object. A tree stores exactly one of these, so hundreds of ornaments
 * never become entities. The text form is used for saving, networking and preset files, and is fully validated.
 */
public final class TreeDecor {
	public enum LightColor { WARM_WHITE, COOL_WHITE, MULTICOLOR, RED, GREEN, BLUE, GOLD, PINK, RAINBOW }
	public enum LightPattern { STEADY, TWINKLE, CHASE, SLOW_FADE, ALTERNATE }
	public enum Garland { NONE, GOLD_BEADS, RED_BEADS, SILVER_TINSEL, POPCORN, PINE }
	public enum Ribbon { NONE, RED, GOLD, WHITE, BLUE, PLAID }
	public enum Topper { NONE, GOLD_STAR, SILVER_STAR, ANGEL, RED_BOW, SNOWFLAKE, LIT_STAR }
	public enum Skirt { NONE, RED_VELVET, WHITE_FUR, PLAID, GREEN }

	/** @param turn 0-15 rotation steps, @param lift -4..4 vertical nudge, @param scale 0-4 */
	public record Ornament(OrnamentKind kind, int turn, int lift, int scale, String name) {
		public Ornament {
			if (kind == null || turn < 0 || turn > 15 || lift < -4 || lift > 4 || scale < 0 || scale > 4 || name == null || name.length() > MAX_NAME) throw new IllegalArgumentException("bad ornament");
			for (int i = 0; i < name.length(); i++) if (!allowed(name.charAt(i))) throw new IllegalArgumentException("bad name");
		}

		public Ornament(OrnamentKind kind) {
			this(kind, 0, 0, 2, "");
		}
	}

	public static final int MAX_NAME = 16, MAX_ENCODED = 16000;
	public LightColor lightColor = LightColor.WARM_WHITE;
	public LightPattern lightPattern = LightPattern.STEADY;
	/** 0 = no lights, 1-5 = brightness. */
	public int lights;
	public Garland garland = Garland.NONE;
	public Ribbon ribbon = Ribbon.NONE;
	public Topper topper = Topper.NONE;
	public Skirt skirt = Skirt.NONE;
	public final TreeMap<Integer, Ornament> ornaments = new TreeMap<>();

	private static boolean allowed(char c) {
		return Character.isLetterOrDigit(c) || c == ' ' || c == '-' || c == '_' || c == '\'' || c == '&' || c == '!';
	}

	public static String cleanName(String s) {
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < s.length() && b.length() < MAX_NAME; i++) if (allowed(s.charAt(i))) b.append(s.charAt(i));
		return b.toString().trim();
	}

	/** Block light emitted by the tree. */
	public int blockLight() {
		return lights == 0 ? 0 : 4 + lights * 2;
	}

	public String encode() {
		StringBuilder b = new StringBuilder("RCT1;").append(lights).append(',').append(lightColor.ordinal()).append(',').append(lightPattern.ordinal()).append(',').append(garland.ordinal()).append(',')
				.append(ribbon.ordinal()).append(',').append(topper.ordinal()).append(',').append(skirt.ordinal());
		for (Map.Entry<Integer, Ornament> e : ornaments.entrySet()) {
			Ornament o = e.getValue();
			b.append(';').append(e.getKey()).append(',').append(o.kind.ordinal()).append(',').append(o.turn).append(',').append(o.lift).append(',').append(o.scale).append(',').append(o.name);
		}
		return b.toString();
	}

	/** Returns null for anything malformed or out of range. Never throws. */
	public static TreeDecor decode(String s, int maxPoints) {
		if (s == null || s.length() > MAX_ENCODED || !s.startsWith("RCT1;")) return null;
		try {
			String[] parts = s.split(";", -1);
			String[] h = parts[1].split(",", -1);
			if (h.length != 7 || parts.length - 2 > maxPoints) return null;
			TreeDecor d = new TreeDecor();
			d.lights = Integer.parseInt(h[0]);
			if (d.lights < 0 || d.lights > 5) return null;
			d.lightColor = LightColor.values()[Integer.parseInt(h[1])];
			d.lightPattern = LightPattern.values()[Integer.parseInt(h[2])];
			d.garland = Garland.values()[Integer.parseInt(h[3])];
			d.ribbon = Ribbon.values()[Integer.parseInt(h[4])];
			d.topper = Topper.values()[Integer.parseInt(h[5])];
			d.skirt = Skirt.values()[Integer.parseInt(h[6])];
			for (int i = 2; i < parts.length; i++) {
				String[] o = parts[i].split(",", -1);
				int slot = Integer.parseInt(o[0]);
				if (o.length != 6 || slot < 0 || slot >= maxPoints || d.ornaments.containsKey(slot)) return null;
				d.ornaments.put(slot, new Ornament(OrnamentKind.byOrdinal(Integer.parseInt(o[1])), Integer.parseInt(o[2]), Integer.parseInt(o[3]), Integer.parseInt(o[4]), o[5]));
			}
			return d;
		} catch (RuntimeException e) {
			return null;
		}
	}

	public enum Preset {
		TRADITIONAL, WINTER_WONDERLAND, CHRISTMAS_ROMANCE, GOLDEN, NOSTALGIC, PRIDE, RUSTIC, MIDNIGHT, HOME, TINSEL, VELVET_BOWS;

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public static TreeDecor preset(Preset p, TreeShape.Size size) {
		TreeDecor d = new TreeDecor();
		d.lights = 4;
		OrnamentKind[] k;
		float fill = .72f;
		switch (p) {
		case TRADITIONAL -> {
			k = kinds("RED_BAUBLE GOLD_BAUBLE RED_BAUBLE CANDY_CANE GOLD_BAUBLE BELL GREEN_BAUBLE");
			d.garland = Garland.GOLD_BEADS;
			d.topper = Topper.GOLD_STAR;
			d.skirt = Skirt.RED_VELVET;
		}
		case WINTER_WONDERLAND -> {
			k = kinds("BLUE_BAUBLE SILVER_BAUBLE SNOWFLAKE WHITE_BAUBLE SILVER_BAUBLE CLEAR_BAUBLE");
			d.lightColor = LightColor.COOL_WHITE;
			d.lightPattern = LightPattern.TWINKLE;
			d.garland = Garland.SILVER_TINSEL;
			d.topper = Topper.SNOWFLAKE;
			d.skirt = Skirt.WHITE_FUR;
		}
		case CHRISTMAS_ROMANCE -> {
			k = kinds("RED_BOW WHITE_BAUBLE HEART WHITE_BAUBLE CLEAR_BAUBLE RED_BOW");
			d.topper = Topper.RED_BOW;
			d.ribbon = Ribbon.RED;
			d.skirt = Skirt.WHITE_FUR;
		}
		case GOLDEN -> {
			k = kinds("GOLD_BAUBLE CHAMPAGNE_BAUBLE GOLD_BAUBLE BELL CHAMPAGNE_BAUBLE STAR");
			d.ribbon = Ribbon.GOLD;
			d.topper = Topper.GOLD_STAR;
			d.skirt = Skirt.WHITE_FUR;
		}
		case NOSTALGIC -> {
			k = kinds("RED_BAUBLE BLUE_BAUBLE GOLD_BAUBLE GINGERBREAD GREEN_BAUBLE CANDY_CANE GLITTER_BAUBLE ANGEL PHOTO SILVER_BAUBLE");
			d.lightColor = LightColor.MULTICOLOR;
			d.garland = Garland.SILVER_TINSEL;
			d.topper = Topper.ANGEL;
			d.skirt = Skirt.RED_VELVET;
			fill = .85f;
		}
		case PRIDE -> {
			k = kinds("PRIDE HEART PRIDE GLITTER_BAUBLE STAR PRIDE CLEAR_BAUBLE");
			d.lightColor = LightColor.RAINBOW;
			d.lightPattern = LightPattern.CHASE;
			d.topper = Topper.GOLD_STAR;
			d.skirt = Skirt.WHITE_FUR;
		}
		case RUSTIC -> {
			k = kinds("WOODEN GINGERBREAD STAR WOODEN WHITE_BOW BELL");
			d.garland = Garland.POPCORN;
			d.ribbon = Ribbon.PLAID;
			d.topper = Topper.GOLD_STAR;
			d.skirt = Skirt.PLAID;
			d.lights = 3;
		}
		case HOME -> { // lived-in family tree: red, white and peppermint
			k = kinds("RED_BAUBLE PEARL_BAUBLE RED_BAUBLE PEPPERMINT_BAUBLE CANDY_CANE RED_BAUBLE GOLD_BAUBLE ICICLE RED_BAUBLE ANGEL WHITE_BAUBLE");
			d.lights = 5;
			d.skirt = Skirt.RED_VELVET;
			fill = .88f;
		}
		case TINSEL -> { // deep swags of white tinsel, teal and silver glass, lit star
			k = kinds("TEAL_BAUBLE ICICLE SILVER_BAUBLE SNOWFLAKE TEAL_BAUBLE CLEAR_BAUBLE ICICLE PEARL_BAUBLE");
			d.lights = 5;
			d.garland = Garland.SILVER_TINSEL;
			d.topper = Topper.LIT_STAR;
			d.skirt = Skirt.WHITE_FUR;
			fill = .75f;
		}
		case VELVET_BOWS -> { // red velvet bows with ivory ornaments
			k = kinds("RED_BOW PEARL_BAUBLE ICICLE RED_BOW WHITE_PINECONE RED_BAUBLE DOVE RED_BOW PEARL_BAUBLE CANDY_CANE");
			d.lights = 5;
			d.topper = Topper.RED_BOW;
			fill = .92f;
		}
		default -> {
			k = kinds("MIDNIGHT_BAUBLE SILVER_BAUBLE BLUE_BAUBLE STAR MIDNIGHT_BAUBLE SNOWFLAKE");
			d.lightColor = LightColor.BLUE;
			d.lightPattern = LightPattern.SLOW_FADE;
			d.garland = Garland.SILVER_TINSEL;
			d.topper = Topper.SILVER_STAR;
			d.skirt = Skirt.GREEN;
		}
		}
		Random r = new Random(p.ordinal() * 77L + size.ordinal());
		for (int i = 0; i < size.points; i++) {
			if (r.nextFloat() > fill) continue;
			d.ornaments.put(i, new Ornament(k[i % k.length], r.nextInt(16), r.nextInt(3) - 1, 1 + r.nextInt(3), ""));
		}
		return d;
	}

	private static OrnamentKind[] kinds(String s) {
		String[] p = s.split(" ");
		OrnamentKind[] k = new OrnamentKind[p.length];
		for (int i = 0; i < p.length; i++) k[i] = OrnamentKind.valueOf(p[i]);
		return k;
	}

	private static final int[] MULTI = {0xFF3B2F, 0x37D04A, 0x3F7BFF, 0xFFC02E, 0xFF5FC4}, RAINBOW = {0xFF3131, 0xFF8A1F, 0xFFE02B, 0x2FCB4B, 0x2F6BFF, 0x9A3BFF};

	/** Colour of bulb i. */
	public int bulbColor(int i) {
		return switch (lightColor) {
		case WARM_WHITE -> 0xFFD68C;
		case COOL_WHITE -> 0xD6E8FF;
		case MULTICOLOR -> MULTI[i % MULTI.length];
		case RED -> 0xFF4032;
		case GREEN -> 0x46E05A;
		case BLUE -> 0x4C82FF;
		case GOLD -> 0xFFB03A;
		case PINK -> 0xFF7CC8;
		case RAINBOW -> RAINBOW[i % RAINBOW.length];
		};
	}

	/** Brightness 0..1 of bulb i at a time in seconds. */
	public float bulbLevel(int i, float t) {
		float k = lights / 5f;
		return k * switch (lightPattern) {
		case STEADY -> 1f;
		case TWINKLE -> .35f + .65f * (float) Math.pow(.5 + .5 * Math.sin(t * (1.6 + (i * 7 % 5) * .35) + i * 2.4), 2);
		case CHASE -> Math.floorMod(i - (int) (t * 5), 4) == 0 ? 1f : .22f;
		case SLOW_FADE -> .3f + .7f * (.5f + .5f * (float) Math.sin(t * 1.1));
		case ALTERNATE -> (i + (int) t) % 2 == 0 ? 1f : .15f;
		};
	}
}
