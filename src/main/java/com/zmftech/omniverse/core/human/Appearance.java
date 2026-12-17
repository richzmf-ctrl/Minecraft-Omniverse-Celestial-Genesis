package com.zmftech.omniverse.core.human;

import java.awt.image.BufferedImage;
import java.util.Locale;
import java.util.Random;

/**
 * HumanCreator V2 appearance options and the local skin composer: builds an ORIGINAL 64x64 Minecraft-format
 * skin from the chosen traits (no network, no AI image service). It approximates a look; it is not a likeness.
 */
public final class Appearance {
	private Appearance() {
	}

	public static final String[][] SKIN_TONES = {{"porcelain", "#f6dcc8"}, {"fair", "#ecc5a6"}, {"light", "#e0ac88"}, {"medium", "#c68a62"},
			{"tan", "#a96f47"}, {"brown", "#8a5634"}, {"dark brown", "#643c22"}, {"deep", "#452816"}};
	public static final String[][] HAIR_COLORS = {{"black", "#1c1a1a"}, {"dark brown", "#3b2618"}, {"brown", "#6a4527"}, {"auburn", "#8c3c1e"},
			{"red", "#b0441f"}, {"blonde", "#d9b56a"}, {"platinum", "#ece3c8"}, {"gray", "#9a9a9a"}, {"white", "#efefef"}, {"blue", "#3e68c8"}, {"pink", "#e07aa8"}};
	public static final String[][] EYE_COLORS = {{"brown", "#5a3a20"}, {"hazel", "#8a6a2a"}, {"green", "#3f7a3a"}, {"blue", "#3a6ab8"}, {"gray", "#7a8a96"}, {"amber", "#b07a1a"}};
	public static final String[][] CLOTHING = {{"blue hoodie", "#3c5a9a"}, {"red t-shirt", "#b03030"}, {"green jacket", "#3f6a3a"}, {"black suit", "#202024"},
			{"white shirt", "#e8e8e8"}, {"purple dress", "#6a3a8a"}, {"yellow sweater", "#d8b030"}, {"denim jacket", "#4a6a90"}, {"witch robe", "#2a1f3a"}};
	public static final String[] HAIRSTYLES = {"short", "buzz cut", "curly", "ponytail", "bun", "long straight", "braids", "afro", "bald", "bob"};
	public static final String[] HAIR_LENGTHS = {"none", "short", "medium", "long"};
	public static final String[] BODY_TYPES = {"average", "slim", "athletic", "broad"};
	public static final String[] FACE_SHAPES = {"oval", "round", "square", "heart", "long"};
	public static final String[] ACCESSORIES = {"none", "glasses", "sunglasses", "hat", "headband", "earrings", "scarf"};

	static String pick(String[] a, Random r) {
		return a[r.nextInt(a.length)];
	}

	static String pick(String[][] a, Random r) {
		return a[r.nextInt(a.length)][0];
	}

	public static void randomize(HumanRecord h, Random r) {
		h.traits.putIfAbsent("skinTone", pick(SKIN_TONES, r));
		h.traits.putIfAbsent("hairColor", h.age > 62 && r.nextBoolean() ? "gray" : pick(new String[][] {HAIR_COLORS[0], HAIR_COLORS[1], HAIR_COLORS[2], HAIR_COLORS[3], HAIR_COLORS[5]}, r));
		h.traits.putIfAbsent("eyeColor", pick(EYE_COLORS, r));
		h.traits.putIfAbsent("hairstyle", pick(HAIRSTYLES, r));
		h.traits.putIfAbsent("hairLength", pick(HAIR_LENGTHS, r));
		h.traits.putIfAbsent("clothing", pick(new String[][] {CLOTHING[0], CLOTHING[1], CLOTHING[2], CLOTHING[4], CLOTHING[6], CLOTHING[7]}, r));
		h.traits.putIfAbsent("bodyType", pick(BODY_TYPES, r));
		h.traits.putIfAbsent("faceShape", pick(FACE_SHAPES, r));
		h.traits.putIfAbsent("accessories", r.nextInt(3) == 0 ? pick(ACCESSORIES, r) : "none");
		h.traits.putIfAbsent("heightCm", String.valueOf(150 + r.nextInt(45)));
	}

