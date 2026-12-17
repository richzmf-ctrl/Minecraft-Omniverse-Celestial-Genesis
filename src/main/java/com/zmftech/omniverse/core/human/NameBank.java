package com.zmftech.omniverse.core.human;

import java.util.Random;

/**
 * Fictional name generator. Picks a broad regional pool from the home coordinate and then mixes in
 * names from other pools so populations are diverse rather than stereotyped. Never uses real residents' data.
 */
public final class NameBank {
	private static final String[][][] POOLS = {
			// North America
			{{"Emma", "Liam", "Olivia", "Noah", "Ava", "Ethan", "Mia", "Lucas", "Sofia", "Mason", "Isabella", "Jayden", "Aaliyah", "Diego", "Maya", "Caleb", "Zoe", "Elijah", "Grace", "Marcus"},
					{"Smith", "Johnson", "Williams", "Brown", "Garcia", "Miller", "Davis", "Rodriguez", "Martinez", "Wilson", "Anderson", "Thomas", "Taylor", "Moore", "Jackson", "Lee", "Harris", "Clark", "Lewis", "Walker"}},
			// Europe
			{{"Louis", "Chloé", "Hugo", "Léa", "Lukas", "Hanna", "Marco", "Giulia", "Pablo", "Lucía", "Oliver", "Amelia", "Jakub", "Zofia", "Elias", "Freya", "Nikos", "Eleni", "Mateo", "Ines"},
					{"Martin", "Bernard", "Müller", "Schmidt", "Rossi", "Russo", "García", "Fernández", "Smith", "Jones", "Nowak", "Kowalski", "Jansen", "Dubois", "Papadopoulos", "Silva", "Novak", "Hansen", "Moreau", "Ricci"}},
			// East Asia
			{{"Haruto", "Yui", "Sota", "Hina", "Wei", "Mei", "Jun", "Lan", "Min-jun", "Seo-yeon", "Ren", "Aoi", "Hao", "Xin", "Ji-ho", "Ha-eun", "Kenji", "Sakura", "Yuto", "Rin"},
					{"Sato", "Suzuki", "Takahashi", "Tanaka", "Wang", "Li", "Zhang", "Liu", "Chen", "Kim", "Lee", "Park", "Choi", "Watanabe", "Ito", "Yang", "Huang", "Jung", "Kang", "Yamamoto"}},
			// South Asia / Middle East / Africa
			{{"Aarav", "Ananya", "Vihaan", "Diya", "Omar", "Layla", "Yusuf", "Amira", "Kofi", "Ama", "Chinedu", "Ngozi", "Tariq", "Zara", "Arjun", "Priya", "Samir", "Nadia", "Tendai", "Amara"},
					{"Patel", "Sharma", "Singh", "Khan", "Hassan", "Ali", "Ahmed", "Mensah", "Okafor", "Adeyemi", "Abebe", "Mwangi", "Haddad", "Rahman", "Gupta", "Nair", "Diallo", "Banda", "Kariuki", "Osei"}},
			// Latin America
			{{"Santiago", "Valentina", "Mateo", "Camila", "Sebastián", "Martina", "Gabriel", "Luciana", "Joaquín", "Renata", "Thiago", "Isabela", "Benjamín", "Sofía", "Emiliano", "Mariana", "Leonardo", "Victoria", "Daniel", "Julieta"},
					{"González", "Rodríguez", "López", "Pérez", "Silva", "Santos", "Oliveira", "Gómez", "Díaz", "Hernández", "Torres", "Ramírez", "Flores", "Rojas", "Morales", "Castro", "Souza", "Vargas", "Ortiz", "Mendoza"}},
	};

	public static final String[] PERSONALITIES = {"warm and talkative", "shy but kind", "witty and sarcastic", "curious and thoughtful", "energetic and optimistic", "calm and practical", "dramatic and funny", "serious and focused"};
	public static final String[] INTERESTS = {"cooking", "hiking", "movies", "music", "video games", "photography", "gardening", "basketball", "reading", "travel", "fishing", "art", "soccer", "history", "cars", "dancing"};
	public static final String[] JOBS = {"teacher", "nurse", "student", "chef", "engineer", "shop owner", "bus driver", "artist", "farmer", "software developer", "barista", "mechanic", "college student", "retired", "musician", "electrician"};
	public static final String[] SKINS = {"steve", "alex", "ari", "kai", "noor", "sunny", "zuri", "efe", "makena"};

	private NameBank() {
	}

	static int pool(double lat, double lon) {
		if (lon < -30) return lat < 15 ? 4 : 0;
		if (lon > 60 && lat > 0 && lon > 95) return 2;
		if (lat < 35 || lon > 35) return 3;
		return 1;
	}

	public static HumanRecord stranger(Random r, double lat, double lon) {
		HumanRecord h = new HumanRecord();
		int p = r.nextDouble() < 0.7 ? pool(lat, lon) : r.nextInt(POOLS.length);
		int q = r.nextDouble() < 0.8 ? p : r.nextInt(POOLS.length);
		h.first = POOLS[p][0][r.nextInt(POOLS[p][0].length)];
		h.last = POOLS[q][1][r.nextInt(POOLS[q][1].length)];
		h.age = 16 + r.nextInt(64);
		h.personality = PERSONALITIES[r.nextInt(PERSONALITIES.length)];
		h.interests = INTERESTS[r.nextInt(INTERESTS.length)] + ", " + INTERESTS[r.nextInt(INTERESTS.length)];
		h.occupation = h.age < 22 ? "student" : h.age > 68 ? "retired" : JOBS[r.nextInt(JOBS.length)];
		h.skin = SKINS[r.nextInt(SKINS.length)];
		h.voicePitch = 0.8 + r.nextDouble() * 0.4;
		h.origin = "generated";
		h.biography = "A fictional " + h.age + "-year-old " + h.occupation + " living nearby.";
		h.voice = VoiceProfile.random(r, h.gender);
		h.voice.pitch = Math.round(h.voicePitch * 100) / 100.0;
		Appearance.randomize(h, r);
		return h;
	}
}
