package com.zmftech.realitycraft.core.show;

import java.util.Locale;
import java.util.Random;

import com.zmftech.realitycraft.core.AvatarSpec;

/** Makes invented houseguests. All names, jobs and faces are fictional combinations. */
final class Names {
	static final String[] FIRST = {"Avery", "Blake", "Casey", "Devon", "Ellis", "Frankie", "Gray", "Harper", "Indigo", "Jules", "Kai", "Logan", "Morgan", "Nico", "Oakley", "Parker", "Quinn", "Reese", "Sage", "Tatum", "Uma", "Val", "Winter", "Xander",
			"Yara", "Zion", "Amara", "Bodhi", "Celeste", "Dario", "Esme", "Felix", "Gia", "Hugo", "Isla", "Jonah", "Keiko", "Leo", "Mila", "Noor", "Omar", "Priya", "Rafael", "Selene", "Theo", "Vera", "Wes", "Zara"};
	static final String[] JOB = {"Ski Instructor", "Pastry Chef", "Law Student", "Firefighter", "Barista", "Magician", "Nurse", "Truck Driver", "Game Designer", "Teacher", "Personal Trainer", "Florist", "Comedian", "Accountant", "Zookeeper", "DJ", "Farmer", "Realtor",
			"Dance Teacher", "Electrician", "Astronomer", "Wedding Planner", "Mail Carrier", "Surf Coach", "Museum Guide", "Mechanic", "Poker Player", "Librarian"};
	private static final int[] SKIN = {0xF0C8A8, 0xE6B796, 0xD9A27E, 0xC68A62, 0xA9714B, 0x8A5A3C, 0x6B4330, 0x4E3024}, HAIR = {0x17110E, 0x2B1C14, 0x4A2F1E, 0x6B3F22, 0x8C5A2E, 0xC9A468, 0xA5432A, 0x8E8E92, 0x7A2F5A, 0x2F5F8A},
			EYES = {0x4A2F1E, 0x6B4A2A, 0x5B7C8D, 0x4F7F5A, 0x7A8A92, 0x3E5F9A}, CLOTH = {0x8C2A2A, 0x23406E, 0x2F6B4A, 0xC79A35, 0x5A3A78, 0x1E1F24, 0xD9D4C8, 0xB5562A, 0x2F7F88, 0xB04A78}, LEGS = {0x2F3F5C, 0x1E1F24, 0x4A4238, 0x5C6470, 0x3A2C22};

	private Names() {
	}

	private static <T> T pick(Random r, T[] a) {
		return a[r.nextInt(a.length)];
	}

	private static int pick(Random r, int[] a) {
		return a[r.nextInt(a.length)];
	}

	static String avatar(Random r) {
		AvatarSpec s = new AvatarSpec();
		s.fromSkin = false;
		s.skin = pick(r, SKIN);
		s.hair = pick(r, HAIR);
		s.eyes = pick(r, EYES);
		s.top = pick(r, CLOTH);
		s.bottom = pick(r, LEGS);
		s.shoes = r.nextBoolean() ? 0x24201D : 0xD9D4C8;
		do s.hairStyle = pick(r, AvatarSpec.Hair.values());
		while (s.hairStyle == AvatarSpec.Hair.BALD && r.nextInt(3) > 0);
		AvatarSpec.Top[] tops = {AvatarSpec.Top.SWEATER, AvatarSpec.Top.CHRISTMAS_SWEATER, AvatarSpec.Top.TSHIRT, AvatarSpec.Top.TSHIRT, AvatarSpec.Top.HOODIE, AvatarSpec.Top.LEATHER_JACKET};
		s.topStyle = pick(r, tops);
		s.bottomStyle = r.nextInt(4) == 0 ? AvatarSpec.Bottom.CARGO : AvatarSpec.Bottom.JEANS;
		s.shoeStyle = r.nextInt(3) == 0 ? AvatarSpec.Shoes.WINTER_BOOTS : AvatarSpec.Shoes.SNEAKERS;
		s.hat = r.nextInt(6) == 0 ? AvatarSpec.Hat.BEANIE : r.nextInt(8) == 0 ? AvatarSpec.Hat.CAP : AvatarSpec.Hat.NONE;
		s.neck = r.nextInt(5) == 0 ? AvatarSpec.Neck.SILVER_CHAIN : r.nextInt(6) == 0 ? AvatarSpec.Neck.NECKLACE : AvatarSpec.Neck.NONE;
		s.facialHair = r.nextInt(3) == 0 ? pick(r, AvatarSpec.FacialHair.values()) : AvatarSpec.FacialHair.NONE;
		s.body = pick(r, AvatarSpec.Body.values());
		s.face = pick(r, AvatarSpec.Face.values());
		s.streaks = r.nextInt(5) == 0 ? pick(r, AvatarSpec.Streaks.values()) : AvatarSpec.Streaks.NONE;
		s.freckles = r.nextInt(5) == 0;
		s.height = 95 + r.nextInt(9);
		return s.encode();
	}

	static Guest make(Random r, java.util.Set<String> taken) {
		Guest g = new Guest();
		int guard = 0;
		do g.name = pick(r, FIRST) + (guard > 200 ? " " + (guard - 200) : "");
		while (taken.contains(g.name.toLowerCase(Locale.ROOT)) && ++guard < 400);
		taken.add(g.name.toLowerCase(Locale.ROOT));
		g.job = pick(r, JOB);
		type(g, pick(r, Guest.Type.values()), r);
		g.avatar = avatar(r);
		return g;
	}

	static void type(Guest g, Guest.Type t, Random r) {
		g.type = t;
		g.loyal = stat(t.loyal, r);
		g.strategic = stat(t.strategic, r);
		g.social = stat(t.social, r);
		g.physical = stat(t.physical, r);
		g.mental = stat(t.mental, r);
	}

	private static int stat(int base, Random r) {
		return Math.max(1, Math.min(10, base + r.nextInt(3) - 1));
	}
}
