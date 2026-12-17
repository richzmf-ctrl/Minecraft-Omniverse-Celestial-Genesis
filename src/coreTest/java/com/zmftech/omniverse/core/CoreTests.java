package com.zmftech.omniverse.core;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;

import com.zmftech.omniverse.core.data.DiskCache;
import com.zmftech.omniverse.core.data.HttpFetcher;
import com.zmftech.omniverse.core.data.OmniConfig;
import com.zmftech.omniverse.core.data.OsmModel;
import com.zmftech.omniverse.core.data.OsmTileService;
import com.zmftech.omniverse.core.data.TerrariumElevation;
import com.zmftech.omniverse.core.geo.GeoAddress;
import com.zmftech.omniverse.core.geo.GeoProjection;
import com.zmftech.omniverse.core.geo.VerticalScale;
import com.zmftech.omniverse.core.geo.WebMercator;
import com.zmftech.omniverse.core.plan.ChunkPlan;
import com.zmftech.omniverse.core.plan.ChunkPlanner;
import com.zmftech.omniverse.core.plan.Governor;
import com.zmftech.omniverse.core.plan.Mat;
import com.zmftech.omniverse.core.util.Json;

/**
 * Dependency-free test suite for the EarthDNA core. Runs with plain `java` (no JUnit, no Minecraft)
 * and from Gradle via the `coreTest` task. Network is never used: the integration tests run the real
 * loading code in OFFLINE mode against synthetic fixture tiles written into the source cache.
 */
public final class CoreTests {
	static int pass, fail;
	static final List<String> results = new ArrayList<>();

	public static void main(String[] args) throws Exception {
		run("projection: origin maps to block 0,0", CoreTests::originZero);
		run("projection: round trip lat/lon <-> block (1e-7 deg) worldwide", CoreTests::roundTrip);
		run("projection: east-west scale is exactly 1 block = 1 m", CoreTests::ewScale);
		run("projection: north-south scale 1:1 on central meridian, <0.1% error at 100 km", CoreTests::nsScale);
		run("projection: entire planet fits inside the Minecraft world border", CoreTests::fitsBorder);
		run("projection: seam / beyond-pole positions are reported off-planet", CoreTests::offPlanet);
		run("vertical: 1:1 between -200 m and 1200 m, monotonic, Everest & Challenger Deep in range", CoreTests::vertical);
		run("address: persistent quadkey address round trip incl. poles & date line", CoreTests::address);
		run("webmercator: tile math matches reference values", CoreTests::mercator);
		run("json: parse + write round trip", CoreTests::json);
		run("terrarium: PNG decode (R*256+G+B/256-32768) exact", CoreTests::terrarium);
		run("osm: Overpass way + relation parsing, multipolygon ring assembly", CoreTests::osmParse);
		run("osm: classification of tags", CoreTests::classify);
		run("buildings: height from tags and documented defaults", CoreTests::heights);
		run("integration (fixtures, OFFLINE): terrain, 64-block crust, bedrock floor", CoreTests::integrationTerrain);
		run("integration (fixtures, OFFLINE): building footprint walls/roof/door/lights", CoreTests::integrationBuilding);
		run("integration (fixtures, OFFLINE): road paved at ground level", CoreTests::integrationRoad);
		run("integration (fixtures, OFFLINE): lake water level + solid bed", CoreTests::integrationLake);
		run("integration (fixtures, OFFLINE): ocean below sea level with seabed", CoreTests::integrationOcean);
		run("integration (fixtures, OFFLINE): forest trees inside chunk bounds", CoreTests::integrationTrees);
		run("integration: identical plans across runs (deterministic regeneration)", CoreTests::determinism);
		run("offline mode: missing data -> clearly-flagged approximate chunk, no network", CoreTests::offlineFallback);
		run("speed controller: PAUSE holds generation, NORMAL resumes it", CoreTests::pauseResume);
		run("disk cache: LRU eviction respects cap", CoreTests::diskEviction);
		run("atlas: coordinate parsing (decimal + N/S/E/W) and Nominatim response parsing", CoreTests::geocoder);
		run("omniverse hierarchy: stable ids, Earth implemented, others flagged not implemented", CoreTests::hierarchy);
		run("landmarks: every directory entry has id + coordinates or a geocode query", CoreTests::landmarks);
		run("vector tiles: OpenMapTiles MVT decode -> buildings (height), bridge road, rail, ocean, forest with hole", CoreTests::vectorTiles);
		run("astronomy: sun, moon, 5 planets vs PyEphem reference (2026-12-17 03:00 UTC)", CoreTests::astronomy);
		run("astronomy: real Moon phase -> Minecraft phase, local clock -> Minecraft day time", CoreTests::skyTime);
		run("kitchen: 100 foods, 30 drinks, 27 crops; every ingredient is producible or vanilla", CoreTests::kitchen);
		run("vehicles: catalogue scales models to real lengths", CoreTests::vehicles);
		run("humans: generated strangers are complete fictional records", CoreTests::humanGen);
		run("humans: store round-trips memories, history, relationship to disk", CoreTests::humanStore);
		run("humans: local AI endpoint (stub OpenAI-compatible server) is used and <think> stripped", CoreTests::humanBrainModel);
		run("humans: unreachable AI gives labelled fallback, never fake model output", CoreTests::humanBrainFallback);
		run("architecture: POI inside footprint types the building (verified); others estimated by size", CoreTests::architecture);
		run("architecture: furnished interiors per building type, deterministic", CoreTests::interiors);
		run("garden: 30 plants; growth modes real/minecraft/accelerated/celestial; unloaded elapsed time; moisture", CoreTests::garden);
		run("garden: plantings persist to disk and reload", CoreTests::gardenStore);
		run("stores: POI -> store type; assortments; atomic purchase; funds/stock/not-sold checks; restock; persistence", CoreTests::stores);
		run("stores: AI employee prompt lists only items really in stock", CoreTests::storeAi);
		run("spells: validation, fuzzy incantation match, moon factor, Book of Shadows persistence", CoreTests::spells);
		run("lunar calendar: phase names and next full moon / solstice", CoreTests::lunar);
		run("humancreator v2: traits, template round-trip, duplicate gets new identity + empty memory, V0.1.1 migration", CoreTests::creatorV2);
		run("humancreator v2: local skin composer makes a 64x64 skin; reference photo colour suggestion", CoreTests::skin);
		run("voicedna: random profiles differ, pronunciation dictionary, prosody", CoreTests::voice);
		run("homes: claim, household, persistence", CoreTests::homes);
		run("population tiers: abstract activity by hour", CoreTests::tiers);
		run("config: storage presets set geographic cache caps", CoreTests::storagePresets);

		System.out.println();
		for (String r : results) System.out.println(r);
		System.out.printf(Locale.ROOT, "%nCORE TESTS: %d passed, %d failed%n", pass, fail);
		if (fail > 0) System.exit(1);
		System.exit(0);
	}

	interface T {
		void run() throws Exception;
	}

	static void run(String name, T t) {
		try {
			t.run();
			pass++;
			results.add("PASS  " + name);
		} catch (Throwable e) {
			fail++;
			results.add("FAIL  " + name + "  -> " + e);
			e.printStackTrace();
		}
	}

	static void check(boolean c, String msg) {
		if (!c) throw new AssertionError(msg);
	}

	static void near(double a, double b, double tol, String msg) {
		if (Math.abs(a - b) > tol) throw new AssertionError(msg + ": " + a + " vs " + b);
	}

	// ------------------------------------------------------------------ geo

	static final double W_LAT = 43.2237, W_LON = -77.1864; // Williamson, NY
	static final GeoProjection P = new GeoProjection(W_LAT, W_LON);

	static void originZero() {
		double[] b = P.toBlock(W_LAT, W_LON);
		near(b[0], 0, 1e-6, "x");
		near(b[1], 0, 1e-6, "z");
	}

	static void roundTrip() {
		java.util.Random r = new java.util.Random(1);
		for (int i = 0; i < 100000; i++) {
			double lat = -89.9 + r.nextDouble() * 179.8, lon = -180 + r.nextDouble() * 360;
			double[] b = P.toBlock(lat, lon);
			double[] g = P.toGeo(b[0], b[1]);
			if (Math.abs(GeoProjection.wrapLon(lon - W_LON)) > 179.999) continue; // exactly on seam
			near(g[0], lat, 1e-7, "lat");
			near(GeoProjection.wrapLon(g[1] - lon), 0, 1e-7, "lon");
		}
	}

