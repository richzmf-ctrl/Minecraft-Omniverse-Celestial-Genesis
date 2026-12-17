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
		results.add(entry("32", "Preservation of modified chunks", kept ? "PASS" : "FAIL", "player-modified spawn chunk reloaded from save, not regenerated"));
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
