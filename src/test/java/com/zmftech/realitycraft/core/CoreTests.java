package com.zmftech.realitycraft.core;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.MonthDay;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Runs with a plain JVM: gradlew coreTest. */
public final class CoreTests {
	private static int passed, failed;

	private interface Body {
		void run() throws Exception;
	}

	private static void test(String name, Body b) {
		try {
			b.run();
			passed++;
			System.out.println("PASS " + name);
		} catch (Throwable t) {
			failed++;
			System.out.println("FAIL " + name + ": " + t);
		}
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}

	public static void main(String[] args) {
		test("avatar text round trip and rejection", () -> {
			AvatarSpec a = new AvatarSpec();
			a.hairStyle = AvatarSpec.Hair.BRAID;
			a.hat = AvatarSpec.Hat.SANTA;
			a.height = 97;
			a.skin = 0x123456;
			check(AvatarSpec.decode(a.encode()).encode().equals(a.encode()), "round trip");
			check(a.encode().length() <= AvatarSpec.MAX_ENCODED, "length");
			for (String bad : new String[]{null, "", "1", a.encode() + "|", a.encode().replace("|97", "|900"), a.encode().replace("123456", "zz3456"), "9".repeat(500), a.encode().replaceFirst("\\|7\\|", "|77|"), a.encode().replaceFirst("\\|7\\|", "|-1|")}) check(AvatarSpec.decode(bad) == null, "accepted " + bad);
		});
		test("tree text round trip for every preset and size", () -> {
			for (TreeDecor.Preset p : TreeDecor.Preset.values()) for (TreeShape.Size s : TreeShape.Size.values()) {
				TreeDecor d = TreeDecor.preset(p, s);
				String e = d.encode();
				check(e.length() < TreeDecor.MAX_ENCODED, "too long " + e.length());
				check(TreeDecor.decode(e, s.points).encode().equals(e), "round trip");
				check(!d.ornaments.isEmpty() && d.ornaments.lastKey() < s.points, "slots");
			}
		});
		test("tree text rejects bad input", () -> {
			String ok = "RCT1;3,0,0,0,0,0,0;5,1,2,0,2,Anna";
			check(TreeDecor.decode(ok, 60) != null, "valid");
			for (String bad : new String[]{null, "", "RCT1", "RCT1;", "RCT1;9,0,0,0,0,0,0", "RCT1;3,99,0,0,0,0,0", "RCT1;3,0,0,0,0,0,0;60,1,2,0,2,", "RCT1;3,0,0,0,0,0,0;-1,1,2,0,2,", "RCT1;3,0,0,0,0,0,0;5,99,2,0,2,", "RCT1;3,0,0,0,0,0,0;5,1,16,0,2,",
					"RCT1;3,0,0,0,0,0,0;5,1,2,0,2,<b>", "RCT1;3,0,0,0,0,0,0;5,1,2,0,2,../../x", "RCT1;3,0,0,0,0,0,0;5,1,2,0,2,A;5,1,2,0,2,B", ok + ",7", "RCT1;3,0,0,0,0,0,0;5,1,2,0,2," + "x".repeat(17), "x".repeat(TreeDecor.MAX_ENCODED + 1)}) check(TreeDecor.decode(bad, 60) == null, "accepted " + bad);
			check(TreeDecor.cleanName("../..\\evil.png\u00a7c").equals("evilpngc"), "clean: " + TreeDecor.cleanName("../..\\evil.png\u00a7c"));
		});
		test("random text never crashes the decoders", () -> {
			java.util.Random r = new java.util.Random(5);
			String abc = "RCT1;,|-0123456789abcdef";
			for (int i = 0; i < 20000; i++) {
				StringBuilder b = new StringBuilder(i % 2 == 0 ? "RCT1;" : "1|");
				for (int j = r.nextInt(60); j > 0; j--) b.append(abc.charAt(r.nextInt(abc.length())));
				TreeDecor.decode(b.toString(), 60);
				AvatarSpec.decode(b.toString());
			}
		});
		test("tree attachment points", () -> {
			for (TreeShape.Size s : TreeShape.Size.values()) {
				TreeShape.Point[] p = TreeShape.points(s);
				check(p.length == s.points, "count");
				for (int i = 0; i < p.length; i++) {
					check(p[i].y() > 0 && p[i].y() < s.height && Math.hypot(p[i].x(), p[i].z()) <= s.radius + .01, "inside");
					check(TreeShape.nearest(s, p[i].x(), p[i].y(), p[i].z(), k -> true) == i, "nearest finds itself");
				}
				check(TreeShape.nearest(s, 50, 50, 50, k -> true) == -1, "far away");
				check(TreeShape.nearest(s, p[0].x(), p[0].y(), p[0].z(), k -> false) == -1, "nothing allowed");
				for (int[] c : TreeShape.cells(s)) check(Math.abs(c[0]) <= 3 && Math.abs(c[2]) <= 3 && c[1] >= 0 && c[1] <= 7, "cell fits its block state");
			}
		});
		test("tree meshes stay inside their budget", () -> {
			for (TreeShape.Variety v : TreeShape.Variety.values()) for (TreeShape.Size s : TreeShape.Size.values()) {
				int a = TreeShape.foliage(v, s, 0).quadCount, b = TreeShape.foliage(v, s, 1).quadCount, c = TreeShape.foliage(v, s, 2).quadCount;
				check(a <= 1600 && b < a && c < b, v + " " + s + " " + a + "/" + b + "/" + c);
			}
		});
		test("skin analysis", () -> {
			int[] p = new int[4096];
			java.util.Arrays.fill(p, 0xFF4A2F1E);
			for (int y = 10; y < 16; y++) for (int x = 8; x < 16; x++) p[y * 64 + x] = 0xFFD9A27E;
			for (int y = 16; y < 32; y++) for (int x = 16; x < 40; x++) p[y * 64 + x] = 0xFF108080;
			for (int y = 16; y < 32; y++) for (int x = 40; x < 56; x++) p[y * 64 + x] = y < 24 ? 0xFF108080 : 0xFFD9A27E;
			p[12 * 64 + 10] = 0xFF3050C0;
			for (int i = 32 * 64; i < 4096; i++) p[i] = 0;
			for (int y = 0; y < 16; y++) for (int x = 32; x < 64; x++) p[y * 64 + x] = 0;
			SkinAnalyzer.Result r = SkinAnalyzer.analyze(p, 64, 64, false);
			check(r.skin == 0xD9A27E, "skin " + Integer.toHexString(r.skin));
			check(r.hair == 0x4A2F1E, "hair " + Integer.toHexString(r.hair));
			check(r.eyes == 0x3050C0, "eyes " + Integer.toHexString(r.eyes));
			check(r.top == 0x108080, "top " + Integer.toHexString(r.top));
			check(!r.armBare[0] && r.armBare[8], "sleeve length");
			check(AvatarBaker.resolve(new AvatarSpec(), r).topStyle == AvatarSpec.Top.TSHIRT, "short sleeves become a t-shirt");
			SkinAnalyzer.analyze(java.util.Arrays.copyOf(p, 2048), 64, 32, false);
			try {
				SkinAnalyzer.analyze(new int[100], 10, 10, false);
				throw new AssertionError("accepted a wrong size");
			} catch (IllegalArgumentException expected) {
				// good
			}
		});
		test("every avatar option builds a valid mesh and texture", () -> {
			for (AvatarSpec.Hair h : AvatarSpec.Hair.values()) for (int lod = 0; lod < 3; lod++) mesh(s -> s.hairStyle = h, lod);
			for (AvatarSpec.Top h : AvatarSpec.Top.values()) mesh(s -> s.topStyle = h, 1);
			for (AvatarSpec.Hat h : AvatarSpec.Hat.values()) mesh(s -> s.hat = h, 0);
			for (AvatarSpec.Neck h : AvatarSpec.Neck.values()) mesh(s -> s.neck = h, 0);
			for (AvatarSpec.Shoes h : AvatarSpec.Shoes.values()) mesh(s -> s.shoeStyle = h, 0);
			for (AvatarSpec.Body h : AvatarSpec.Body.values()) mesh(s -> s.body = h, 2);
			for (AvatarSpec.Face h : AvatarSpec.Face.values()) mesh(s -> s.face = h, 0);
		});
		test("gift locks", () -> {
			MonthDay eve = MonthDay.of(12, 24), day = MonthDay.of(12, 25);
			ZoneId ny = GiftLock.zone("America/New_York");
			check(ny.getId().equals("America/New_York") && GiftLock.zone("Not/AZone") != null, "zones");
			check(!GiftLock.CHRISTMAS_DAY.canOpen(at("2026-12-24T23:59:59", ny), eve, day), "one second early");
			check(GiftLock.CHRISTMAS_DAY.canOpen(at("2026-12-25T00:00:00", ny), eve, day), "midnight");
			check(GiftLock.CHRISTMAS_EVE.canOpen(at("2026-12-24T08:00:00", ny), eve, day), "eve");
			check(GiftLock.CHRISTMAS_DAY.canOpen(at("2027-01-05T08:00:00", ny), eve, day), "late opening");
			check(!GiftLock.CHRISTMAS_EVE.canOpen(at("2026-07-01T08:00:00", ny), eve, day), "summer");
			check(GiftLock.NONE.canOpen(at("2026-07-01T08:00:00", ny), eve, day), "no lock");
			check(GiftLock.day("13-40", eve).equals(eve) && GiftLock.day("01-06", eve).equals(MonthDay.of(1, 6)), "date parsing");
		});
		test("optimisation wizard picks the best profile that held the target", () -> {
			OptimizationWizard w = new OptimizationWizard(30, 1, 2);
			while (!w.done()) w.frame(switch (w.current()) {
				case POTATO -> 12f;
				case LOW -> 22f;
				case BALANCED -> 30f;
				default -> 48f;
			});
			check(w.recommendation() == QualityProfile.BALANCED, "got " + w.recommendation());
			OptimizationWizard slow = new OptimizationWizard(60, 1, 2);
			while (!slow.done()) slow.frame(90f);
			check(slow.recommendation() == QualityProfile.POTATO && slow.measured(QualityProfile.LOW) == 0, "slow computer stops early");
		});
		test("frame statistics", () -> {
			FrameStats f = new FrameStats();
			for (int i = 0; i < 99; i++) f.add(10);
			f.add(60);
			check(Math.abs(f.average() - 10.5f) < .01 && f.spikes() == 1 && f.percentile(.99f) == 60 && f.at(0) == 60, "values");
		});
		test("config survives damage", () -> {
			Path p = Files.createTempDirectory("rc").resolve("a/test.properties");
			Cfg c = new Cfg();
			c.number = 7;
			c.kind = GiftLock.CHRISTMAS_EVE;
			c.text = "C:\\x = y";
			c.save(p);
			Cfg d = new Cfg();
			d.load(p);
			check(d.number == 7 && d.kind == GiftLock.CHRISTMAS_EVE && d.text.equals(c.text), "round trip " + d.text);
			Files.writeString(p, "number=abc\nkind=NOPE\nunknown=1\nflag=maybe\n");
			d = new Cfg();
			d.load(p);
			check(d.number == 3 && d.kind == GiftLock.NONE && d.flag, "defaults");
		});
		System.out.println("CORE TESTS: " + passed + " passed, " + failed + " failed");
		if (failed > 0) System.exit(1);
	}