	static double haversine(double la1, double lo1, double la2, double lo2) {
		double p1 = Math.toRadians(la1), p2 = Math.toRadians(la2), dp = p2 - p1, dl = Math.toRadians(lo2 - lo1);
		double a = Math.sin(dp / 2) * Math.sin(dp / 2) + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2);
		return 2 * GeoProjection.R * Math.asin(Math.sqrt(a));
	}

	static void ewScale() {
		for (double lat : new double[] {0, 30, 43.2237, 60, 80}) {
			double d = 0.001; // tiny step: arc ~ chord
			double[] a = P.toBlock(lat, W_LON + 10), b = P.toBlock(lat, W_LON + 10 + d);
			double blocks = Math.abs(b[0] - a[0]);
			double meters = GeoProjection.R * Math.cos(Math.toRadians(lat)) * Math.toRadians(d);
			near(blocks / meters, 1.0, 1e-9, "ew scale at lat " + lat);
		}
	}

	static void nsScale() {
		double[] a = P.toBlock(W_LAT, W_LON), b = P.toBlock(W_LAT + 0.01, W_LON);
		near(Math.abs(b[1] - a[1]) / haversine(W_LAT, W_LON, W_LAT + 0.01, W_LON), 1.0, 1e-6, "central meridian");
		double lon100km = W_LON + 100000 / (GeoProjection.METERS_PER_DEG * Math.cos(Math.toRadians(W_LAT)));
		double s = P.distortion(W_LAT, lon100km)[1];
		check(s - 1 < 0.001, "scale at 100 km = " + s);
	}

	static void fitsBorder() {
		for (double lat = -90; lat <= 90; lat += 0.5) {
			for (double lon = -180; lon <= 180; lon += 0.5) {
				double[] b = P.toBlock(lat, lon);
				check(Math.abs(b[0]) < GeoProjection.WORLD_BORDER && Math.abs(b[1]) < GeoProjection.WORLD_BORDER, "outside border at " + lat + "," + lon);
			}
		}
	}

	static void offPlanet() {
		check(!P.isOnPlanet(0, -GeoProjection.R * Math.toRadians(50)), "north of pole");
		check(!P.isOnPlanet(GeoProjection.R * Math.PI * 1.01, 0), "beyond seam");
		check(P.isOnPlanet(1000, 1000), "near origin");
	}

	static void vertical() {
		for (double e = -200; e <= 1200; e += 0.5) near(VerticalScale.toY(e), 63 + e, 1e-9, "1:1 at " + e);
		double prev = -1e9;
		for (double e = -11000; e <= 8900; e += 1) {
			double y = VerticalScale.toY(e);
			check(y >= prev, "monotonic at " + e);
			prev = y;
			check(y >= VerticalScale.MIN_Y && y <= VerticalScale.MAX_Y, "in range at " + e);
		}
		near(VerticalScale.toY(8849), 1990, 0.5, "Everest");
		near(VerticalScale.toY(-10935), -1981, 1.5, "Challenger Deep");
		near(VerticalScale.toElevation(VerticalScale.toY(5000)), 5000, 1e-6, "inverse");
		check(VerticalScale.HEIGHT % 16 == 0 && VerticalScale.MIN_Y % 16 == 0 && VerticalScale.MIN_Y + VerticalScale.HEIGHT <= 2032, "dimension limits");
	}

	static void address() {
		double[][] pts = {{W_LAT, W_LON}, {89.999, 10}, {-89.999, -170}, {0, 179.9999}, {0, -180}, {51.5007, -0.1246}};
		for (double[] p : pts) {
			GeoAddress a = GeoAddress.of(p[0], p[1]);
			double[] c = a.center();
			near(c[0], p[0], 2e-5, "lat " + a);
			near(GeoProjection.wrapLon(c[1] - p[1]), 0, 3e-5, "lon " + a);
			check(a.equals(GeoAddress.of(p[0], p[1])), "stable");
		}
		check(GeoAddress.of(W_LAT, W_LON).toString().startsWith("omniverse:prime/universe:local/earth:prime/2026/q:"), "format");
	}

	static void mercator() {
		check(WebMercator.tileX(-77.1864, 15) == 9358, "tx " + WebMercator.tileX(-77.1864, 15));
		check(WebMercator.tileY(43.2237, 15) == 12012, "ty " + WebMercator.tileY(43.2237, 15));
		double[] b = WebMercator.tileBounds(9358, 12012, 15);
		check(b[0] <= 43.2237 && b[2] >= 43.2237 && b[1] <= -77.1864 && b[3] >= -77.1864, "bounds contain point");
		near(WebMercator.tileLat(0, 0), WebMercator.MAX_LAT, 1e-6, "max lat");
	}

	static void json() {
		Object o = Json.parse("{\"a\":[1,2.5,-3e2,true,null,\"x\\\"y\\u00e9\"],\"b\":{}}");
		Map<String, Object> m = Json.obj(o);
		check(Json.arr(m.get("a")).size() == 6, "array");
		check("x\"y\u00e9".equals(Json.arr(m.get("a")).get(5)), "escapes");
		check(Json.parse(Json.write(o)).equals(o), "round trip");
	}

	// ------------------------------------------------------------------ data

	static byte[] terrariumPng(java.util.function.IntBinaryOperator elevDm) throws Exception {
		BufferedImage img = new BufferedImage(256, 256, BufferedImage.TYPE_INT_RGB);
		for (int y = 0; y < 256; y++) {
			for (int x = 0; x < 256; x++) {
				double e = elevDm.applyAsInt(x, y) / 10.0 + 32768;
				int r = (int) Math.floor(e / 256), g = (int) Math.floor(e) % 256, bl = (int) Math.round((e - Math.floor(e)) * 256) & 255;
				img.setRGB(x, y, (r << 16) | (g << 8) | bl);
			}
		}
		ByteArrayOutputStream bo = new ByteArrayOutputStream();
		ImageIO.write(img, "png", bo);
		return bo.toByteArray();
	}

	static void terrarium() throws Exception {
		byte[] png = terrariumPng((x, y) -> (x - 128) * 1000 + y * 3);
		float[] d = TerrariumElevation.decode(png);
		for (int y = 0; y < 256; y += 17) {
			for (int x = 0; x < 256; x += 13) near(d[y * 256 + x], ((x - 128) * 1000 + y * 3) / 10.0, 0.01, "px " + x + "," + y);
		}
	}

	static String overpassFixture() {
		// Built in block space around Williamson then converted to lat/lon with the projection inverse.
		StringBuilder b = new StringBuilder("{\"version\":0.6,\"elements\":[");
		b.append(way(1001, "{\"building\":\"house\",\"building:levels\":\"2\"}", rect(20, 20, 32, 30))).append(',');
		b.append(way(1002, "{\"highway\":\"residential\",\"name\":\"Test Road\"}", new double[][] {{-200, 8}, {200, 8}})).append(',');
		b.append(way(1003, "{\"natural\":\"water\"}", rect(-90, -90, -50, -50))).append(',');
		b.append(way(1004, "{\"landuse\":\"forest\"}", rect(100, -200, 300, 0))).append(',');
		b.append("{\"type\":\"relation\",\"id\":5,\"bounds\":{\"minlat\":43.2,\"minlon\":-77.2,\"maxlat\":43.21,\"maxlon\":-77.19},\"tags\":{\"type\":\"multipolygon\",\"natural\":\"water\"}}");
		b.append("]}");
		return b.toString();
	}

	static double[][] rect(double x0, double z0, double x1, double z1) {
		return new double[][] {{x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}, {x0, z0}};
	}

	static String way(long id, String tags, double[][] xz) {
		StringBuilder g = new StringBuilder();
		for (int i = 0; i < xz.length; i++) {
			double[] ll = P.toGeo(xz[i][0], xz[i][1]);
			if (i > 0) g.append(',');
			g.append(String.format(Locale.ROOT, "{\"lat\":%.9f,\"lon\":%.9f}", ll[0], ll[1]));
		}
		return "{\"type\":\"way\",\"id\":" + id + ",\"tags\":" + tags + ",\"geometry\":[" + g + "]}";
	}

	static void osmParse() {
		OsmModel.Tile t = OsmTileService.parseTile(1, 2, overpassFixture());
		check(t.features.size() == 4, "4 ways, got " + t.features.size());
		check(t.pendingRelations.contains(5L), "relation queued for geometry fetch");
		String rel = "{\"elements\":[{\"type\":\"relation\",\"id\":7,\"tags\":{\"type\":\"multipolygon\",\"natural\":\"water\"},\"members\":["
				+ "{\"type\":\"way\",\"ref\":1,\"role\":\"outer\",\"geometry\":[{\"lat\":0,\"lon\":0},{\"lat\":0,\"lon\":1},{\"lat\":1,\"lon\":1}]},"
				+ "{\"type\":\"way\",\"ref\":2,\"role\":\"outer\",\"geometry\":[{\"lat\":0,\"lon\":0},{\"lat\":1,\"lon\":0},{\"lat\":1,\"lon\":1}]},"
				+ "{\"type\":\"way\",\"ref\":3,\"role\":\"inner\",\"geometry\":[{\"lat\":0.4,\"lon\":0.4},{\"lat\":0.4,\"lon\":0.6},{\"lat\":0.6,\"lon\":0.6},{\"lat\":0.4,\"lon\":0.4}]}]}]}";
		List<OsmModel.Feature> fs = OsmTileService.parseRelations(rel);
		check(fs.size() == 1, "one relation");
		OsmModel.Feature f = fs.get(0);
		check(f.outer.size() == 1 && f.outer.get(0).closed() && f.outer.get(0).size() == 5, "outer ring assembled from 2 ways: " + f.outer.get(0).size());
		check(f.inner.size() == 1, "inner ring");
		check(f.kind == OsmModel.Kind.WATER_AREA, "water");
		String q = OsmTileService.query(43.2, -77.2, 43.21, -77.19);
		check(q.startsWith("[out:json]") && q.contains("out geom") && q.contains("out tags bb"), "query shape");
	}

	static void classify() {
		check(OsmTileService.classify(1, Map.of("building", "yes"), true).kind == OsmModel.Kind.BUILDING, "building");
		check(OsmTileService.classify(1, Map.of("building", "yes"), false) == null, "open building ignored");
		check(OsmTileService.classify(1, Map.of("highway", "primary"), false).kind == OsmModel.Kind.ROAD, "road");
		check(OsmTileService.classify(1, Map.of("highway", "proposed"), false) == null, "proposed road ignored");
		check(OsmTileService.classify(1, Map.of("waterway", "river"), false).kind == OsmModel.Kind.WATERWAY, "river");
		check(OsmTileService.classify(1, Map.of("landuse", "forest"), true).kind == OsmModel.Kind.LANDCOVER, "forest");
		check(OsmTileService.classify(1, Map.of("amenity", "parking"), true).kind == OsmModel.Kind.PAVED_AREA, "parking");
		check(OsmTileService.classify(1, Map.of("aeroway", "runway"), false).kind == OsmModel.Kind.RUNWAY, "runway");
		check(OsmTileService.classify(1, Map.of("railway", "rail"), false).kind == OsmModel.Kind.RAIL, "rail");
	}

	static void heights() {
		near(ChunkPlanner.buildingHeight(Map.of("building", "yes", "height", "120 m")), 120, 1e-9, "height tag");
		near(ChunkPlanner.buildingHeight(Map.of("building", "yes", "height", "100'")), 30.48, 1e-6, "feet");
		near(ChunkPlanner.buildingHeight(Map.of("building", "apartments", "building:levels", "10")), 33, 1e-9, "levels");
		near(ChunkPlanner.buildingHeight(Map.of("building", "house")), 7.5, 1e-9, "house default");
		near(ChunkPlanner.buildingHeight(Map.of("building", "garage")), 3.5, 1e-9, "garage default");
	}

	// ------------------------------------------------------------------ integration

	record Env(Path dir, OmniConfig cfg, HttpFetcher http, DiskCache disk, TerrariumElevation elev, OsmTileService osm, Governor gov, ChunkPlanner planner) {
		void close() {
			planner.shutdown();
			http.shutdown();
		}
	}

	static Env env(boolean withFixtures) throws Exception {
		Path dir = Files.createTempDirectory("omni-test");
		OmniConfig cfg = new OmniConfig();
		cfg.dataMode = OmniConfig.DataMode.OFFLINE; // guarantees no network access in tests
		cfg.fallbackMode = OmniConfig.FallbackMode.APPROXIMATE_AFTER_TIMEOUT;
		HttpFetcher http = new HttpFetcher(cfg);
		DiskCache disk = new DiskCache(dir, 1L << 30);
		if (withFixtures) {
			int z = cfg.elevationZoom;
			// Elevation: 120 m land, but anything more than 1500 blocks south of the origin is -40 m sea.
			double seaLat = P.latOf(1500);
			int tx0 = WebMercator.tileX(W_LON - 0.2, z), tx1 = WebMercator.tileX(W_LON + 0.2, z);
			int ty0 = WebMercator.tileY(W_LAT + 0.2, z), ty1 = WebMercator.tileY(W_LAT - 0.2, z);
			for (int tx = tx0; tx <= tx1; tx++) {
				for (int ty = ty0; ty <= ty1; ty++) {
					final int fty = ty;
					byte[] png = terrariumPng((x, y) -> {
						double lat = WebMercator.tileLat(fty, z) + (WebMercator.tileLat(fty + 1, z) - WebMercator.tileLat(fty, z)) * (y + 0.5) / 256;
						return lat < seaLat ? -400 : 1200;
					});
					disk.put("terrarium/" + z + "/" + tx + "/" + ty + ".png", png);
				}
			}
			String osmJson = overpassFixture().replace(",{\"type\":\"relation\",\"id\":5,\"bounds\":{\"minlat\":43.2,\"minlon\":-77.2,\"maxlat\":43.21,\"maxlon\":-77.19},\"tags\":{\"type\":\"multipolygon\",\"natural\":\"water\"}}", "");
			int ox0 = WebMercator.tileX(W_LON - 0.02, 15), ox1 = WebMercator.tileX(W_LON + 0.02, 15);
			int oy0 = WebMercator.tileY(W_LAT + 0.02, 15), oy1 = WebMercator.tileY(W_LAT - 0.02, 15);
			for (int x = ox0; x <= ox1; x++) {
				for (int y = oy0; y <= oy1; y++) {
					java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
					try (java.util.zip.GZIPOutputStream g = new java.util.zip.GZIPOutputStream(bo)) {
						g.write(("{\"elements\":[]}").getBytes());
					}
					disk.put("osm/15/" + x + "/" + y + ".json.gz", bo.toByteArray());
				}
			}
			// The origin's tile gets the real fixture (features near the origin).
			java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
			try (java.util.zip.GZIPOutputStream g = new java.util.zip.GZIPOutputStream(bo)) {
				g.write(osmJson.getBytes());
			}
			for (int x = ox0; x <= ox1; x++) for (int y = oy0; y <= oy1; y++) disk.put("osm/15/" + x + "/" + y + ".json.gz", bo.toByteArray());
		}
		TerrariumElevation elev = new TerrariumElevation(cfg, http, disk);
		OsmTileService osm = new OsmTileService(cfg, http, disk);
		Governor gov = new Governor(http);
		ChunkPlanner planner = new ChunkPlanner(P, cfg, elev, osm, gov);
		return new Env(dir, cfg, http, disk, elev, osm, gov, planner);
	}

	static ChunkPlan planAt(Env e, int bx, int bz) throws Exception {
		return e.planner().plan(Math.floorDiv(bx, 16), Math.floorDiv(bz, 16)).get(60, TimeUnit.SECONDS);
	}

	static int lx(int b) {
		return Math.floorMod(b, 16);
	}

	static void integrationTerrain() throws Exception {
		Env e = env(true);
		try {
			ChunkPlan p = planAt(e, 0, 0);
			check(!p.approximate, "real data used: " + p.note);
			int ground = (int) Math.floor(VerticalScale.toY(120));
			check(p.materialAt(0, ground, 0) == Mat.GRASS || p.materialAt(0, ground, 0) != Mat.AIR, "surface at " + ground + " = " + p.materialAt(0, ground, 0));
			check(p.materialAt(5, ground + 1, 5) == Mat.AIR || Mat.isPlant(p.materialAt(5, ground + 1, 5)), "air above ground");
			check(p.materialAt(5, ground - 64, 5) == Mat.BEDROCK, "bedrock floor 64 below");
			for (int y = ground - 63; y < ground; y++) check(p.materialAt(5, y, 5) != Mat.AIR, "solid crust at " + y);
		} finally {
			e.close();
		}
	}

	static void integrationBuilding() throws Exception {
		Env e = env(true);
		try {
			ChunkPlan p = planAt(e, 26, 25);
			int ground = (int) Math.round(VerticalScale.toY(120));
			int h = (int) Math.round(ChunkPlanner.buildingHeight(Map.of("building", "house", "building:levels", "2")));
			// wall column on the west edge (x=20.5 is inside; x=19.5 outside)
			int wall = p.materialAt(lx(20), ground + 3, lx(25));
			check(wall != Mat.AIR && wall != Mat.GRASS, "west wall solid at mid height, got " + wall);
			check(p.materialAt(lx(26), ground + 2, lx(25)) == Mat.AIR, "interior air");
			check(p.materialAt(lx(26), ground + h, lx(25)) == Mat.DARK_OAK_PLANKS || p.materialAt(lx(26), ground + h, lx(25)) == Mat.DEEPSLATE_TILES, "roof at +" + h);
			check(p.materialAt(lx(26), ground + h + 1, lx(25)) == Mat.AIR, "nothing above roof");
			check(p.buildings == 1, "one building counted");
			boolean door = false;
			for (int x = 20; x <= 31; x++) for (int z = 20; z <= 29; z++) if (x / 16 == 1 && z / 16 == 1 && p.materialAt(lx(x), ground + 1, lx(z)) == Mat.AIR && isEdge(x, z)) door = true;
			check(door, "entrance opening on the longest wall");
		} finally {
			e.close();
		}
	}

	static boolean isEdge(int x, int z) {
		return x == 20 || x == 31 || z == 20 || z == 29;
	}

	static void integrationRoad() throws Exception {
		Env e = env(true);
		try {
			ChunkPlan p = planAt(e, 5, 8);
			int ground = (int) Math.floor(VerticalScale.toY(120));
			check(p.materialAt(lx(5), ground, lx(8)) == Mat.ROAD, "road surface, got " + p.materialAt(lx(5), ground, lx(8)));
			check(p.materialAt(lx(5), ground, lx(14)) != Mat.ROAD, "road has finite width");
		} finally {
			e.close();
		}
	}

	static void integrationLake() throws Exception {
		Env e = env(true);
		try {
			ChunkPlan p = planAt(e, -70, -70);
			int level = (int) Math.floor(VerticalScale.toY(120));
			int c = lx(-70);
			check(p.materialAt(c, level, c) == Mat.WATER, "water at lake level " + level + " got " + p.materialAt(c, level, c));
			check(p.materialAt(c, level + 1, c) == Mat.AIR, "air above lake");
			int bedTop = p.top(c, c, false);
			int y = level;
			while (p.materialAt(c, y, c) == Mat.WATER) y--;
			check(p.materialAt(c, y, c) != Mat.AIR, "solid bed under water (no void), bed y=" + y);
			check(level - y >= 2, "lake has depth " + (level - y) + " top " + bedTop);
		} finally {
			e.close();
		}
	}

	static void integrationOcean() throws Exception {
		Env e = env(true);
		try {
			ChunkPlan p = planAt(e, 8, 1600);
			int sea = VerticalScale.SEA_LEVEL_Y;
			check(p.materialAt(8, sea, lx(1600)) == Mat.WATER, "sea surface water");
			check(p.materialAt(8, sea + 1, lx(1600)) == Mat.AIR, "air above sea");
			int y = sea;
			while (p.materialAt(8, y, lx(1600)) == Mat.WATER) y--;
			near(y, Math.floor(VerticalScale.toY(-40)), 1.0, "seabed at -40 m");
			check(p.materialAt(8, y - 40, lx(1600)) != Mat.AIR, "solid below seabed");
		} finally {
			e.close();
		}
	}

	static void integrationTrees() throws Exception {
		Env e = env(true);
		try {
			int trees = 0;
			for (int cx = 7; cx <= 17; cx++) for (int cz = -12; cz <= -1; cz++) {
				ChunkPlan p = e.planner().plan(cx, cz).get(60, TimeUnit.SECONDS);
				trees += p.trees;
				for (int i = 0; i < p.extras.length; i += 4) check(p.extras[i] >= 0 && p.extras[i] < 16 && p.extras[i + 2] >= 0 && p.extras[i + 2] < 16, "extras stay in chunk");
			}
			check(trees > 20, "forest has trees: " + trees);
		} finally {
			e.close();
		}
	}

	static void determinism() throws Exception {
		Env a = env(true), b = env(true);
		try {
			for (int[] c : new int[][] {{0, 0}, {1, 1}, {-5, -5}, {10, -6}}) {
				ChunkPlan p = a.planner().plan(c[0], c[1]).get(60, TimeUnit.SECONDS), q = b.planner().plan(c[0], c[1]).get(60, TimeUnit.SECONDS);
				for (int i = 0; i < 256; i++) check(java.util.Arrays.equals(p.runs[i], q.runs[i]), "runs equal");
				check(java.util.Arrays.equals(p.extras, q.extras), "extras equal");
			}
		} finally {
			a.close();
			b.close();
		}
	}

	static void offlineFallback() throws Exception {
		Env e = env(false);
		try {
			ChunkPlan p = e.planner().plan(0, 0).get(60, TimeUnit.SECONDS);
			check(p.approximate, "flagged approximate");
			check(p.note.startsWith("APPROXIMATE"), "note explains");
			check(e.planner().approximateChunks().contains(ChunkPlanner.chunkKey(0, 0)), "recorded");
			check(com.zmftech.omniverse.core.data.OmniStats.requests.get() == 0, "no network requests were made");
		} finally {
			e.close();
		}
	}

	static void pauseResume() throws Exception {
		Env e = env(true);
		try {
			e.gov().setMode(Governor.Mode.PAUSE);
			CompletableFuture<ChunkPlan> f = e.planner().plan(3, 3);
			Thread.sleep(500);
			check(!f.isDone(), "paused");
			e.gov().setMode(Governor.Mode.NORMAL);
			check(f.get(30, TimeUnit.SECONDS) != null, "resumed");
		} finally {
			e.close();
		}
	}

	static void geocoder() {
		var r = com.zmftech.omniverse.core.geo.Geocoder.parseCoordinates("43.2237, -77.1864");
		near(r.lat(), 43.2237, 1e-9, "lat");
		near(r.lon(), -77.1864, 1e-9, "lon");
		var h = com.zmftech.omniverse.core.geo.Geocoder.parseCoordinates("40.6892\u00b0 N, 74.0445\u00b0 W");
		near(h.lat(), 40.6892, 1e-9, "hemi lat");
		near(h.lon(), -74.0445, 1e-9, "hemi lon");
		check(com.zmftech.omniverse.core.geo.Geocoder.parseCoordinates("Webster NY") == null, "place name is not coordinates");
		check(com.zmftech.omniverse.core.geo.Geocoder.parseCoordinates("95, 10") == null, "invalid latitude rejected");
		var n = com.zmftech.omniverse.core.geo.Geocoder.parseNominatim("[{\"lat\":\"43.2\",\"lon\":\"-77.5\",\"display_name\":\"Webster\"}]");
		check(n != null && n.label().equals("Webster"), "nominatim parse");
	}

	static void hierarchy() {
		var all = com.zmftech.omniverse.core.omni.OmniverseHierarchy.bodies();
		long impl = all.stream().filter(com.zmftech.omniverse.core.omni.OmniverseHierarchy.Body::implemented).count();
		check(impl == 1, "exactly one implemented body (Earth 2026)");
		check(com.zmftech.omniverse.core.omni.OmniverseHierarchy.EARTH_2026.path().endsWith("planet_or_realm:earth_2026"), "id path");
	}

	static void landmarks() {
		java.util.Set<String> ids = new java.util.HashSet<>();
		for (var l : com.zmftech.omniverse.core.geo.Landmarks.ALL) {
			check(ids.add(l.id()), "unique id " + l.id());
			check(l.needsGeocode() ? l.query() != null : (Math.abs(l.lat()) <= 90 && Math.abs(l.lon()) <= 180), "coords/query " + l.id());
		}
		check(ids.size() >= 19, "at least the 19 priority landmarks + NY locations");
	}

	static void vectorTiles() throws Exception {
		byte[] b;
		try (var in = CoreTests.class.getResourceAsStream("/fixtures/openmaptiles_z14.pbf")) {
			b = in.readAllBytes();
		}
		OsmModel.Tile t = com.zmftech.omniverse.core.data.VectorTileSource.decode(14, 4679, 6006, b);
		java.util.Map<OsmModel.Kind, Integer> kinds = new java.util.EnumMap<>(OsmModel.Kind.class);
		for (var f : t.features) kinds.merge(f.kind, 1, Integer::sum);
		check(kinds.getOrDefault(OsmModel.Kind.BUILDING, 0) == 4, "buildings " + kinds);
		check(kinds.getOrDefault(OsmModel.Kind.ROAD, 0) == 1, "road " + kinds);
		check(kinds.getOrDefault(OsmModel.Kind.RAIL, 0) == 1, "rail " + kinds);
		check(kinds.getOrDefault(OsmModel.Kind.WATER_AREA, 0) == 1, "ocean " + kinds);
		check(kinds.getOrDefault(OsmModel.Kind.LANDCOVER, 0) == 1, "forest " + kinds);
		for (var f : t.features) {
			if (f.kind == OsmModel.Kind.BUILDING && "school".equals(f.tag("building"))) near(ChunkPlanner.buildingHeight(f.tags), 30, 1e-9, "render_height used");
			if (f.kind == OsmModel.Kind.ROAD) check("yes".equals(f.tag("bridge")) && "primary".equals(f.tag("highway")), "bridge primary");
			if (f.kind == OsmModel.Kind.WATER_AREA) check("0".equals(f.tag("ele")), "ocean at sea level");
			if (f.kind == OsmModel.Kind.LANDCOVER) check(f.inner.size() == 1, "forest hole kept");
			double[] bb = f.bounds();
			double[] tb = WebMercator.tileBounds(4679, 6006, 14);
			check(bb[0] >= tb[0] - 1e-3 && bb[2] <= tb[2] + 1e-3 && bb[1] >= tb[1] - 1e-3 && bb[3] <= tb[3] + 1e-3, "geometry inside tile " + f.kind);
		}
	}

	static double angDiff(double a, double b) {
		double d = Math.abs(a - b) % 360;
		return d > 180 ? 360 - d : d;
	}

	static void astronomy() {
		double jd = 2461391.625;
		Object[][] ref = {{"Mercury", 255.313, -23.114}, {"Venus", 218.175, -11.899}, {"Mars", 159.824, 11.504}, {"Jupiter", 149.515, 13.329}, {"Saturn", 8.31, 0.844}};
		for (int i = 0; i < 5; i++) {
			double[] p = com.zmftech.omniverse.core.sky.Astronomy.planet(i, jd);
			check(angDiff(p[0], (double) ref[i][1]) < 1.0 && Math.abs(p[1] - (double) ref[i][2]) < 1.0, ref[i][0] + " ra/dec " + p[0] + "," + p[1]);
		}
		double[] sun = com.zmftech.omniverse.core.sky.Astronomy.sun(jd);
		check(angDiff(sun[0], 264.741) < 0.1 && Math.abs(sun[1] + 23.349) < 0.1, "sun " + sun[0] + "," + sun[1]);
		double[] moon = com.zmftech.omniverse.core.sky.Astronomy.moon(jd);
		check(angDiff(moon[0], 353.297) < 2.5 && Math.abs(moon[1] - 0.03) < 2.5, "moon " + moon[0] + "," + moon[1]);
		double ill = com.zmftech.omniverse.core.sky.Astronomy.moonIllumination(java.time.Instant.parse("2026-12-17T03:00:00Z"));
		near(ill, 0.49, 0.06, "moon illumination");
	}

	static void skyTime() {
		var t = java.time.ZonedDateTime.parse("2026-12-17T12:00:00-05:00[America/New_York]");
		long dt = com.zmftech.omniverse.core.sky.Astronomy.minecraftDayTime(t);
		check(dt % 24000 == 6000, "noon -> 6000, got " + (dt % 24000));
		check((dt / 24000) % 8 == com.zmftech.omniverse.core.sky.Astronomy.minecraftMoonPhase(t.toInstant()), "phase matches");
		check(com.zmftech.omniverse.core.sky.Astronomy.minecraftMoonPhase(java.time.Instant.parse("2026-12-24T01:28:00Z")) == 0, "full moon 2026-12-24 -> phase 0");
	}

	static void kitchen() {
		var C = com.zmftech.omniverse.core.food.KitchenCatalog.class;
		java.util.List<com.zmftech.omniverse.core.food.KitchenCatalog.Recipe> rs = com.zmftech.omniverse.core.food.KitchenCatalog.RECIPES;
		long foods = rs.stream().filter(r -> r.kind().equals("FOOD")).count(), drinks = rs.stream().filter(r -> r.kind().equals("DRINK")).count();
		check(foods == 100, "100 foods, got " + foods);
		check(drinks == 30, "30 drinks, got " + drinks);
		check(com.zmftech.omniverse.core.food.KitchenCatalog.CROPS.size() == 27, "27 crops");
		java.util.Set<String> ours = new java.util.HashSet<>();
		for (var c : com.zmftech.omniverse.core.food.KitchenCatalog.CROPS) ours.add("zmf_omniverse:" + c.id());
		for (var r : rs) ours.add(r.output());
		java.util.Set<String> outs = new java.util.HashSet<>();
		for (var r : rs) {
			check(outs.add(r.output()), "duplicate output " + r.output());
			check(com.zmftech.omniverse.core.food.KitchenCatalog.APPLIANCES.contains(r.appliance()), "appliance " + r.appliance());
			for (var g : r.ingredients()) check(g.id().startsWith("minecraft:") || ours.contains(g.id()), r.output() + " uses unknown " + g.id());
		}
	}

	static void vehicles() {
		var a = com.zmftech.omniverse.core.vehicle.VehicleCatalog.byId("airliner");
		near(a.modelScale() * 46 / 16.0, 37.6, 1e-4, "airliner length in blocks");
		near(com.zmftech.omniverse.core.vehicle.VehicleCatalog.byId("sedan").modelScale() * 46 / 16.0, 4.7, 1e-4, "sedan length");
	}

	static void diskEviction() throws Exception {
		Path dir = Files.createTempDirectory("omni-cache");
		DiskCache c = new DiskCache(dir, 50_000);
		for (int i = 0; i < 20; i++) {
			c.put("t/" + i, new byte[10_000]);
			Thread.sleep(5);
		}
		check(c.scanSize() <= 50_000, "size under cap: " + c.scanSize());
		check(c.has("t/19"), "newest kept");
		check(!c.has("t/0"), "oldest evicted");
	}

	static com.zmftech.omniverse.core.human.HumanRecord sampleHuman() {
		return com.zmftech.omniverse.core.human.NameBank.stranger(new java.util.Random(7), 43.2, -77.4);
	}

	static void humanGen() {
		var r = new java.util.Random(1);
		java.util.Set<String> names = new java.util.HashSet<>();
		for (int i = 0; i < 200; i++) {
			var h = com.zmftech.omniverse.core.human.NameBank.stranger(r, 43.2, -77.4);
			check(!h.first.isBlank() && !h.last.isBlank() && h.age > 0 && !h.occupation.isBlank() && !h.personality.isBlank(), "complete record");
			names.add(h.name());
		}
		check(names.size() > 120, "names vary: " + names.size());
	}

	static void humanStore() throws Exception {
		Path dir = Files.createTempDirectory("omni-humans");
		var st = new com.zmftech.omniverse.core.human.HumanStore(dir.resolve("humans.json"));
		var h = sampleHuman();
		h.remember("Met Zach at the Eiffel Tower");
		h.addHistory("Zach: hello");
		h.bump(20);
		h.muted = true;
		st.put(h);
		st.save();
		var st2 = new com.zmftech.omniverse.core.human.HumanStore(dir.resolve("humans.json"));
		st2.load();
		var g = st2.get(h.id);
		check(g != null, "reloaded");
		check(g.name().equals(h.name()) && g.memories.equals(h.memories) && g.history.equals(h.history), "same content");
		check(g.relationship.equals("friend") && g.friendship == 20 && g.muted, "relationship persisted: " + g.relationship);
	}

	static void humanBrainModel() throws Exception {
		var srv = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
		String[] seen = new String[1];
		srv.createContext("/v1/chat/completions", ex -> {
			seen[0] = new String(ex.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
			byte[] out = "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"<think>plan</think>Nice to meet you!\"}}]}".getBytes();
			ex.sendResponseHeaders(200, out.length);
			ex.getResponseBody().write(out);
			ex.close();
		});
		srv.start();
		try {
			var b = new com.zmftech.omniverse.core.human.HumanBrain();
			b.endpoint = "http://127.0.0.1:" + srv.getAddress().getPort() + "/v1/chat/completions";
			var h = sampleHuman();
			var rep = b.reply(h, "Zach", "Hi, my name is Zach", "Williamson", "noon", "clear").get(20, java.util.concurrent.TimeUnit.SECONDS);
			check(rep.fromModel() && rep.text().equals("Nice to meet you!"), "model reply: " + rep);
			check(b.modelOnline, "online flag");
			check(seen[0] != null && seen[0].contains("fictional"), "system prompt sent and states fiction");
			com.zmftech.omniverse.core.human.HumanBrain.learn(h, "Zach", "Hi, my name is Zach", rep.text(), "Williamson");
			check(h.memories.stream().anyMatch(m -> m.contains("Zach")), "learned name: " + h.memories);
			b.shutdown();
		} finally {
			srv.stop(0);
		}
	}

	static void humanBrainFallback() throws Exception {
		var b = new com.zmftech.omniverse.core.human.HumanBrain();
		b.endpoint = "http://127.0.0.1:9/v1/chat/completions";
		var rep = b.reply(sampleHuman(), "Zach", "hello there", "Paris", "noon", "clear").get(30, java.util.concurrent.TimeUnit.SECONDS);
		check(!rep.fromModel() && !rep.text().isBlank(), "fallback: " + rep);
		check(!b.modelOnline, "offline flag");
		b.shutdown();
	}

	static OsmModel.Tile fixtureTile() throws Exception {
		try (var in = CoreTests.class.getResourceAsStream("/fixtures/openmaptiles_z14.pbf")) {
			return com.zmftech.omniverse.core.data.VectorTileSource.decode(14, 4679, 6006, in.readAllBytes());
		}
	}

	static void architecture() throws Exception {
		OsmModel.Tile t = fixtureTile();
		check(t.pois.size() == 4, "4 pois decoded: " + t.pois.size());
		int school = 0, est = 0, church = 0;
		for (var f : t.features) {
			if (f.kind != OsmModel.Kind.BUILDING) continue;
			if ("church".equals(f.tag("building"))) {
				church++;
				continue;
			}
			if ("school".equals(f.tag("building"))) {
				school++;
				check("Fixture High School".equals(f.tag("name")), "named from POI");
				check(f.tag("zmf:estimated") == null, "verified, not estimated");
			} else {
				est++;
				check("yes".equals(f.tag("zmf:estimated")), "estimated flag");
				check(f.tag("building").equals("shed") || f.tag("building").equals("house"), "small footprint -> house/shed: " + f.tag("building"));
			}
		}
		check(school == 1 && est == 2 && church == 1, "one school, one chapel; the chapel's multipolygon neighbour stays estimated: school " + school + " church " + church + " est " + est);
		var gc = t.pois.stream().filter(p -> "garden_centre".equals(p.subclass())).findFirst().orElse(null);
		check(gc != null && "Fixture Garden Centre".equals(gc.name()), "garden centre poi");
		check(com.zmftech.omniverse.core.store.StoreCatalog.typeFor(gc.cls(), gc.subclass()) == com.zmftech.omniverse.core.store.StoreCatalog.Type.GARDEN_CENTER, "garden centre store type");
	}

	static void interiors() {
		var A = com.zmftech.omniverse.core.plan.ArchitectureDNA.class;
		var house = com.zmftech.omniverse.core.plan.ArchitectureDNA.roomsFor("house");
		check(house.contains(com.zmftech.omniverse.core.plan.ArchitectureDNA.Room.BEDROOM) && house.contains(com.zmftech.omniverse.core.plan.ArchitectureDNA.Room.KITCHEN), "house rooms " + house);
		check(com.zmftech.omniverse.core.plan.ArchitectureDNA.roomsFor("school").contains(com.zmftech.omniverse.core.plan.ArchitectureDNA.Room.CLASSROOM), "classrooms");
		check(com.zmftech.omniverse.core.plan.ArchitectureDNA.roomsFor("retail").contains(com.zmftech.omniverse.core.plan.ArchitectureDNA.Room.RETAIL), "retail floor");
		var r1 = com.zmftech.omniverse.core.plan.ArchitectureDNA.room("house", 1, 5, 9, 1234);
		check(r1 == com.zmftech.omniverse.core.plan.ArchitectureDNA.room("house", 1, 5, 9, 1234), "deterministic");
		int furniture = 0;
		for (int x = 0; x < 4; x++) for (int z = 0; z < 4; z++) if (com.zmftech.omniverse.core.plan.ArchitectureDNA.furniture(com.zmftech.omniverse.core.plan.ArchitectureDNA.Room.KITCHEN, x, z, 7) != Mat.AIR) furniture++;
		check(furniture >= 3 && furniture <= 6, "kitchen has a counter run, walkable: " + furniture);
	}

	static com.zmftech.omniverse.core.garden.Planting plant(String id) {
		var p = new com.zmftech.omniverse.core.garden.Planting();
		p.plant = id;
		p.moisture = 1;
		p.lastRealMillis = 1_000_000;
		p.lastGameTime = 1000;
		return p;
	}

	static void garden() {
		var G = com.zmftech.omniverse.core.garden.GrowthModel.class;
		var C = com.zmftech.omniverse.core.garden.BotanyCatalog.class;
		check(com.zmftech.omniverse.core.garden.BotanyCatalog.HERBS.size() == 30, "30 plants");
		for (String need : new String[] {"basil", "mint", "rosemary", "lavender", "garlic", "sunflower", "echinacea"}) check(com.zmftech.omniverse.core.garden.BotanyCatalog.herb(need) != null, need);
		var basil = com.zmftech.omniverse.core.garden.BotanyCatalog.herb("basil");
		var M = com.zmftech.omniverse.core.data.OmniConfig.GrowthMode.class;
		// REAL_TIME: 30 real days of full sun & water = half of basil's 60 days (moisture topped up by rain)
		var p = plant("basil");
		com.zmftech.omniverse.core.garden.GrowthModel.advance(p, basil, com.zmftech.omniverse.core.data.OmniConfig.GrowthMode.REAL_TIME, 1, 1_000_000 + 30L * 86_400_000, 1000, 15, true);
		near(p.progress, 0.5, 1e-6, "real-time half grown");
		// unloaded for 40 more days -> mature
		com.zmftech.omniverse.core.garden.GrowthModel.advance(p, basil, com.zmftech.omniverse.core.data.OmniConfig.GrowthMode.REAL_TIME, 1, 1_000_000 + 70L * 86_400_000, 1000, 15, true);
		check(p.progress == 1 && p.age() == 7, "mature after elapsed time");
		// MINECRAFT: basil = 60/15 = 4 Minecraft days
		var q = plant("basil");
		com.zmftech.omniverse.core.garden.GrowthModel.advance(q, basil, com.zmftech.omniverse.core.data.OmniConfig.GrowthMode.MINECRAFT, 1, 1_000_000, 1000 + 2 * 24000, 15, true);
		near(q.progress, 0.5, 1e-6, "2 of 4 mc days");
		// ACCELERATED x10: 0.4 mc day = full
		var a = plant("basil");
		com.zmftech.omniverse.core.garden.GrowthModel.advance(a, basil, com.zmftech.omniverse.core.data.OmniConfig.GrowthMode.ACCELERATED, 10, 1_000_000, 1000 + 4800, 15, true);
		near(a.progress, 0.5, 1e-6, "accelerated x10");
		// CELESTIAL: 60 s of 120 s
		var c = plant("rosemary");
		com.zmftech.omniverse.core.garden.GrowthModel.advance(c, com.zmftech.omniverse.core.garden.BotanyCatalog.herb("rosemary"), com.zmftech.omniverse.core.data.OmniConfig.GrowthMode.CELESTIAL, 1, 1_000_000 + 60_000, 1000, 15, true);
		near(c.progress, 0.5, 1e-6, "celestial");
		// drought slows growth and dries soil
		var d = plant("basil");
		d.moisture = 0;
		com.zmftech.omniverse.core.garden.GrowthModel.advance(d, basil, com.zmftech.omniverse.core.data.OmniConfig.GrowthMode.REAL_TIME, 1, 1_000_000 + 30L * 86_400_000, 1000, 15, false);
		check(d.progress < 0.2 && d.health < 1, "drought: " + d.progress + " health " + d.health);
		// shade-loving mint vs sun-loving basil in partial light
		var mint = plant("mint");
		var b2 = plant("basil");
		check(com.zmftech.omniverse.core.garden.GrowthModel.rate(mint, com.zmftech.omniverse.core.garden.BotanyCatalog.herb("mint"), 9) > com.zmftech.omniverse.core.garden.GrowthModel.rate(b2, basil, 9), "mint tolerates part shade better");
		check(!com.zmftech.omniverse.core.garden.GrowthModel.remaining(plant("basil"), basil, com.zmftech.omniverse.core.data.OmniConfig.GrowthMode.MINECRAFT, 1, 15).isBlank(), "remaining text");
		check(com.zmftech.omniverse.core.garden.BotanyCatalog.RECIPES.stream().filter(r -> r.appliance().equals("drying_rack")).count() == 30, "30 drying recipes");
	}

	static void gardenStore() throws Exception {
		Path dir = Files.createTempDirectory("omni-garden");
		var st = new com.zmftech.omniverse.core.garden.GardenStore(dir.resolve("gardens.json"));
		var p = plant("lavender");
		p.x = -120;
		p.y = 197;
		p.z = 33;
		p.progress = 0.42;
		st.put(p);
		st.save();
		var st2 = new com.zmftech.omniverse.core.garden.GardenStore(dir.resolve("gardens.json"));
		var g = st2.get(-120, 197, 33);
		check(g != null && g.plant.equals("lavender") && Math.abs(g.progress - 0.42) < 1e-9, "planting reloaded");
		check(st2.get(-120, 198, 33) == null, "key is exact");
	}

	static void stores() throws Exception {
		var T = com.zmftech.omniverse.core.store.StoreCatalog.Type.class;
		check(com.zmftech.omniverse.core.store.StoreCatalog.typeFor("shop", "esoteric") == com.zmftech.omniverse.core.store.StoreCatalog.Type.METAPHYSICAL, "esoteric -> metaphysical");
		check(com.zmftech.omniverse.core.store.StoreCatalog.typeFor("grocery", "supermarket") == com.zmftech.omniverse.core.store.StoreCatalog.Type.GROCERY, "supermarket");
		check(com.zmftech.omniverse.core.store.StoreCatalog.typeFor("restaurant", "restaurant") == null, "restaurant is not a store");
		var gc = com.zmftech.omniverse.core.store.StoreCatalog.assortment(com.zmftech.omniverse.core.store.StoreCatalog.Type.GARDEN_CENTER);
		for (String s : new String[] {"basil_seeds", "mint_seeds", "rosemary_seeds", "lavender_seeds", "watering_can"}) check(gc.stream().anyMatch(l -> l.item().equals("zmf_omniverse:" + s)), "garden center sells " + s);
		check(com.zmftech.omniverse.core.store.StoreCatalog.assortment(com.zmftech.omniverse.core.store.StoreCatalog.Type.METAPHYSICAL).stream().anyMatch(l -> l.item().endsWith("tarot_deck")), "metaphysical sells tarot");
		Path dir = Files.createTempDirectory("omni-econ");
		var L = new com.zmftech.omniverse.core.store.StoreLedger(dir.resolve("economy.json"));
		var s = L.register(new com.zmftech.omniverse.core.store.StoreLedger.Store("osm:gc1", "Fixture Garden Centre", com.zmftech.omniverse.core.store.StoreCatalog.Type.GARDEN_CENTER, true, 43.2, -77.4));
		long now = 5_000_000_000L;
		check(L.balance("zach") == com.zmftech.omniverse.core.store.StoreLedger.STARTING_CENTS, "starting money");
		var R = com.zmftech.omniverse.core.store.StoreLedger.Result.class;
		check(L.buy("zach", s.id(), "zmf_omniverse:basil_seeds", 2, now) == com.zmftech.omniverse.core.store.StoreLedger.Result.OK, "buy basil");
		check(L.balance("zach") == 50_000 - 2 * 299, "charged " + L.balance("zach"));
		check(L.stock(s.id(), now).get("zmf_omniverse:basil_seeds") == 22, "stock down");
		check(L.buy("zach", s.id(), "minecraft:diamond", 1, now) == com.zmftech.omniverse.core.store.StoreLedger.Result.NOT_SOLD_HERE, "not sold");
		check(L.buy("zach", s.id(), "zmf_omniverse:basil_seeds", 0, now) == com.zmftech.omniverse.core.store.StoreLedger.Result.BAD_QUANTITY, "bad qty");
		check(L.buy("zach", s.id(), "minecraft:composter", 5, now) == com.zmftech.omniverse.core.store.StoreLedger.Result.OUT_OF_STOCK, "only 4 composters");
		long bal = L.balance("zach");
		check(L.buy("zach", s.id(), "minecraft:glass", 64, now) == com.zmftech.omniverse.core.store.StoreLedger.Result.OK, "64 glass");
		check(L.buy("zach", s.id(), "minecraft:glass", 1, now) == com.zmftech.omniverse.core.store.StoreLedger.Result.OUT_OF_STOCK, "glass sold out");
		check(L.balance("zach") == bal - 64 * 499L, "glass");
		L.credit("zach", -(L.balance("zach") - 100));
		var rich = L.buy("zach", s.id(), "minecraft:composter", 4, now);
		check(rich == com.zmftech.omniverse.core.store.StoreLedger.Result.INSUFFICIENT_FUNDS, "insufficient funds: " + rich + " bal " + L.balance("zach"));
		check(L.stock(s.id(), now).get("minecraft:composter") == 4, "failed purchase changed nothing");
		check(L.stock(s.id(), now + com.zmftech.omniverse.core.store.StoreLedger.RESTOCK_MILLIS).get("zmf_omniverse:basil_seeds") == 24, "restocked next day");
		L.save();
		var L2 = new com.zmftech.omniverse.core.store.StoreLedger(dir.resolve("economy.json"));
		check(L2.balance("zach") == L.balance("zach") && L2.store("osm:gc1") != null, "persisted");
		check(!L2.receipts("zach", 5).isEmpty(), "receipts");
	}

	static void storeAi() throws Exception {
		var L = new com.zmftech.omniverse.core.store.StoreLedger(null);
		var s = L.register(new com.zmftech.omniverse.core.store.StoreLedger.Store("fic:1", "Moon & Mortar (fictional)", com.zmftech.omniverse.core.store.StoreCatalog.Type.METAPHYSICAL, false, 0, 0));
		String txt = L.inventoryForAi(s.id(), 1);
		check(txt.contains("Tarot Deck") && txt.contains("not in stock") && txt.contains("fictional store"), "inventory prompt");
		check(!txt.contains("Watering Can"), "does not list unsold items");
		while (L.buy("p", s.id(), "zmf_omniverse:tarot_deck", 1, 1) == com.zmftech.omniverse.core.store.StoreLedger.Result.OK) {
		}
		check(!L.inventoryForAi(s.id(), 1).contains("Tarot Deck"), "sold-out item removed from AI prompt");
	}

	static void spells() throws Exception {
		var sp = new com.zmftech.omniverse.core.witch.Spell();
		sp.name = "Garden Glow";
		sp.incantation = "Green leaves, grow strong!";
		sp.effect = com.zmftech.omniverse.core.witch.Spell.Effect.GARDEN_GROWTH;
		check(sp.validate().isEmpty(), "valid: " + sp.validate());
		var bad = new com.zmftech.omniverse.core.witch.Spell();
		bad.name = "";
		bad.incantation = "hi";
		bad.effectSeconds = 99999;
		check(bad.validate().size() >= 3, "invalid caught: " + bad.validate());
		check(sp.match("green leaves grow strong") == 1, "exact");
		check(sp.match("um green leaves grow strong please") == 1, "contained");
		check(sp.match("green leaf grow strong") >= 0.5, "speech slip tolerated: " + sp.match("green leaf grow strong"));
		check(sp.match("hello there") < 0.2, "unrelated");
		sp.moonPhase = 4;
		near(sp.moonFactor(4, true), 1.5, 1e-9, "full moon bonus");
		near(sp.moonFactor(0, true), 0.75, 1e-9, "other phase");
		near(sp.moonFactor(0, false), 1, 1e-9, "disabled");
		Path dir = Files.createTempDirectory("omni-bos");
		var book = new com.zmftech.omniverse.core.witch.BookOfShadows(dir.resolve("p.json"));
		check(book.spells.size() == 5, "starter spells");
		for (var s : book.spells) check(s.validate().isEmpty(), "starter valid " + s.name + " " + s.validate());
		book.addSpell(sp);
		book.journal.add("Planted lavender");
		book.save();
		var b2 = new com.zmftech.omniverse.core.witch.BookOfShadows(dir.resolve("p.json"));
		check(b2.spells.size() == 6 && b2.journal.contains("Planted lavender"), "book persisted");
		check(b2.matchIncantation("green leaves grow strong", 0.6) != null, "match from book");
		check(b2.matchIncantation("what time is it", 0.6) == null, "chat does not cast");
	}

	static void lunar() {
		java.time.Instant full = java.time.Instant.parse("2026-12-24T01:28:00Z");
		check(com.zmftech.omniverse.core.witch.LunarCalendar.phase(full).equals("Full Moon"), "full moon named");
		check(com.zmftech.omniverse.core.witch.LunarCalendar.phase(full.plusSeconds(86400L * 15)).equals("New Moon") || com.zmftech.omniverse.core.witch.LunarCalendar.phase(full.plusSeconds(86400L * 15)).contains("Crescent"), "two weeks later");
		var next = com.zmftech.omniverse.core.witch.LunarCalendar.nextPrincipalPhases(java.time.Instant.parse("2026-12-17T03:00:00Z"), 4);
		var f = next.stream().filter(e -> e.name().equals("Full Moon")).findFirst().orElseThrow();
		check(Math.abs(f.when().getEpochSecond() - full.getEpochSecond()) < 3 * 3600, "next full moon " + f.when());
		var seasons = com.zmftech.omniverse.core.witch.LunarCalendar.nextSeasons(java.time.Instant.parse("2026-12-17T00:00:00Z"), 2);
		check(seasons.get(0).name().equals("December Solstice"), "next is solstice " + seasons);
		// 2026 December solstice: 2026-12-21 20:50 UTC (published almanac value)
		check(Math.abs(seasons.get(0).when().getEpochSecond() - java.time.Instant.parse("2026-12-21T20:50:00Z").getEpochSecond()) < 6 * 3600, "solstice time " + seasons.get(0).when());
		check(seasons.get(1).name().equals("March Equinox"), "then equinox");
	}

	static void creatorV2() throws Exception {
		var h = com.zmftech.omniverse.core.human.NameBank.stranger(new java.util.Random(3), 43.2, -77.4);
		check(h.traits.containsKey("skinTone") && h.traits.containsKey("hairColor") && h.traits.containsKey("heightCm"), "appearance randomised");
		h.traits.put("birthday", "2001-04-09");
		h.traits.put("inspiredBy", "my friend Sam (with permission)");
		h.remember("secret");
		var tpl = h.toTemplate();
		check(!tpl.containsKey("memories") && !tpl.containsKey("id"), "template excludes identity + memories");
		var t = com.zmftech.omniverse.core.human.HumanRecord.fromTemplate(com.zmftech.omniverse.core.util.Json.obj(com.zmftech.omniverse.core.util.Json.parse(com.zmftech.omniverse.core.util.Json.write(tpl))));
		check(!t.id.equals(h.id) && t.memories.isEmpty() && "2001-04-09".equals(t.traits.get("birthday")), "template applied");
		var d = h.duplicate();
		check(!d.id.equals(h.id) && d.memories.isEmpty() && d.name().equals(h.name()) && d.voice.pitch == h.voice.pitch, "duplicate");
		// V0.1.1 record (no traits/voice) migrates
		java.util.Map<String, Object> old = h.toMap();
		old.remove("traits");
		old.remove("voice");
		old.put("voicePitch", 1.3);
		var m = com.zmftech.omniverse.core.human.HumanRecord.fromMap(old);
		check(m.voice.pitch == 1.3 && m.traits.isEmpty() && m.memories.contains("secret"), "V0.1.1 migration keeps memories");
	}

	static void skin() {
		var h = com.zmftech.omniverse.core.human.NameBank.stranger(new java.util.Random(9), 43.2, -77.4);
		h.traits.put("hairColor", "red");
		h.traits.put("hairstyle", "long straight");
		h.traits.put("hairLength", "long");
		h.traits.put("skinTone", "tan");
		var img = com.zmftech.omniverse.core.human.Appearance.composeSkin(h);
		check(img.getWidth() == 64 && img.getHeight() == 64, "64x64");
		check((img.getRGB(10, 2) & 0xFFFFFF) == 0xb0441f, "hair colour on top of head");
		check((img.getRGB(10, 13) & 0xFFFFFF) == 0xa96f47 || (img.getRGB(9, 15) & 0xFFFFFF) == 0xa96f47, "skin tone on face");
		var ref = new java.awt.image.BufferedImage(40, 40, java.awt.image.BufferedImage.TYPE_INT_RGB);
		for (int y = 0; y < 40; y++) for (int x = 0; x < 40; x++) ref.setRGB(x, y, y < 5 ? 0xd9b56a : 0xe0ac88);
		String[] sug = com.zmftech.omniverse.core.human.Appearance.suggestFromReference(ref);
		check(sug[0].equals("blonde") && sug[1].equals("light"), "suggest " + java.util.Arrays.toString(sug));
	}

	static void voice() {
		var r = new java.util.Random(1);
		java.util.Set<String> seen = new java.util.HashSet<>();
		for (int i = 0; i < 30; i++) {
			var v = com.zmftech.omniverse.core.human.VoiceProfile.random(r, "unspecified");
			seen.add(v.voice + v.pitch + v.rate + v.tone);
		}
		check(seen.size() > 20, "strangers get different voices: " + seen.size());
		var v = new com.zmftech.omniverse.core.human.VoiceProfile();
		v.pronunciations.put("Froelicher", "Frail-icker");
		check(v.pronounce("Hi Zachary Froelicher!").equals("Hi Zachary Frail-icker!"), "pronounce");
		v.tone = "cheerful";
		v.pitch = 1.1;
		check(v.pitchPercent() == 18, "prosody " + v.pitchPercent());
		var back = com.zmftech.omniverse.core.human.VoiceProfile.fromMap(v.toMap());
		check(back.pronunciations.size() == 1 && back.tone.equals("cheerful"), "voice round trip");
	}

	static void homes() throws Exception {
		Path dir = Files.createTempDirectory("omni-home");
		var reg = new com.zmftech.omniverse.core.home.HomeRegistry(dir.resolve("homes.json"));
		var h = reg.claim("zach", "minecraft:overworld", 10, 198, -4, 43.24, -77.19, "Williamson, NY", 1);
		h.household.add("abc");
		h.rooms.add("Witchcraft room @ 12,199,-2");
		reg.save();
		var r2 = new com.zmftech.omniverse.core.home.HomeRegistry(dir.resolve("homes.json"));
		check(r2.get("zach") != null && r2.get("zach").household.contains("abc") && r2.get("zach").rooms.size() == 1, "home persisted");
		check(r2.near("zach", 40, 20, 48) && !r2.near("zach", 400, 20, 48), "near home");
	}

	static void tiers() {
		var h = new com.zmftech.omniverse.core.human.HumanRecord();
		h.occupation = "nurse";
		check(h.activityAt(3).contains("sleeping"), "night");
		check(h.activityAt(10).contains("nurse"), "work");
		h.occupation = "student";
		check(h.activityAt(9).contains("school"), "school");
	}

	static void storagePresets() {
		var c = new com.zmftech.omniverse.core.data.OmniConfig();
		c.applyStoragePreset(com.zmftech.omniverse.core.data.OmniConfig.StoragePreset.MINIMAL);
		check(c.diskCapBytes() == 128L * 1024 * 1024, "minimal 128 MB");
		c.applyStoragePreset(com.zmftech.omniverse.core.data.OmniConfig.StoragePreset.BALANCED);
		check(c.diskCacheMB == 1024, "balanced 1 GB");
	}
}
