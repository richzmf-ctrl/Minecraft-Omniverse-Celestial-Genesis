package com.zmftech.omniverse.mc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import com.zmftech.omniverse.core.data.OmniStats;
import com.zmftech.omniverse.core.geo.VerticalScale;
import com.zmftech.omniverse.core.plan.ChunkPlan;
import com.zmftech.omniverse.core.plan.ChunkPlanner;
import com.zmftech.omniverse.core.util.Json;

/**
 * Headless end-to-end test, run on a real dedicated server with REAL downloaded data
 * (enabled with -Dzmf.smoketest=true; used by the GitHub Actions "smoke-test" job).
 *
 * Phase 1: generates real chunks in every continent through the actual Minecraft chunk pipeline,
 *          verifies the placed blocks, places a marker block, then stops (vanilla saves the world).
 * Phase 2 (next start): verifies the marker block survived save + restart.
 * Results: zmf_smoketest.json in the server run directory. Every entry is PASS, FAIL or NOT RUN.
 */
public final class SmokeTest {
	record Region(String test, String name, double lat, double lon) {
	}

	static final List<Region> REGIONS = List.of(
			new Region("22", "Williamson NY (spawn)", 43.2237, -77.1864),
			new Region("22", "Rochester NY downtown", 43.1566, -77.6088),
			new Region("22", "Webster NY", 43.2123, -77.4300),
			new Region("22", "Brockport NY", 43.2134, -77.9392),
			new Region("22", "Manhattan, New York", 40.7580, -73.9855),
			new Region("23", "Paris, Europe", 48.8584, 2.2945),
			new Region("24", "Tokyo, Asia", 35.6586, 139.7454),
			new Region("25", "Giza, Africa", 29.9792, 31.1342),
			new Region("26", "Rio de Janeiro, South America", -22.9519, -43.2105),
			new Region("27", "Sydney, Australia", -33.8568, 151.2153),
			new Region("28", "McMurdo, Antarctica", -77.8463, 166.6682),
			new Region("9", "Mount Everest region (mountain)", 27.9881, 86.9250),
			new Region("13", "North Pacific (ocean bathymetry)", 30.0, -150.0));

	private SmokeTest() {
	}

	public static void run(MinecraftServer server) {
		Path dir = Path.of("").toAbsolutePath();
		Path marker = dir.resolve("zmf_smoketest_phase1.json");
		Map<String, Object> report = new LinkedHashMap<>();
		List<Object> results = new ArrayList<>();
		report.put("mod", "ZMF Omniverse " + Omniverse.VERSION);
		report.put("note", "Real downloaded data, real Minecraft chunk pipeline, dedicated server, no client.");
		ServerLevel level = server.overworld();
		EarthChunkGenerator gen = TravelService.generator(server);
		if (gen == null) {
			results.add(entry("2", "Omniverse Earth world type in use", "FAIL", "overworld generator is " + level.getChunkSource().getGenerator().getClass().getName()));
			finish(server, dir, report, results, false);
			return;
		}
		results.add(entry("1", "Mod startup on dedicated server", "PASS", "server started with mod"));
		results.add(entry("2", "Omniverse Earth 2026 world creation", "PASS", "generator " + gen.getClass().getSimpleName() + " origin " + gen.originName()));
		try {
			if (Files.exists(marker)) phase2(level, marker, results);
			else phase1(level, gen, marker, results);
		} catch (Throwable t) {
			results.add(entry("-", "smoke test crashed", "FAIL", t.toString()));
		}
		report.put("downloadedMB", OmniStats.bytesDownloaded.get() / 1048576.0);
		report.put("requests", OmniStats.requests.get());
		report.put("requestFailures", OmniStats.requestFailures.get());
		report.put("chunksPlanned", OmniStats.chunksPlanned.get());
		report.put("approximateChunks", OmniStats.chunksApproximate.get());
		report.put("avgPlanMs", OmniStats.avgPlanMillis());
		report.put("measuredMspt", OmniverseMod.measuredMspt);
		finish(server, dir, report, results, true);
	}