	public static int color(String[][] table, String nameOrHex, int def) {
		if (nameOrHex != null && nameOrHex.startsWith("#") && nameOrHex.length() == 7) {
			try {
				return Integer.parseInt(nameOrHex.substring(1), 16);
			} catch (NumberFormatException ignored) {
			}
		}
		for (String[] e : table) if (e[0].equalsIgnoreCase(nameOrHex)) return Integer.parseInt(e[1].substring(1), 16);
		return def;
	}

	static int shade(int rgb, double k) {
		int r = (int) Math.min(255, ((rgb >> 16) & 255) * k), g = (int) Math.min(255, ((rgb >> 8) & 255) * k), b = (int) Math.min(255, (rgb & 255) * k);
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	static void fill(BufferedImage img, int x0, int y0, int x1, int y1, int argb) {
		for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) img.setRGB(x, y, argb);
	}

	/** True for slim (3-pixel arm) model. */
	public static boolean slim(HumanRecord h) {
		return h.trait("bodyType", "average").equals("slim");
	}

	/** Composes a 64x64 skin. Deterministic for the same traits + id. */
	public static BufferedImage composeSkin(HumanRecord h) {
		BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
		Random r = new Random(h.id.getMostSignificantBits());
		int skin = 0xFF000000 | color(SKIN_TONES, h.trait("skinTone", "medium"), 0xc68a62);
		int hair = 0xFF000000 | color(HAIR_COLORS, h.trait("hairColor", "brown"), 0x6a4527);
		int eye = 0xFF000000 | color(EYE_COLORS, h.trait("eyeColor", "brown"), 0x5a3a20);
		int shirt = 0xFF000000 | color(CLOTHING, h.trait("clothing", "blue hoodie"), 0x3c5a9a);
		int pants = h.trait("clothing", "").contains("dress") || h.trait("clothing", "").contains("robe") ? shirt : shade(0x2f3a55, 1);
		int shoes = 0xFF2a2420;
		// head (all six faces)
		fill(img, 0, 0, 32, 16, skin);
		String style = h.trait("hairstyle", "short"), len = h.trait("hairLength", "short");
		boolean bald = style.equals("bald") || len.equals("none") && !style.equals("buzz cut");
		if (!bald) {
			fill(img, 8, 0, 16, 8, hair); // top
			fill(img, 24, 8, 32, 16, hair); // back
			int sideDown = style.equals("buzz cut") ? 1 : len.equals("long") ? 8 : len.equals("medium") ? 5 : 3;
			fill(img, 0, 8, 8, 8 + sideDown, hair); // right side
			fill(img, 16, 8, 24, 8 + sideDown, hair); // left side
			fill(img, 8, 8, 16, style.equals("buzz cut") ? 9 : 10, hair); // fringe
			if (style.equals("curly") || style.equals("afro")) for (int i = 0; i < 18; i++) img.setRGB(8 + r.nextInt(8), r.nextInt(8), shade(hair, 1.25));
		}
		// face
		int white = 0xFFF4F4F4;
		img.setRGB(9, 12, white);
		img.setRGB(10, 12, eye);
		img.setRGB(13, 12, eye);
		img.setRGB(14, 12, white);
		for (int x = 10; x < 14; x++) img.setRGB(x, 14, shade(skin, 0.72));
		img.setRGB(11, 13, shade(skin, 0.85));
		img.setRGB(12, 13, shade(skin, 0.85));
		String acc = h.trait("accessories", "none");
		if (acc.contains("glasses")) {
			int frame = acc.startsWith("sun") ? 0xFF111111 : 0xFF303030;
			for (int x = 9; x < 15; x++) img.setRGB(x, 11, frame);
			if (acc.startsWith("sun")) for (int x = 9; x < 15; x++) if (x != 11 && x != 12) img.setRGB(x, 12, 0xFF111111);
		}
		// hat layer for long hair / hats
		if (!bald && (len.equals("long") || style.contains("braid") || style.equals("ponytail"))) {
			fill(img, 56, 8, 64, 16, hair); // back overlay
			fill(img, 32, 8, 40, 16, 0);
			for (int y = 8; y < 16; y++) {
				img.setRGB(32, y, hair);
				img.setRGB(48, y, hair);
			}
		}
		if (acc.equals("hat")) {
			fill(img, 40, 0, 48, 8, shade(shirt, 0.7));
			fill(img, 32, 8, 64, 10, shade(shirt, 0.7));
		}
		// body + arms + legs (base layer, both arms and legs in 1.8+ layout)
		fill(img, 16, 16, 40, 32, shirt);
		fill(img, 20, 20, 28, 21, shade(shirt, 0.85));
		boolean thin = slim(h);
		int armW = thin ? 14 : 16;
		fill(img, 40, 16, 40 + armW, 32, shirt); // right arm
		fill(img, 32, 48, 32 + armW, 64, shirt); // left arm
		boolean shortSleeves = h.trait("clothing", "").contains("t-shirt") || h.trait("clothing", "").contains("dress");
		if (shortSleeves) {
			fill(img, 40, 24, 40 + armW, 32, skin);
			fill(img, 32, 56, 32 + armW, 64, skin);
		} else {
			fill(img, 40, 30, 40 + armW, 32, skin); // hands
			fill(img, 32, 62, 32 + armW, 64, skin);
		}
		fill(img, 0, 16, 16, 32, pants);
		fill(img, 16, 48, 32, 64, pants);
		fill(img, 0, 29, 16, 32, shoes);
		fill(img, 16, 61, 32, 64, shoes);
		if (acc.equals("scarf")) fill(img, 16, 20, 40, 22, 0xFFB03030);
		return img;
	}

