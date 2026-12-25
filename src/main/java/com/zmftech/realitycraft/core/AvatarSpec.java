package com.zmftech.realitycraft.core;

import java.util.Locale;

/**
 * Everything that defines a RealityCraft avatar. Encodes to a short validated string so that it can be saved
 * and sent over the network. It describes presentation only: no identity or gender is stored or inferred.
 */
public final class AvatarSpec {
	public enum Hair { SHORT, WAVY, CURLY, MESSY, MIDDLE_PART, SIDE_PART, LONG, BRAID, PONYTAIL, BUZZ, BALD, TOUSLED }
	public enum Top { AUTO, SWEATER, CHRISTMAS_SWEATER, TSHIRT, HOODIE, WINTER_JACKET, LEATHER_JACKET, PAJAMAS, BARE }
	public enum Bottom { AUTO, JEANS, CARGO, PAJAMAS, SHORTS, SWIM_SHORTS }
	public enum Shoes { AUTO, SNEAKERS, WINTER_BOOTS, BAREFOOT }
	public enum Hat { NONE, SANTA, BEANIE, CAP }
	public enum Neck { NONE, RED_SCARF, WINTER_SCARF, NECKLACE, LONG_RED_SCARF, SILVER_CHAIN }
	public enum FacialHair { NONE, STUBBLE, MOUSTACHE, BEARD }
	public enum Body { SLIM, AVERAGE, BROAD, SOFT }
	public enum Face { OVAL, ROUND, SQUARE, LONG }
	public enum Streaks { NONE, HIGHLIGHTS, SILVER, DYED_RED, DYED_BLUE }

	/** When true, colours and sleeve lengths come from the player's Minecraft skin. */
	public boolean fromSkin = true;
	public int skin = 0xD9A27E, hair = 0x4A2F1E, eyes = 0x5B7C8D, top = 0x8C2A2A, bottom = 0x2F3F5C, shoes = 0x3A2C22;
	public Hair hairStyle = Hair.MESSY;
	public Top topStyle = Top.AUTO;
	public Bottom bottomStyle = Bottom.AUTO;
	public Shoes shoeStyle = Shoes.AUTO;
	public Hat hat = Hat.NONE;
	public Neck neck = Neck.NONE;
	public FacialHair facialHair = FacialHair.NONE;
	public Body body = Body.AVERAGE;
	public Face face = Face.OVAL;
	public Streaks streaks = Streaks.NONE;
	public boolean freckles, gloves;
	/** Visual height in percent; kept in a narrow range so the model still matches the vanilla hitbox. */
	public int height = 100;

	public AvatarSpec copy() {
		return decode(encode());
	}

	public String encode() {
		return "1|" + (fromSkin ? 1 : 0) + '|' + hex(skin) + '|' + hex(hair) + '|' + hex(eyes) + '|' + hex(top) + '|' + hex(bottom) + '|' + hex(shoes)
				+ '|' + hairStyle.ordinal() + '|' + topStyle.ordinal() + '|' + bottomStyle.ordinal() + '|' + shoeStyle.ordinal() + '|' + hat.ordinal()
				+ '|' + neck.ordinal() + '|' + facialHair.ordinal() + '|' + body.ordinal() + '|' + face.ordinal() + '|' + streaks.ordinal()
				+ '|' + (freckles ? 1 : 0) + '|' + (gloves ? 1 : 0) + '|' + height;
	}

	private static String hex(int c) {
		return String.format(Locale.ROOT, "%06x", c & 0xFFFFFF);
	}

	public static final int MAX_ENCODED = 128;

	/** Returns null when the text is not a valid avatar. Never throws. */
	public static AvatarSpec decode(String s) {
		if (s == null || s.length() > MAX_ENCODED) return null;
		String[] p = s.split("\\|", -1);
		if (p.length != 21 || !p[0].equals("1")) return null;
		try {
			AvatarSpec a = new AvatarSpec();
			a.fromSkin = bit(p[1]);
			a.skin = rgb(p[2]);
			a.hair = rgb(p[3]);
			a.eyes = rgb(p[4]);
			a.top = rgb(p[5]);
			a.bottom = rgb(p[6]);
			a.shoes = rgb(p[7]);
			a.hairStyle = pick(Hair.values(), p[8]);
			a.topStyle = pick(Top.values(), p[9]);
			a.bottomStyle = pick(Bottom.values(), p[10]);
			a.shoeStyle = pick(Shoes.values(), p[11]);
			a.hat = pick(Hat.values(), p[12]);
			a.neck = pick(Neck.values(), p[13]);
			a.facialHair = pick(FacialHair.values(), p[14]);
			a.body = pick(Body.values(), p[15]);
			a.face = pick(Face.values(), p[16]);
			a.streaks = pick(Streaks.values(), p[17]);
			a.freckles = bit(p[18]);
			a.gloves = bit(p[19]);
			a.height = Integer.parseInt(p[20]);
			if (a.height < 94 || a.height > 104) return null;
			return a;
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static boolean bit(String s) {
		if (s.equals("1")) return true;
		if (s.equals("0")) return false;
		throw new IllegalArgumentException(s);
	}

	private static int rgb(String s) {
		if (s.length() != 6) throw new IllegalArgumentException(s);
		int v = Integer.parseInt(s, 16);
		if (v < 0) throw new IllegalArgumentException(s);
		return v;
	}

	private static <T> T pick(T[] all, String s) {
		return all[Integer.parseInt(s)];
	}
}