	private static void phase1(ServerLevel level, EarthChunkGenerator gen, Path marker, List<Object> results) throws Exception {
		for (Region r : REGIONS) {
			long t0 = System.nanoTime();
			double[] b = gen.projection().toBlock(r.lat(), r.lon());
			int bx = (int) Math.floor(b[0]), bz = (int) Math.floor(b[1]);
			LevelChunk chunk = level.getChunk(bx >> 4, bz >> 4);
			ChunkPlan plan = gen.planner().recentPlan(bx >> 4, bz >> 4);
			double secs = (System.nanoTime() - t0) / 1e9;
			if (plan == null) {
				results.add(entry(r.test(), r.name(), "FAIL", "chunk generated but no plan recorded"));
				continue;
			}
			int lx = bx & 15, lz = bz & 15;
			int top = plan.top(lx, lz, false);
			BlockState atTop = chunk.getBlockState(new BlockPos(bx, top, bz));
			int seabed = top;
			while (seabed > VerticalScale.MIN_Y && chunk.getBlockState(new BlockPos(bx, seabed, bz)).is(Blocks.WATER)) seabed--;
			int bedrockY = Integer.MIN_VALUE;
			for (int y = seabed; y >= VerticalScale.MIN_Y; y--) {
				if (chunk.getBlockState(new BlockPos(bx, y, bz)).is(Blocks.BEDROCK)) {
					bedrockY = y;
					break;
				}
			}
			boolean floorBedrock = bedrockY != Integer.MIN_VALUE;
			int solid = 0;
			if (floorBedrock) for (int y = bedrockY + 1; y <= bedrockY + 32; y++) if (!chunk.getBlockState(new BlockPos(bx, y, bz)).isAir()) solid++;
			boolean ok = !atTop.isAir() && solid >= 32 && floorBedrock && !plan.approximate;
			String detail = String.format(java.util.Locale.ROOT,
					"block %d,%d top Y %d = %s; solid crust above bedrock: %d/32; bedrock floor: %s; buildings %d, road cols %d, water cols %d, trees %d; approximate: %s; features missing: %s; %.1f s",
					bx, bz, top, atTop.getBlock().getDescriptionId(), solid, floorBedrock, plan.buildings, plan.roads, plan.waterColumns, plan.trees, plan.approximate, plan.featuresMissing, secs);
			results.add(entry(r.test(), r.name(), ok ? "PASS" : "FAIL", detail));
			if (r.name().startsWith("Williamson")) {
				results.add(entry("11", "Solid 32-block terrain at spawn", solid >= 32 ? "PASS" : "FAIL", "solid crust blocks above bedrock: " + solid));
			}
			if (r.test().equals("13")) {
				int water = 0;
				for (int y = top; y > seabed; y--) if (chunk.getBlockState(new BlockPos(bx, y, bz)).is(Blocks.WATER)) water++;
				results.add(entry("12", "Ocean water column present", water > 10 ? "PASS" : "FAIL", water + " water blocks from sea surface Y " + top + " down to seabed Y " + seabed + " (" + chunk.getBlockState(new BlockPos(bx, seabed, bz)).getBlock().getDescriptionId() + ")"));
			}
		}
		// Persistence: mark the spawn column and let vanilla save on shutdown.
		EarthChunkGenerator g = gen;
		int top = g.surfaceY(0, 0);
		BlockPos p = new BlockPos(0, top + 1, 0);
		level.setBlock(p, Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("x", 0);
		m.put("y", p.getY());
		m.put("z", 0);
		Files.writeString(marker, Json.write(m), StandardCharsets.UTF_8);
		// LivingHuman: create a fictional human record + body near spawn.
		var h = com.zmftech.omniverse.core.human.NameBank.stranger(new java.util.Random(42), 43.2, -77.4);
		h.origin = "created";
		h.remember("smoke-test memory");
		h.homeX = 3.5;
		h.homeZ = 3.5;
		h.homeY = top + 1;
		HumanService.store().put(h);
		HumanService.spawn(level, h);
		boolean body = level.getEntity(h.id) != null;
		results.add(entry("H1", "AI human body spawns (Mannequin)", body ? "PASS" : "FAIL", h.name() + (body ? " spawned as " + level.getEntity(h.id).getType() : " - summon failed")));
		HumanService.store().save();
		m.put("human", h.id.toString());
		v012phase1(level, gen, top, m, results);
		Files.writeString(marker, Json.write(m), StandardCharsets.UTF_8);
		results.add(entry("39", "Save and restart persistence", "NOT RUN", "phase 1 placed a diamond block at " + p.toShortString() + "; phase 2 (second server start) verifies it"));
	}

	private static void phase2(ServerLevel level, Path marker, List<Object> results) throws Exception {
		Map<String, Object> m = Json.obj(Json.parse(Files.readString(marker)));
		BlockPos p = new BlockPos((int) Json.num(m.get("x"), 0), (int) Json.num(m.get("y"), 0), (int) Json.num(m.get("z"), 0));
		boolean kept = level.getChunk(p.getX() >> 4, p.getZ() >> 4).getBlockState(p).is(Blocks.DIAMOND_BLOCK);
		results.add(entry("39", "Save and restart persistence", kept ? "PASS" : "FAIL", "diamond block at " + p.toShortString() + (kept ? " survived restart" : " missing after restart")));
		if (m.get("human") != null) {
			java.util.UUID hid = java.util.UUID.fromString((String) m.get("human"));
			var h = HumanService.store().get(hid);
			boolean ok = h != null && h.memories.contains("smoke-test memory");
			results.add(entry("H2", "AI human identity + memory persist across restart", ok ? "PASS" : "FAIL", ok ? h.name() + " reloaded with memory" : "record missing"));
		}
		v012phase2(level, m, results);
		results.add(entry("32", "Preservation of modified chunks", kept ? "PASS" : "FAIL", "player-modified spawn chunk reloaded from save, not regenerated"));
	}

	static final String FAKE_PLAYER = "00000000-0000-0000-0000-00000000ca5e";

	/** V0.1.2 systems on a real dedicated server: real building types + interiors, gardens, stores, spells, homes. */
	private static void v012phase1(ServerLevel level, EarthChunkGenerator gen, int top, Map<String, Object> m, List<Object> results) {
		// ArchitectureDNA on real data: building types around Williamson + Webster from mapped POIs
		try {
			int verified = 0, estimated = 0, stores = 0, pois = 0;
			java.util.Map<String, Integer> types = new java.util.TreeMap<>();
			for (double[] ll : new double[][] {{43.2384, -77.1873}, {43.2123, -77.4300}}) {
				int z = com.zmftech.omniverse.core.data.VectorTileSource.Z;
				int tx = com.zmftech.omniverse.core.geo.WebMercator.tileX(ll[1], z), ty = com.zmftech.omniverse.core.geo.WebMercator.tileY(ll[0], z);
				for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) {
					var t = Omniverse.vectors().tile(tx + dx, ty + dy).get(60, java.util.concurrent.TimeUnit.SECONDS);
					pois += t.pois.size();
					for (var poi : t.pois) if (com.zmftech.omniverse.core.store.StoreCatalog.typeFor(poi.cls(), poi.subclass()) != null) stores++;
					for (var f : t.features) if (f.kind == com.zmftech.omniverse.core.data.OsmModel.Kind.BUILDING) {
						if ("yes".equals(f.tag("zmf:estimated"))) estimated++;
						else verified++;
						types.merge(f.tag("building"), 1, Integer::sum);
					}
				}
			}
			results.add(entry("A1", "Real building typing (Williamson + Webster, 18 map tiles)", verified + estimated > 0 ? "PASS" : "FAIL",
					(verified + estimated) + " buildings: " + verified + " typed from mapped places, " + estimated + " size-estimated; types " + types + "; " + pois + " mapped places, " + stores + " of them stores"));
			results.add(entry("S0", "Mapped stores found near Williamson/Webster", stores > 0 ? "PASS" : "FAIL", stores + " real shops (OpenStreetMap) usable as LivingStores locations"));
		} catch (Exception e) {
			results.add(entry("A1", "Real building typing", "FAIL", e.toString()));
		}
		int furniture = 0, buildings = 0;
		for (ChunkPlanner pl : Omniverse.planners()) for (int cx = -4; cx <= 4; cx++) for (int cz = -4; cz <= 4; cz++) {
			level.getChunk(cx, cz);
			ChunkPlan plan = pl.recentPlan(cx, cz);
			if (plan != null) {
				furniture += plan.furniture;
				buildings += plan.buildings;
			}
		}
		results.add(entry("A2", "Furnished interiors generated (spawn area 9x9 chunks)", furniture > 0 ? "PASS" : buildings == 0 ? "NOT RUN" : "FAIL", furniture + " furniture blocks in " + buildings + " building parts"));
		// BotanicalDNA: farmland + basil, Celestial growth, persistence
		BlockPos soil = new BlockPos(6, top, 6);
		level.setBlock(soil, Blocks.FARMLAND.defaultBlockState(), 3);
		level.setBlock(soil.above(), Blocks.AIR.defaultBlockState(), 3);
		var oldMode = Omniverse.config().growthMode;
		Omniverse.config().growthMode = com.zmftech.omniverse.core.data.OmniConfig.GrowthMode.CELESTIAL;
		var planting = GardenService.plantAt(level, soil.above(), "basil", FAKE_PLAYER);
		planting.moisture = 1; // watered with the Watering Can
		planting.lastRealMillis -= 130_000; // as if 130 s passed
		GardenService.update(level.getServer());
		Omniverse.config().growthMode = oldMode;
		BlockState crop = level.getBlockState(soil.above());
		int age = crop.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.AGE_7) ? crop.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AGE_7) : -1;
		results.add(entry("G1", "Plant basil, grow (Celestial mode, 130 s elapsed) to harvest", age == 7 ? "PASS" : "FAIL", crop.getBlock().getDescriptionId() + " age " + age));
		var lav = GardenService.plantAt(level, soil.above().east(2), "lavender", FAKE_PLAYER);
		level.setBlock(soil.east(2), Blocks.FARMLAND.defaultBlockState(), 3);
		lav.progress = 0.3;
		GardenService.store().save();
		m.put("garden", List.of(soil.getX(), soil.getY() + 1, soil.getZ()));
		// LivingStores: ledger purchase + persistence
		var L = StoreService.ledger();
		var st = L.register(new com.zmftech.omniverse.core.store.StoreLedger.Store("fic:smoke", "Smoke Test Garden Center (fictional)", com.zmftech.omniverse.core.store.StoreCatalog.Type.GARDEN_CENTER, false, 43.2384, -77.1873));
		long now = System.currentTimeMillis();
		boolean ok = true;
		for (String seed : new String[] {"basil_seeds", "mint_seeds", "rosemary_seeds", "lavender_seeds"})
			ok &= L.buy(FAKE_PLAYER, st.id(), "zmf_omniverse:" + seed, 1, now) == com.zmftech.omniverse.core.store.StoreLedger.Result.OK && OmniContent.byId("zmf_omniverse:" + seed) != net.minecraft.world.item.Items.AIR;
		L.save();
		results.add(entry("S1", "Buy basil, mint, rosemary, lavender seeds with virtual money", ok ? "PASS" : "FAIL", "balance now " + com.zmftech.omniverse.core.store.StoreCatalog.money(L.balance(FAKE_PLAYER))));
		m.put("balance", (double) L.balance(FAKE_PLAYER));
		// WitchcraftDNA: custom spell saved to a Book of Shadows
		var book = WitchcraftService.book(java.util.UUID.fromString(FAKE_PLAYER));
		var sp = new com.zmftech.omniverse.core.witch.Spell();
		sp.name = "Smoke Garden Song";
		sp.incantation = "basil and mint grow green";
		sp.effect = com.zmftech.omniverse.core.witch.Spell.Effect.GARDEN_GROWTH;
		book.addSpell(sp);
		book.save();
		results.add(entry("W1", "Custom spell saved to Book of Shadows", sp.validate().isEmpty() ? "PASS" : "FAIL", book.spells.size() + " spells"));
		// Homes
		HomeService.registry().claim(FAKE_PLAYER, "minecraft:overworld", 0, top + 1, 0, 43.2384, -77.1873, "Williamson, NY", now).rooms.add("Witchcraft room @ 1 " + (top + 1) + " 1");
		HomeService.registry().save();
		// item registry sanity
		int missing = 0;
		for (var herb : com.zmftech.omniverse.core.garden.BotanyCatalog.HERBS) {
			if (OmniContent.byId("zmf_omniverse:" + herb.id() + "_seeds") == net.minecraft.world.item.Items.AIR) missing++;
			if (OmniContent.byId("zmf_omniverse:dried_" + herb.id()) == net.minecraft.world.item.Items.AIR) missing++;
		}
		for (String t : List.of("human_creation_crystal", "voice_dna_editor", "communication_device", "realityskin_controller", "storage_performance_manager", "earth_property_deed",
				"gardening_journal", "seed_catalog", "watering_can", "gardening_trowel", "herb_basket", "drying_rack", "mortar_and_pestle", "book_of_shadows", "witchcraft_workstation",
				"spell_creation_table", "ritual_calendar", "crystal_collection", "tarot_deck", "virtual_wallet"))
			if (OmniContent.byId("zmf_omniverse:" + t) == net.minecraft.world.item.Items.AIR) missing++;
		results.add(entry("I1", "All V0.1.2 items registered (20 spec items + 30 seeds + 30 dried herbs)", missing == 0 ? "PASS" : "FAIL", missing + " missing"));
	}

	private static void v012phase2(ServerLevel level, Map<String, Object> m, List<Object> results) {
		List<Object> g = Json.arr(m.get("garden"));
		if (g != null) {
			BlockPos at = new BlockPos((int) Json.num(g.get(0), 0), (int) Json.num(g.get(1), 0), (int) Json.num(g.get(2), 0));
			var pl = GardenService.store().get(at.getX(), at.getY(), at.getZ());
			BlockState s = level.getChunk(at.getX() >> 4, at.getZ() >> 4).getBlockState(at);
			boolean ok = pl != null && pl.progress >= 1 && s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.AGE_7);
			var lav = GardenService.store().get(at.getX() + 2, at.getY(), at.getZ());
			results.add(entry("G2", "Garden records + crops persist across restart", ok && lav != null ? "PASS" : "FAIL", "basil " + (pl == null ? "missing" : pl.progress * 100 + "%") + ", lavender " + (lav == null ? "missing" : Math.round(lav.progress * 100) + "%") + ", block " + s.getBlock().getDescriptionId()));
		}
		if (m.get("balance") != null) {
			long want = (long) Json.num(m.get("balance"), -1), have = StoreService.ledger().balance(FAKE_PLAYER);
			results.add(entry("S2", "Wallet balance + store persist across restart", want == have && StoreService.ledger().store("fic:smoke") != null ? "PASS" : "FAIL", "expected " + want + " cents, got " + have));
		}
		var book = WitchcraftService.book(java.util.UUID.fromString(FAKE_PLAYER));
		boolean spell = book.matchIncantation("basil and mint grow green", 0.9) != null;
		results.add(entry("W2", "Book of Shadows + custom spell persist; incantation matches", spell ? "PASS" : "FAIL", book.spells.size() + " spells"));
		var home = HomeService.registry().get(FAKE_PLAYER);
		results.add(entry("P1", "Home + named rooms persist", home != null && !home.rooms.isEmpty() ? "PASS" : "FAIL", home == null ? "missing" : home.address + ", " + home.rooms));
	}

	private static Map<String, Object> entry(String id, String name, String status, String detail) {
		Map<String, Object> e = new LinkedHashMap<>();
		e.put("criterion", id);
		e.put("name", name);
		e.put("status", status);
		e.put("detail", detail);
		OmniverseMod.LOG.info("ZMF-SMOKE {} [{}] {} :: {}", status, id, name, detail);
		return e;
	}

	private static void finish(MinecraftServer server, Path dir, Map<String, Object> report, List<Object> results, boolean ok) {
		report.put("results", results);
		String name = Files.exists(dir.resolve("zmf_smoketest_phase1_report.json")) ? "zmf_smoketest_phase2_report.json" : "zmf_smoketest_phase1_report.json";
		try {
			Files.writeString(dir.resolve(name), Json.write(report), StandardCharsets.UTF_8);
		} catch (Exception e) {
			OmniverseMod.LOG.error("could not write smoke test report", e);
		}
		server.halt(false);
	}
}