	/**
	 * Suggests hair colour and skin tone from a permitted reference photo by averaging the top band (hair) and the
	 * centre (face). A rough helper only — it does not reproduce a likeness.
	 */
	public static String[] suggestFromReference(BufferedImage ref) {
		int w = ref.getWidth(), h = ref.getHeight();
		int hairC = avg(ref, w * 3 / 8, 0, w * 5 / 8, Math.max(1, h / 8));
		int skinC = avg(ref, w * 7 / 16, h * 3 / 8, w * 9 / 16, h / 2);
		return new String[] {nearest(HAIR_COLORS, hairC), nearest(SKIN_TONES, skinC)};
	}

	static int avg(BufferedImage im, int x0, int y0, int x1, int y1) {
		long r = 0, g = 0, b = 0, n = 0;
		for (int y = y0; y < Math.max(y0 + 1, y1); y++) for (int x = x0; x < Math.max(x0 + 1, x1); x++) {
			int c = im.getRGB(Math.min(x, im.getWidth() - 1), Math.min(y, im.getHeight() - 1));
			r += (c >> 16) & 255;
			g += (c >> 8) & 255;
			b += c & 255;
			n++;
		}
		return (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
	}

	static String nearest(String[][] table, int rgb) {
		String best = table[0][0];
		double bd = Double.MAX_VALUE;
		for (String[] e : table) {
			int c = Integer.parseInt(e[1].substring(1), 16);
			double d = Math.pow(((c >> 16) & 255) - ((rgb >> 16) & 255), 2) + Math.pow(((c >> 8) & 255) - ((rgb >> 8) & 255), 2) + Math.pow((c & 255) - (rgb & 255), 2);
			if (d < bd) {
				bd = d;
				best = e[0];
			}
		}
		return best;
	}

	public static String describe(HumanRecord h) {
		return String.format(Locale.ROOT, "%s cm, %s build, %s face, %s skin, %s %s %s hair, %s eyes, wearing %s%s", h.trait("heightCm", "170"), h.trait("bodyType", "average"),
				h.trait("faceShape", "oval"), h.trait("skinTone", "medium"), h.trait("hairLength", "short"), h.trait("hairColor", "brown"), h.trait("hairstyle", "short"),
				h.trait("eyeColor", "brown"), h.trait("clothing", "casual clothes"), h.trait("accessories", "none").equals("none") ? "" : " with " + h.trait("accessories", ""));
	}
}