	public static final class Cfg extends RcConfig {
		public int number = 3;
		public boolean flag = true;
		public String text = "";
		public GiftLock kind = GiftLock.NONE;
	}

	private static ZonedDateTime at(String s, ZoneId z) {
		return java.time.LocalDateTime.parse(s).atZone(z);
	}

	private static void mesh(java.util.function.Consumer<AvatarSpec> edit, int lod) {
		AvatarSpec s = new AvatarSpec();
		edit.accept(s);
		s = AvatarBaker.resolve(s, null);
		HumanMesh h = new HumanMesh(s, lod);
		MeshData m = h.mesh;
		check(m.quadCount > 300 && m.quadCount < (lod == 0 ? 11000 : lod == 1 ? 4000 : 1500), "quads " + m.quadCount + " lod " + lod);
		for (int i = 0; i < m.quadCount * 4; i++) check(m.quads[i] >= 0 && m.quads[i] < m.verts, "index");
		for (int i = 0; i < m.verts; i++) {
			for (int k = 0; k < 3; k++) check(Float.isFinite(m.pos[i * 3 + k]) && Float.isFinite(m.nrm[i * 3 + k]), "finite");
			check(m.uv[i * 2] >= 0 && m.uv[i * 2] <= 1 && m.uv[i * 2 + 1] >= 0 && m.uv[i * 2 + 1] <= 1, "uv");
			check(m.pos[i * 3 + 1] < 24.3f && m.pos[i * 3 + 1] > -13, "height " + m.pos[i * 3 + 1]);
			check(m.bone0[i] >= 0 && m.bone0[i] < HumanMesh.BONES && m.bone1[i] >= 0 && m.bone1[i] < HumanMesh.BONES, "bone");
		}
		if (lod == 1) check(AvatarBaker.bake(s, null, 64).length == 4096, "texture");
	}
}
