package com.zmftech.omniverse.core.plan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.zmftech.omniverse.core.data.HttpFetcher;
import com.zmftech.omniverse.core.data.OmniConfig;
import com.zmftech.omniverse.core.data.OmniStats;
import com.zmftech.omniverse.core.data.OsmModel;
import com.zmftech.omniverse.core.data.OsmModel.Kind;
import com.zmftech.omniverse.core.data.OsmTileService;
import com.zmftech.omniverse.core.data.TerrariumElevation;
import com.zmftech.omniverse.core.geo.GeoProjection;
import com.zmftech.omniverse.core.geo.VerticalScale;
import com.zmftech.omniverse.core.geo.WebMercator;

/**
 * ZMF EarthDNA chunk planner: turns real geographic data into a {@link ChunkPlan}.
 *
 * Pipeline per chunk (all off the server thread):
 * <ol>
 *   <li>wait for the Celestial Speed Controller gate (PAUSE holds generation);</li>
 *   <li>load the z15 OpenStreetMap tile(s) under the chunk (+margin) — disk cache or one Overpass request per tile;</li>
 *   <li>load the elevation tile(s) under the chunk and under every feature reference point
 *       (building centroids, lake shore samples, bridge ends) so results are identical from every chunk;</li>
 *   <li>rasterise terrain, ocean, lakes, rivers, buildings, roads, rail, runways, land cover and trees.</li>
 * </ol>
 */
public final class ChunkPlanner {
	private static final double MARGIN = 40;

	private final GeoProjection proj;
	private final OmniConfig config;
	private final TerrariumElevation elevation;
	private final OsmTileService osm;
	private final Governor governor;
	private final ExecutorService cpu;
	private final Map<Long, List<Shape>> projected = new LinkedHashMap<>(64, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Long, List<Shape>> e) {
			return size() > 48;
		}
	};
	private final Map<Long, ChunkPlan> recent = new LinkedHashMap<>(256, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Long, ChunkPlan> e) {
			return size() > 512;
		}
	};
	private final Set<Long> approximateChunks = java.util.concurrent.ConcurrentHashMap.newKeySet();

	public ChunkPlanner(GeoProjection proj, OmniConfig config, TerrariumElevation elevation, OsmTileService osm, Governor governor) {
		this.proj = proj;
		this.config = config;
		this.elevation = elevation;
		this.osm = osm;
		this.governor = governor;
		this.cpu = Executors.newFixedThreadPool(Math.max(1, Runtime.getRuntime().availableProcessors() - 1), r -> {
			Thread t = new Thread(r, "ZMF-Omniverse-Planner");
			t.setDaemon(true);
			t.setPriority(Thread.NORM_PRIORITY - 1);
			return t;
		});
	}

	private volatile com.zmftech.omniverse.core.data.VectorTileSource vectors;

	/** Enables the OpenFreeMap vector-tile feature source (falls back to Overpass per tile on failure). */
	public void setVectorSource(com.zmftech.omniverse.core.data.VectorTileSource v) {
		this.vectors = v;
	}

	public GeoProjection projection() {
		return proj;
	}

	public Set<Long> approximateChunks() {
		return approximateChunks;
	}

	public static long chunkKey(int cx, int cz) {
		return ((long) cx << 32) ^ (cz & 0xffffffffL);
	}

	public synchronized ChunkPlan recentPlan(int cx, int cz) {
		return recent.get(chunkKey(cx, cz));
	}

	public void shutdown() {
		cpu.shutdownNow();
	}

	// ------------------------------------------------------------------ public entry

	public CompletableFuture<ChunkPlan> plan(int cx, int cz) {
		ChunkPlan cached = recentPlan(cx, cz);
		if (cached != null) return CompletableFuture.completedFuture(cached);
		OmniStats.queuedChunks.incrementAndGet();
		long firstAttempt = System.currentTimeMillis();
		return governor.gate().thenCompose(v -> attempt(cx, cz, firstAttempt)).whenComplete((p, t) -> {
			OmniStats.queuedChunks.decrementAndGet();
			if (p != null) {
				synchronized (this) {
					recent.put(chunkKey(cx, cz), p);
				}
			}
		});
	}

	private CompletableFuture<ChunkPlan> attempt(int cx, int cz, long firstAttempt) {
		return gather(cx, cz, firstAttempt).thenApplyAsync(d -> compute(cx, cz, d), cpu).exceptionallyCompose(err -> {
			Throwable root = err;
			while (root.getCause() != null && root != root.getCause()) root = root.getCause();
			final Throwable cause = root;
			OmniStats.lastError = "chunk " + cx + "," + cz + ": " + root;
			System.err.println("[ZMF Omniverse] data for chunk " + cx + "," + cz + " not available yet: " + root);
			long waited = System.currentTimeMillis() - firstAttempt;
			boolean offline = root instanceof HttpFetcher.OfflineException;
			if (config.fallbackMode == OmniConfig.FallbackMode.APPROXIMATE_AFTER_TIMEOUT
					&& (offline || waited > config.fallbackTimeoutSeconds * 1000L)) {
				return CompletableFuture.supplyAsync(() -> computeApproximate(cx, cz, cause.toString()), cpu);
			}
			long delay = offline ? 30 : 10;
			return CompletableFuture.supplyAsync(() -> null, CompletableFuture.delayedExecutor(delay, TimeUnit.SECONDS))
					.thenCompose(x -> governor.gate()).thenCompose(x -> attempt(cx, cz, firstAttempt));
		});
	}

	// ------------------------------------------------------------------ data gathering

	record Data(TerrariumElevation.Sampler elev, List<Shape> shapes, boolean featuresMissing) {
	}

	/** {south, west, north, east} of an x/z box (samples the box outline because the projection shears). */
	double[] geoBox(double x0, double z0, double x1, double z1) {
		double s = 90, w = 180, n = -90, e = -180;
		boolean any = false;
		for (int i = 0; i <= 4; i++) {
			for (int j = 0; j <= 4; j++) {
				if (i != 0 && i != 4 && j != 0 && j != 4) continue;
				double x = x0 + (x1 - x0) * i / 4, z = z0 + (z1 - z0) * j / 4;
				double[] g = proj.toGeo(x, z);
				if (Double.isNaN(g[0])) continue;
				any = true;
				s = Math.min(s, g[0]);
				n = Math.max(n, g[0]);
				w = Math.min(w, g[1]);
				e = Math.max(e, g[1]);
			}
		}
		if (!any) return null;
		if (e - w > 180) return null; // straddles the projection seam: treat as off-planet
		return new double[] {s, w, n, e};
	}

	CompletableFuture<Data> gather(int cx, int cz) {
		return gather(cx, cz, System.currentTimeMillis());
	}

	CompletableFuture<Data> gather(int cx, int cz, long firstAttempt) {
		double x0 = cx * 16.0 - MARGIN, z0 = cz * 16.0 - MARGIN, x1 = cx * 16.0 + 16 + MARGIN, z1 = cz * 16.0 + 16 + MARGIN;
		double[] box = geoBox(x0, z0, x1, z1);
		if (box == null) return CompletableFuture.completedFuture(new Data(null, List.of(), false));
		boolean wantOsm = config.buildings || config.roads || config.water || config.vegetation;
		CompletableFuture<List<Shape>> shapesF = wantOsm && Math.abs(box[0]) < 84 && Math.abs(box[2]) < 84 ? osmShapes(box) : CompletableFuture.completedFuture(List.of());
		// Map features are optional: if OpenStreetMap stays unreachable for half the fallback timeout,
		// build REAL terrain without features (flagged) instead of waiting or going fully approximate.
		CompletableFuture<List<Shape>> tolerant = shapesF.handle((l, e) -> {
			if (e == null) return l;
			if (System.currentTimeMillis() - firstAttempt > config.fallbackTimeoutSeconds * 500L) return null;
			throw new java.util.concurrent.CompletionException(e);
		});
		return tolerant.thenCompose(shapes0 -> {
			boolean missing = shapes0 == null;
			List<Shape> shapes = missing ? List.of() : shapes0;
			Set<Long> tiles = new HashSet<>(elevation.tilesFor(box[0], box[1], box[2], box[3]));
			for (double[] ref : referencePoints(shapes, cx, cz)) {
				double[] g = proj.toGeo(ref[0], ref[1]);
				if (!Double.isNaN(g[0])) tiles.addAll(elevation.tilesFor(g[0], g[1], g[0], g[1]));
			}
			return elevation.sampler(tiles).thenApply(s -> new Data(s, shapes, missing));
		});
	}

	private CompletableFuture<List<Shape>> osmShapes(double[] box) {
		com.zmftech.omniverse.core.data.VectorTileSource v = vectors;
		if (v != null && config.featureSource == OmniConfig.FeatureSource.OPENFREEMAP) {
			return vectorShapes(v, box).exceptionallyCompose(e -> {
				System.err.println("[ZMF Omniverse] vector tiles failed, trying Overpass: " + e);
				return overpassShapes(box);
			});
		}
		return overpassShapes(box);
	}

	private CompletableFuture<List<Shape>> vectorShapes(com.zmftech.omniverse.core.data.VectorTileSource v, double[] box) {
		int z = com.zmftech.omniverse.core.data.VectorTileSource.Z;
		int x0 = WebMercator.tileX(box[1], z), x1 = WebMercator.tileX(box[3], z);
		int y0 = WebMercator.tileY(box[2], z), y1 = WebMercator.tileY(box[0], z);
		List<CompletableFuture<List<Shape>>> parts = new ArrayList<>();
		for (int x = x0; x <= x1; x++) {
			for (int y = y0; y <= y1; y++) {
				final int tx = x, ty = y;
				long key = WebMercator.key(z, tx, ty) ^ 0x4000000000000000L;
				List<Shape> have;
				synchronized (projected) {
					have = projected.get(key);
				}
				if (have != null) {
					parts.add(CompletableFuture.completedFuture(have));
					continue;
				}
				parts.add(v.tile(tx, ty).thenApplyAsync(t -> {
					List<Shape> l = new ArrayList<>(t.features.size());
					for (OsmModel.Feature f : t.features) if (!f.outer.isEmpty() && f.outer.get(0).size() >= 2) l.add(new Shape(f, proj));
					synchronized (projected) {
						projected.put(key, l);
					}
					return l;
				}, cpu));
			}
		}
		return CompletableFuture.allOf(parts.toArray(new CompletableFuture[0])).thenApply(x -> {
			Map<Long, Shape> dedup = new HashMap<>();
			for (CompletableFuture<List<Shape>> p : parts) for (Shape s : p.join()) dedup.putIfAbsent(s.src.id, s);
			return new ArrayList<>(dedup.values());
		});
	}

	private CompletableFuture<List<Shape>> overpassShapes(double[] box) {
		int x0 = WebMercator.tileX(box[1], OsmTileService.Z), x1 = WebMercator.tileX(box[3], OsmTileService.Z);
		int y0 = WebMercator.tileY(box[2], OsmTileService.Z), y1 = WebMercator.tileY(box[0], OsmTileService.Z);
		List<CompletableFuture<List<Shape>>> parts = new ArrayList<>();
		for (int x = x0; x <= x1; x++) {
			for (int y = y0; y <= y1; y++) {
				final int tx = x, ty = y;
				long key = WebMercator.key(OsmTileService.Z, tx, ty);
				List<Shape> have;
				synchronized (projected) {
					have = projected.get(key);
				}
				if (have != null) {
					parts.add(CompletableFuture.completedFuture(have));
					continue;
				}
				parts.add(osm.tile(tx, ty).thenApplyAsync(t -> {
					List<Shape> l = new ArrayList<>(t.features.size());
					for (OsmModel.Feature f : t.features) {
						if (f.outer.isEmpty() || f.outer.get(0).size() < 2) continue;
						l.add(new Shape(f, proj));
					}
					synchronized (projected) {
						projected.put(key, l);
					}
					return l;
				}, cpu));
			}
		}
		return CompletableFuture.allOf(parts.toArray(new CompletableFuture[0])).thenApply(v -> {
			Map<Long, Shape> dedup = new HashMap<>();
			for (CompletableFuture<List<Shape>> p : parts) for (Shape s : p.join()) dedup.putIfAbsent(s.src.id, s);
			return new ArrayList<>(dedup.values());
		});
	}

	/** Points whose elevation must be known so per-feature heights are identical in every chunk. */
	private List<double[]> referencePoints(List<Shape> shapes, int cx, int cz) {
		double x0 = cx * 16.0, z0 = cz * 16.0, x1 = x0 + 16, z1 = z0 + 16;
		List<double[]> pts = new ArrayList<>();
		for (Shape s : shapes) {
			if (!s.intersects(x0, z0, x1, z1, 24)) continue;
			Kind k = s.src.kind;
			if (k == Kind.BUILDING) pts.add(s.centroid());
			else if (k == Kind.WATER_AREA && s.src.tag("ele") == null) pts.addAll(shoreSamples(s, cx, cz));
			else if ((k == Kind.ROAD || k == Kind.RAIL) && isBridge(s)) {
				double[] r = s.rings.get(0);
				pts.add(new double[] {r[0], r[1]});
				pts.add(new double[] {r[r.length - 2], r[r.length - 1]});
			}
		}
		return pts;
	}

	/** Up to 16 shore vertices. Small lakes: spread around the whole ring. Big lakes: the ones nearest this chunk. */
	private List<double[]> shoreSamples(Shape s, int cx, int cz) {
		double[] r = s.rings.get(0);
		int n = r.length / 2;
		List<double[]> out = new ArrayList<>();
		double span = Math.max(s.maxX - s.minX, s.maxZ - s.minZ);
		if (span < 4000) {
			int step = Math.max(1, n / 16);
			for (int i = 0; i < n; i += step) out.add(new double[] {r[i * 2], r[i * 2 + 1]});
		} else {
			// Snap to a coarse 2 km grid cell so neighbouring chunks pick the same sample set.
			double gx = Math.floor(cx * 16.0 / 2048) * 2048 + 1024, gz = Math.floor(cz * 16.0 / 2048) * 2048 + 1024;
			List<double[]> cand = new ArrayList<>();
			for (int i = 0; i < n; i++) cand.add(new double[] {r[i * 2], r[i * 2 + 1]});
			cand.sort((a, b) -> Double.compare(Math.hypot(a[0] - gx, a[1] - gz), Math.hypot(b[0] - gx, b[1] - gz)));
			for (int i = 0; i < Math.min(16, cand.size()); i++) out.add(cand.get(i));
		}
		return out;
	}

	static boolean isBridge(Shape s) {
		String b = s.src.tag("bridge");
		return b != null && !b.equals("no");
	}

	static boolean isTunnel(Shape s) {
		String t = s.src.tag("tunnel");
		return t != null && !t.equals("no");
	}

	// ------------------------------------------------------------------ computation

	private static final int G = 20; // 16 + 2 border each side

	ChunkPlan compute(int cx, int cz, Data d) {
		governor.acquireCpu();
		long t0 = System.nanoTime();
		try {
			ChunkPlan p = new ChunkPlan(cx, cz);
			if (d.elev() == null) return offPlanet(p);
			int bx = cx * 16, bz = cz * 16;
			// --- elevation grid with 2-block border (for slope + shore detection)
			double[] elev = new double[G * G];
			double[] lat = new double[G * G];
			boolean anyMissing = false;
			for (int gz = 0; gz < G; gz++) {
				for (int gx = 0; gx < G; gx++) {
					double x = bx + gx - 2 + 0.5, z = bz + gz - 2 + 0.5;
					double[] g = proj.toGeo(x, z);
					int i = gz * G + gx;
					lat[i] = g[0];
					if (Double.isNaN(g[0])) {
						elev[i] = Double.NaN;
						continue;
					}
					double e = d.elev().sample(g[0], g[1]);
					if (Double.isNaN(e)) anyMissing = true;
					elev[i] = e;
				}
			}
			if (anyMissing) throw new IllegalStateException("elevation tile missing after load");
			if (d.featuresMissing()) {
				p.featuresMissing = true;
				p.note = "Real terrain; map features (buildings/roads) unavailable when generated";
			}
			Raster r = new Raster(p, bx, bz, elev, lat, d.shapes(), d.elev());
			r.run();
			OmniStats.chunksPlanned.incrementAndGet();
			return p;
		} finally {
			OmniStats.planNanos.addAndGet(System.nanoTime() - t0);
			governor.releaseCpu();
		}
	}

	ChunkPlan computeApproximate(int cx, int cz, String why) {
		ChunkPlan p = new ChunkPlan(cx, cz);
		p.approximate = true;
		p.note = "APPROXIMATE: real geographic data unavailable (" + why + ")";
		approximateChunks.add(chunkKey(cx, cz));
		OmniStats.chunksApproximate.incrementAndGet();
		int top = VerticalScale.SEA_LEVEL_Y + 1;
		for (int i = 0; i < 256; i++) {
			p.runs[i] = new int[] {top - config.crustDepth, top - config.crustDepth, Mat.BEDROCK,
					top - config.crustDepth + 1, top - 4, Mat.STONE, top - 3, top - 1, Mat.DIRT, top, top, Mat.GRASS};
		}
		return p;
	}

	private ChunkPlan offPlanet(ChunkPlan p) {
		p.offPlanet = true;
		p.note = "Beyond the edge of the projected Earth";
		for (int i = 0; i < 256; i++) p.runs[i] = new int[] {VerticalScale.SEA_LEVEL_Y - 1, VerticalScale.SEA_LEVEL_Y - 1, Mat.BEDROCK};
		return p;
	}

	/** Deterministic hash of a world position (no world seed involved: Earth is the same everywhere). */
	static long hash(long x, long y, long z) {
		long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ y * 0x165667B19E3779F9L;
		h ^= h >>> 31;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 29;
		return h;
	}

	static double rand01(long x, long y, long z) {
		return (hash(x, y, z) >>> 11) * 0x1.0p-53;
	}

	static double snowline(double lat) {
		return Math.max(0, 5600 - 80 * Math.abs(lat));
	}

	static double parseMeters(String v) {
		if (v == null) return Double.NaN;
		String s = v.trim().toLowerCase().replace(',', '.');
		try {
			if (s.endsWith("'") || s.endsWith("ft")) return Double.parseDouble(s.replaceAll("[^0-9.]", "")) * 0.3048;
			s = s.replaceAll("[^0-9.\\-].*$", "").replace("m", "").trim();
			return s.isEmpty() ? Double.NaN : Double.parseDouble(s);
		} catch (NumberFormatException e) {
			return Double.NaN;
		}
	}

	/** Building height in metres from tags, with documented per-type defaults. */
	public static double buildingHeight(Map<String, String> t) {
		double h = parseMeters(t.get("height"));
		if (!Double.isNaN(h) && h > 0) return Math.min(h, 900);
		double lv = parseMeters(t.get("building:levels"));
		if (!Double.isNaN(lv) && lv > 0) {
			double roof = parseMeters(t.get("roof:levels"));
			return Math.min(900, lv * 3.2 + (Double.isNaN(roof) ? 0 : roof * 2.5) + 1);
		}
		String b = t.getOrDefault("building", "yes");
		return switch (b) {
			case "garage", "garages", "shed", "carport", "hut", "kiosk", "roof", "toilets", "greenhouse" -> 3.5;
			case "house", "detached", "semidetached_house", "bungalow", "terrace", "farm", "cabin", "static_caravan" -> 7.5;
			case "apartments", "dormitory", "hotel" -> 14;
			case "commercial", "retail", "supermarket", "office" -> 9;
			case "industrial", "warehouse", "manufacture", "hangar" -> 10;
			case "school", "university", "college", "hospital", "civic", "public", "government" -> 12;
			case "church", "cathedral", "mosque", "temple", "synagogue", "chapel" -> 15;
			case "stadium", "grandstand" -> 18;
			default -> 7;
		};
	}

	static boolean isLevelsKnown(Map<String, String> t) {
		return !Double.isNaN(parseMeters(t.get("building:levels")));
	}

	// ------------------------------------------------------------------ rasteriser

	private final class Raster {
		final ChunkPlan p;
		final int bx, bz;
		final double[] elev, lat;
		final List<Shape> shapes;
		final TerrariumElevation.Sampler sampler;
		final int[] groundY = new int[256];
		final int[] waterTop = new int[256];
		final int[] surfaceMat = new int[256];
		final int[] subMat = new int[256];
		final int[] landcover = new int[256];
		final Shape[] building = new Shape[256];
		final int[] bBase = new int[256], bTop = new int[256];
		final boolean[] bWall = new boolean[256], bDoor = new boolean[256];
		final int[] road = new int[256], roadY = new int[256], roadRank = new int[256];
		final boolean[] roadBridge = new boolean[256];
		final boolean[] ocean = new boolean[256];
		final Map<Long, Integer> lakeLevels = new HashMap<>();
		final List<int[]> extras = new ArrayList<>();

		Raster(ChunkPlan p, int bx, int bz, double[] elev, double[] lat, List<Shape> shapes, TerrariumElevation.Sampler sampler) {
			this.p = p;
			this.bx = bx;
			this.bz = bz;
			this.elev = elev;
			this.lat = lat;
			this.shapes = shapes;
			this.sampler = sampler;
		}

		double e(int lx, int lz) {
			return elev[(lz + 2) * G + lx + 2];
		}

		double sampleAt(double x, double z) {
			double[] g = proj.toGeo(x, z);
			return Double.isNaN(g[0]) ? 0 : sampler.sample(g[0], g[1]);
		}

		void run() {
			double x0 = bx, z0 = bz, x1 = bx + 16, z1 = bz + 16;
			List<Shape> local = new ArrayList<>();
			for (Shape s : shapes) if (s.intersects(x0, z0, x1, z1, 30)) local.add(s);

			// 1. base terrain + land cover + ocean
			for (int lz = 0; lz < 16; lz++) {
				for (int lx = 0; lx < 16; lx++) {
					int i = ChunkPlan.idx(lx, lz);
					double el = e(lx, lz);
					groundY[i] = Double.isNaN(el) ? VerticalScale.SEA_LEVEL_Y - 1 : (int) Math.floor(VerticalScale.toY(el));
					waterTop[i] = Integer.MIN_VALUE;
					landcover[i] = -1;
				}
			}
			if (config.vegetation || config.water) landcover(local);
			for (int lz = 0; lz < 16; lz++) {
				for (int lx = 0; lx < 16; lx++) {
					int i = ChunkPlan.idx(lx, lz);
					double el = e(lx, lz);
					if (el <= 0.0 && landcover[i] < 0) {
						ocean[i] = true;
						waterTop[i] = VerticalScale.SEA_LEVEL_Y;
						groundY[i] = Math.min(groundY[i], VerticalScale.SEA_LEVEL_Y - 1);
					}
				}
			}
			// 2. lakes / rivers
			if (config.water) water(local);
			// 3. surface materials
			surfaces();
			// 4. roads, rail, runways, paved areas
			if (config.roads) transport(local);
			// 5. buildings
			if (config.buildings) buildings(local);
			// 6. emit runs
			emit();
			// 7. vegetation
			if (config.vegetation) vegetation();
			int[] ex = new int[extras.size() * 4];
			for (int k = 0; k < extras.size(); k++) System.arraycopy(extras.get(k), 0, ex, k * 4, 4);
			p.extras = ex;
		}

		// --- land cover classes
		static final int LC_FOREST = 1, LC_GRASS = 2, LC_FARM = 3, LC_PARK = 4, LC_RES = 5, LC_URBAN = 6, LC_SAND = 7,
				LC_WET = 8, LC_ROCK = 9, LC_GLACIER = 10, LC_SCRUB = 11, LC_PAVED_HINT = 12, LC_NEEDLE = 13;

		int lcClass(Map<String, String> t) {
			String n = t.getOrDefault("natural", ""), l = t.getOrDefault("landuse", ""), le = t.getOrDefault("leisure", "");
			if (n.equals("wood") || l.equals("forest")) return "needleleaved".equals(t.get("leaf_type")) ? LC_NEEDLE : LC_FOREST;
			if (n.equals("scrub") || n.equals("heath")) return LC_SCRUB;
			if (n.equals("grassland") || l.equals("grass") || l.equals("meadow") || l.equals("village_green")) return LC_GRASS;
			if (l.equals("farmland") || l.equals("orchard") || l.equals("vineyard") || l.equals("allotments")) return LC_FARM;
			if (le.equals("park") || le.equals("garden") || le.equals("golf_course") || le.equals("pitch") || le.equals("playground")
					|| l.equals("recreation_ground") || l.equals("cemetery")) return LC_PARK;
			if (l.equals("residential")) return LC_RES;
			if (l.equals("commercial") || l.equals("industrial") || l.equals("retail")) return LC_URBAN;
			if (n.equals("sand") || n.equals("beach")) return LC_SAND;
			if (n.equals("wetland")) return LC_WET;
			if (n.equals("bare_rock") || n.equals("scree") || l.equals("quarry")) return LC_ROCK;
			if (n.equals("glacier")) return LC_GLACIER;
			return LC_GRASS;
		}

		void landcover(List<Shape> local) {
			List<Shape> lc = new ArrayList<>();
			for (Shape s : local) {
				Kind k = s.src.kind;
				if (k == Kind.LANDCOVER || k == Kind.BUILDING || k == Kind.PAVED_AREA) lc.add(s);
			}
			if (lc.isEmpty()) return;
			for (int lz = 0; lz < 16; lz++) {
				for (int lx = 0; lx < 16; lx++) {
					double x = bx + lx + 0.5, z = bz + lz + 0.5;
					double bestArea = Double.MAX_VALUE;
					int best = -1;
					for (Shape s : lc) {
						if (!s.contains(x, z)) continue;
						double a = (s.maxX - s.minX) * (s.maxZ - s.minZ);
						int cls = s.src.kind == Kind.LANDCOVER ? lcClass(s.src.tags) : LC_PAVED_HINT;
						if (a < bestArea) {
							bestArea = a;
							best = cls;
						}
					}
					landcover[ChunkPlan.idx(lx, lz)] = best;
				}
			}
		}

		int lakeLevel(Shape s) {
			return lakeLevels.computeIfAbsent(s.src.id, id -> {
				double ele = parseMeters(s.src.tag("ele"));
				if (!Double.isNaN(ele)) return (int) Math.floor(VerticalScale.toY(ele));
				double min = Double.MAX_VALUE;
				for (double[] pt : shoreSamples(s, p.cx, p.cz)) {
					double v = sampleAt(pt[0], pt[1]);
					if (!Double.isNaN(v)) min = Math.min(min, v);
				}
				if (min == Double.MAX_VALUE) return Integer.MIN_VALUE;
				return (int) Math.floor(VerticalScale.toY(min));
			});
		}

		void water(List<Shape> local) {
			for (Shape s : local) {
				if (s.src.kind != Kind.WATER_AREA) continue;
				int level = lakeLevel(s);
				if (level == Integer.MIN_VALUE) continue;
				for (int lz = 0; lz < 16; lz++) {
					for (int lx = 0; lx < 16; lx++) {
						int i = ChunkPlan.idx(lx, lz);
						if (ocean[i]) continue;
						double x = bx + lx + 0.5, z = bz + lz + 0.5;
						if (!s.contains(x, z)) continue;
						double dist = s.distance(x, z, 64);
						int depth = (int) Math.min(24, 2 + dist / 5);
						waterTop[i] = Math.max(waterTop[i], level);
						groundY[i] = Math.min(groundY[i], level - depth);
						landcover[i] = -1;
						p.waterColumns++;
					}
				}
			}
			for (Shape s : local) {
				if (s.src.kind != Kind.WATERWAY || isTunnel(s)) continue;
				String ww = s.src.tag("waterway");
				double w = parseMeters(s.src.tag("width"));
				if (Double.isNaN(w)) w = switch (ww) {
					case "river" -> 14;
					case "canal" -> 10;
					case "stream" -> 3;
					default -> 1.5;
				};
				int depth = ww.equals("river") ? 3 : ww.equals("canal") ? 3 : ww.equals("stream") ? 1 : 1;
				double half = w / 2;
				for (int lz = 0; lz < 16; lz++) {
					for (int lx = 0; lx < 16; lx++) {
						int i = ChunkPlan.idx(lx, lz);
						if (ocean[i] || waterTop[i] != Integer.MIN_VALUE) continue;
						double x = bx + lx + 0.5, z = bz + lz + 0.5;
						if (s.distance(x, z, half + 1) > half) continue;
						int top = groundY[i] - 1;
						waterTop[i] = top;
						groundY[i] = top - depth;
						p.waterColumns++;
					}
				}
			}
		}

		void surfaces() {
			for (int lz = 0; lz < 16; lz++) {
				for (int lx = 0; lx < 16; lx++) {
					int i = ChunkPlan.idx(lx, lz);
					double el = e(lx, lz);
					double la = lat[(lz + 2) * G + lx + 2];
					double slope = 0;
					for (int[] o : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
						double n = elev[(lz + 2 + o[1]) * G + lx + 2 + o[0]];
						slope = Math.max(slope, Math.abs(VerticalScale.toY(n) - VerticalScale.toY(el)));
					}
					int lc = landcover[i];
					int top = Mat.GRASS, sub = Mat.DIRT;
					if (Double.isNaN(el)) {
						top = Mat.BEDROCK;
						sub = Mat.BEDROCK;
					} else if (waterTop[i] != Integer.MIN_VALUE) {
						double depth = waterTop[i] - groundY[i];
						long h = hash(bx + lx, 0, bz + lz);
						if (ocean[i]) top = depth < 25 ? Mat.SAND : (h & 3) == 0 ? Mat.CLAY : Mat.GRAVEL;
						else top = depth < 3 ? Mat.SAND : (h & 1) == 0 ? Mat.GRAVEL : Mat.CLAY;
						if (Math.abs(la) > 66) top = Mat.GRAVEL;
						sub = top == Mat.SAND ? Mat.SAND : Mat.GRAVEL;
					} else if (lc == LC_GLACIER) {
						top = Mat.PACKED_ICE;
						sub = Mat.PACKED_ICE;
					} else if (el > snowline(la) || Math.abs(la) > 72) {
						top = Mat.SNOW_BLOCK;
						sub = slope > 2 ? Mat.STONE : Mat.DIRT;
					} else if (slope >= 3 || lc == LC_ROCK) {
						top = (hash(bx + lx, 1, bz + lz) & 3) == 0 ? Mat.GRAVEL : Mat.STONE;
						sub = Mat.STONE;
					} else if (lc == LC_SAND || (lc < 0 && el > 0 && el < 2.5 && nearOcean(lx, lz))) {
						top = Mat.SAND;
						sub = Mat.SANDSTONE;
					} else if (lc == LC_WET) {
						top = (hash(bx + lx, 2, bz + lz) & 1) == 0 ? Mat.MUD : Mat.GRASS;
						sub = Mat.MUD;
					} else if (lc == LC_NEEDLE || (lc == LC_FOREST && Math.abs(la) > 52)) {
						top = (hash(bx + lx, 3, bz + lz) % 3) == 0 ? Mat.PODZOL : Mat.GRASS;
					} else if (lc == LC_FARM) {
						top = ((bx + lx) & 3) == 0 ? Mat.COARSE_DIRT : Mat.FARMLAND_ROW;
					} else if (lc == LC_PAVED_HINT || lc == LC_URBAN) {
						top = Mat.GRASS;
					}
					surfaceMat[i] = top;
					subMat[i] = sub;
				}
			}
		}

		boolean nearOcean(int lx, int lz) {
			for (int dz = -2; dz <= 2; dz++) {
				for (int dx = -2; dx <= 2; dx++) {
					double n = elev[(lz + 2 + dz) * G + lx + 2 + dx];
					if (n <= 0) return true;
				}
			}
			return false;
		}

		int roadRank(Shape s) {
			if (s.src.kind == Kind.RUNWAY) return 9;
			if (s.src.kind == Kind.RAIL) return 3;
			String h = s.src.tag("highway");
			if (h == null) return 1;
			return switch (h) {
				case "motorway", "trunk", "motorway_link", "trunk_link" -> 8;
				case "primary", "primary_link" -> 7;
				case "secondary", "secondary_link" -> 6;
				case "tertiary", "tertiary_link" -> 5;
				case "residential", "unclassified", "living_street", "road" -> 4;
				case "service" -> 2;
				default -> 1;
			};
		}

		double roadWidth(Shape s) {
			double w = parseMeters(s.src.tag("width"));
			if (!Double.isNaN(w) && w > 0.5 && w < 120) return w;
			if (s.src.kind == Kind.RUNWAY) return "runway".equals(s.src.tag("aeroway")) ? 45 : 18;
			if (s.src.kind == Kind.RAIL) return 3;
			double lanes = parseMeters(s.src.tag("lanes"));
			if (!Double.isNaN(lanes) && lanes > 0) return Math.min(40, lanes * 3.5 + 1);
			String h = s.src.tag("highway");
			return switch (h == null ? "" : h) {
				case "motorway", "trunk" -> 14;
				case "primary" -> 11;
				case "secondary" -> 9;
				case "tertiary", "motorway_link", "trunk_link", "primary_link" -> 8;
				case "residential", "unclassified", "living_street", "road", "secondary_link", "tertiary_link" -> 6;
				case "service" -> 4;
				case "track" -> 3;
				default -> 2;
			};
		}

		int roadMat(Shape s) {
			if (s.src.kind == Kind.RUNWAY) return Mat.RUNWAY;
			if (s.src.kind == Kind.RAIL) return Mat.RAIL_BED;
			if (s.src.kind == Kind.PAVED_AREA) return "parking".equals(s.src.tag("amenity")) ? Mat.PAVED : Mat.SIDEWALK;
			String h = s.src.tag("highway");
			String surf = s.src.tag("surface");
			if (surf != null && (surf.equals("dirt") || surf.equals("ground") || surf.equals("unpaved") || surf.equals("gravel") || surf.equals("grass"))) return Mat.PATH;
			return switch (h == null ? "" : h) {
				case "motorway", "trunk", "motorway_link", "trunk_link", "primary" -> Mat.ROAD_MAJOR;
				case "footway", "pedestrian", "steps", "cycleway", "sidewalk", "corridor" -> Mat.SIDEWALK;
				case "path", "track", "bridleway" -> Mat.PATH;
				default -> Mat.ROAD;
			};
		}

		void transport(List<Shape> local) {
			for (Shape s : local) {
				Kind k = s.src.kind;
				if (k == Kind.PAVED_AREA) {
					for (int lz = 0; lz < 16; lz++) {
						for (int lx = 0; lx < 16; lx++) {
							int i = ChunkPlan.idx(lx, lz);
							if (waterTop[i] != Integer.MIN_VALUE || roadRank[i] > 0) continue;
							if (!s.contains(bx + lx + 0.5, bz + lz + 0.5)) continue;
							road[i] = roadMat(s);
							roadRank[i] = 1;
							roadY[i] = groundY[i];
						}
					}
					continue;
				}
				if (k != Kind.ROAD && k != Kind.RAIL && k != Kind.RUNWAY) continue;
				if (isTunnel(s)) continue;
				double half = roadWidth(s) / 2;
				int rank = roadRank(s);
				int mat = roadMat(s);
				boolean bridge = isBridge(s);
				int deck = Integer.MIN_VALUE;
				if (bridge) {
					double[] r = s.rings.get(0);
					double ea = sampleAt(r[0], r[1]), eb = sampleAt(r[r.length - 2], r[r.length - 1]);
					deck = (int) Math.floor(VerticalScale.toY(Math.max(ea, eb)));
				}
				for (int lz = 0; lz < 16; lz++) {
					for (int lx = 0; lx < 16; lx++) {
						int i = ChunkPlan.idx(lx, lz);
						if (rank < roadRank[i]) continue;
						double x = bx + lx + 0.5, z = bz + lz + 0.5;
						if (s.distance(x, z, half + 1) > half) continue;
						boolean water = waterTop[i] != Integer.MIN_VALUE;
						if (bridge && deck != Integer.MIN_VALUE && deck > Math.max(groundY[i], water ? waterTop[i] : groundY[i]) + 1) {
							roadBridge[i] = true;
							roadY[i] = deck;
						} else {
							if (water) continue; // no bridge mapped: don't pave the river
							roadBridge[i] = false;
							roadY[i] = groundY[i];
						}
						road[i] = mat;
						roadRank[i] = rank;
						p.roads++;
					}
				}
			}
		}

		void buildings(List<Shape> local) {
			for (Shape s : local) {
				if (s.src.kind != Kind.BUILDING) continue;
				double[] c = s.centroid();
				double ce = sampleAt(c[0], c[1]);
				int base = (int) Math.round(VerticalScale.toY(Double.isNaN(ce) ? 0 : ce));
				int h = (int) Math.max(3, Math.round(buildingHeight(s.src.tags)));
				double[] ent = s.entrance();
				boolean placed = false;
				for (int lz = 0; lz < 16; lz++) {
					for (int lx = 0; lx < 16; lx++) {
						int i = ChunkPlan.idx(lx, lz);
						double x = bx + lx + 0.5, z = bz + lz + 0.5;
						if (!s.contains(x, z)) continue;
						if (building[i] != null && bTop[i] >= base + h) continue;
						boolean wall = !s.contains(x + 1, z) || !s.contains(x - 1, z) || !s.contains(x, z + 1) || !s.contains(x, z - 1);
						building[i] = s;
						bBase[i] = base;
						bTop[i] = base + h;
						bWall[i] = wall;
						bDoor[i] = wall && Math.hypot(x - ent[0], z - ent[1]) < 1.3;
						if (ocean[i] || waterTop[i] != Integer.MIN_VALUE) {
							waterTop[i] = Integer.MIN_VALUE; // buildings on mapped piers/landfill
						}
						placed = true;
					}
				}
				if (placed) p.buildings++;
			}
			if (p.buildings > 0) OmniStats.buildingsPlaced.addAndGet(p.buildings);
		}

		int[] style(Shape s) {
			Map<String, String> t = s.src.tags;
			long h = s.src.id * 0x9E3779B97F4A7C15L;
			int variant = (int) ((h >>> 40) & 3);
			String mat = t.getOrDefault("building:material", "");
			String b = t.getOrDefault("building", "yes");
			double height = buildingHeight(t);
			int wall, roof, glass = Mat.GLASS, floor = Mat.FLOOR;
			switch (mat) {
				case "brick" -> wall = Mat.BRICKS;
				case "glass" -> wall = Mat.BLUE_GLASS;
				case "wood", "timber_framing" -> wall = Mat.SPRUCE_PLANKS;
				case "stone", "sandstone", "limestone" -> wall = Mat.STONE_BRICKS;
				case "concrete", "cement_block" -> wall = Mat.LIGHT_GRAY_CONCRETE;
				default -> {
					if (height > 45) wall = variant == 0 ? Mat.BLUE_GLASS : variant == 1 ? Mat.LIGHT_GRAY_CONCRETE : Mat.QUARTZ;
					else if (b.equals("house") || b.equals("detached") || b.equals("semidetached_house") || b.equals("terrace") || b.equals("bungalow") || b.equals("residential") || b.equals("farm") || b.equals("cabin"))
						wall = new int[] {Mat.WHITE_CONCRETE, Mat.BRICKS, Mat.OAK_PLANKS, Mat.TERRACOTTA}[variant];
					else if (b.equals("church") || b.equals("cathedral") || b.equals("chapel") || b.equals("government") || b.equals("civic")) wall = Mat.STONE_BRICKS;
					else if (b.equals("industrial") || b.equals("warehouse") || b.equals("manufacture") || b.equals("hangar")) wall = variant < 2 ? Mat.GRAY_CONCRETE : Mat.LIGHT_GRAY_CONCRETE;
					else if (b.equals("school") || b.equals("university") || b.equals("college") || b.equals("hospital")) wall = variant < 2 ? Mat.BRICKS : Mat.WHITE_CONCRETE;
					else wall = new int[] {Mat.LIGHT_GRAY_CONCRETE, Mat.WHITE_CONCRETE, Mat.BRICKS, Mat.SMOOTH_SANDSTONE}[variant];
				}
			}
			boolean small = height < 9;
			roof = small ? (variant < 2 ? Mat.DARK_OAK_PLANKS : Mat.DEEPSLATE_TILES) : Mat.GRAY_CONCRETE;
			if (small && (wall == Mat.OAK_PLANKS || wall == Mat.SPRUCE_PLANKS)) floor = Mat.SPRUCE_PLANKS;
			return new int[] {wall, roof, glass, floor};
		}

		void emit() {
			int crust = config.crustDepth;
			for (int lz = 0; lz < 16; lz++) {
				for (int lx = 0; lx < 16; lx++) {
					int i = ChunkPlan.idx(lx, lz);
					RunBuilder rb = new RunBuilder();
					int wx = bx + lx, wz = bz + lz;
					Shape b = building[i];
					int ground = b != null ? bBase[i] : groundY[i];
					int floorY = Math.max(VerticalScale.MIN_Y, ground - crust);
					rb.add(floorY, floorY, Mat.BEDROCK);
					// rock with deterministic ores
					int stoneTop = ground - 4;
					int dsTop = Math.min(stoneTop, floorY + 24);
					for (int y = floorY + 1; y <= stoneTop; y++) {
						boolean deep = y <= dsTop;
						rb.add(y, y, ore(wx, y, wz, ground - y, deep));
					}
					rb.compact();
					int sub = subMat[i];
					int top = surfaceMat[i];
					if (b != null) {
						sub = Mat.DIRT;
						top = Mat.FLOOR;
					}
					rb.add(stoneTop + 1, ground - 1, sub);
					rb.add(ground, ground, top);
					if (b != null) building(rb, i, lx, lz, b);
					else {
						int wt = waterTop[i];
						if (wt != Integer.MIN_VALUE && wt > ground) rb.add(ground + 1, wt, Mat.WATER);
						if (road[i] != 0) {
							if (roadBridge[i]) rb.add(roadY[i], roadY[i], road[i] == Mat.RAIL_BED ? Mat.POLISHED_ANDESITE : Mat.BRIDGE_DECK);
							else rb.add(ground, ground, road[i]);
						}
					}
					p.runs[i] = rb.build();
				}
			}
		}

		int ore(int x, int y, int z, int depth, boolean deep) {
			double r = rand01(x, y, z);
			if (deep) {
				if (r < 0.0009) return Mat.DS_DIAMOND_ORE;
				if (r < 0.0040) return Mat.DS_REDSTONE_ORE;
				if (r < 0.0055) return Mat.DS_GOLD_ORE;
				if (r < 0.0090) return Mat.DS_IRON_ORE;
				return (r > 0.985) ? Mat.TUFF : Mat.DEEPSLATE;
			}
			if (depth > 6) {
				if (r < 0.0080) return Mat.COAL_ORE;
				if (r < 0.0140) return Mat.IRON_ORE;
				if (r < 0.0180) return Mat.COPPER_ORE;
				if (depth > 24 && r < 0.0195) return Mat.GOLD_ORE;
				if (depth > 24 && r < 0.0210) return Mat.LAPIS_ORE;
				if (depth > 30 && r < 0.0225) return Mat.REDSTONE_ORE;
			}
			return Mat.STONE;
		}

		void building(RunBuilder rb, int i, int lx, int lz, Shape s) {
			int[] st = style(s);
			int base = bBase[i], topY = Math.min(VerticalScale.MAX_Y - 2, bTop[i]);
			int wx = bx + lx, wz = bz + lz;
			Map<String, String> t = s.src.tags;
			int storey = 4;
			if (isLevelsKnown(t)) {
				double lv = parseMeters(t.get("building:levels"));
				storey = (int) Math.max(3, Math.min(5, Math.round((topY - base) / Math.max(1, lv))));
			}
			if (bWall[i]) {
				for (int y = base + 1; y < topY; y++) {
					int rel = (y - base) % storey;
					boolean window = (rel == 2 || (storey >= 4 && rel == 3)) && Math.floorMod(wx + wz, 3) != 0 && !(st[0] == Mat.BLUE_GLASS);
					int m = window ? st[2] : st[0];
					if (bDoor[i] && (y == base + 1 || y == base + 2)) m = Mat.AIR;
					rb.add(y, y, m);
				}
			} else {
				String btype = t.getOrDefault("building", "yes");
				double[] ent = s.entrance();
				boolean nearDoor = Math.hypot(wx + 0.5 - ent[0], wz + 0.5 - ent[1]) < 3.0;
				boolean lightCell = Math.floorMod(wx, 6) == 3 && Math.floorMod(wz, 6) == 3;
				for (int y = base + 1; y < topY; y++) {
					int rel = (y - base) % storey;
					if (rel == 0) {
						rb.add(y, y, lightCell ? Mat.LIGHT : st[3]);
					} else if (rel == 1 && config.interiors && !nearDoor && !lightCell && y + 1 < topY) {
						int floor = (y - base) / storey;
						ArchitectureDNA.Room room = ArchitectureDNA.room(btype, floor, wx >> 2, wz >> 2, s.src.id);
						int f = ArchitectureDNA.furniture(room, wx & 3, wz & 3, s.src.id ^ ((long) wx << 32) ^ wz ^ ((long) y << 20));
						rb.add(y, y, f);
						if (f != Mat.AIR) p.furniture++;
					} else rb.add(y, y, Mat.AIR);
				}
				// ground-floor light so interiors never spawn hostile mobs
				if (Math.floorMod(wx, 6) == 3 && Math.floorMod(wz, 6) == 3) rb.add(base, base, Mat.LIGHT);
			}
			rb.add(topY, topY, st[1]);
		}

		void vegetation() {
			List<int[]> treeSpots = new ArrayList<>();
			for (int lz = 0; lz < 16; lz++) {
				for (int lx = 0; lx < 16; lx++) {
					int i = ChunkPlan.idx(lx, lz);
					if (building[i] != null || road[i] != 0 || waterTop[i] != Integer.MIN_VALUE) continue;
					int top = surfaceMat[i];
					if (top != Mat.GRASS && top != Mat.PODZOL && top != Mat.MUD) continue;
					int wx = bx + lx, wz = bz + lz;
					int y = groundY[i] + 1;
					double la = lat[(lz + 2) * G + lx + 2];
					double el = e(lx, lz);
					int lc = landcover[i];
					double density = switch (lc) {
						case LC_FOREST, LC_NEEDLE -> 0.05;
						case LC_PARK, LC_RES -> 0.012;
						case LC_SCRUB, LC_WET -> 0.012;
						case LC_GRASS -> 0.002;
						case LC_FARM, LC_ROCK, LC_SAND, LC_GLACIER, LC_PAVED_HINT -> 0.0;
						case LC_URBAN -> 0.002;
						default -> 0.007;
					} * config.treeDensity;
					if (el > snowline(la) - 700) density = 0;
					double r = rand01(wx, 7, wz);
					if (lx >= 2 && lx <= 13 && lz >= 2 && lz <= 13 && r < density && farFromTrees(treeSpots, lx, lz)) {
						treeSpots.add(new int[] {lx, lz});
						tree(lx, y, lz, la, lc, wx, wz);
						p.trees++;
						continue;
					}
					double r2 = rand01(wx, 8, wz);
					if (lc == LC_FARM) continue;
					if (r2 < 0.10) extras.add(new int[] {lx, y, lz, lc == LC_FOREST || lc == LC_NEEDLE ? Mat.FERN : Mat.SHORT_GRASS});
					else if (r2 < 0.112 && lc != LC_FOREST && lc != LC_NEEDLE) {
						int[] fl = {Mat.DANDELION, Mat.POPPY, Mat.CORNFLOWER, Mat.OXEYE};
						extras.add(new int[] {lx, y, lz, fl[(int) (hash(wx, 9, wz) & 3)]});
					}
				}
			}
		}

		boolean farFromTrees(List<int[]> spots, int lx, int lz) {
			for (int[] s : spots) if (Math.abs(s[0] - lx) < 4 && Math.abs(s[1] - lz) < 4) return false;
			return true;
		}

		void tree(int lx, int y, int lz, double la, int lc, int wx, int wz) {
			double al = Math.abs(la);
			long h = hash(wx, 11, wz);
			int log, leaves;
			boolean conifer = lc == LC_NEEDLE || al > 55 || (al > 42 && (h & 7) == 0);
			if (conifer) {
				log = Mat.SPRUCE_LOG;
				leaves = Mat.SPRUCE_LEAVES;
			} else if (al < 23) {
				boolean jungle = lc == LC_FOREST;
				log = jungle ? Mat.JUNGLE_LOG : Mat.ACACIA_LOG;
				leaves = jungle ? Mat.JUNGLE_LEAVES : Mat.ACACIA_LEAVES;
			} else if ((h & 3) == 0) {
				log = Mat.BIRCH_LOG;
				leaves = Mat.BIRCH_LEAVES;
			} else {
				log = Mat.OAK_LOG;
				leaves = Mat.OAK_LEAVES;
			}
			int height = (conifer ? 6 : 4) + (int) ((h >>> 8) % 3);
			if (lc == LC_SCRUB) height = 2;
			int topY = y + height - 1;
			if (conifer) {
				for (int dy = 2; dy <= height; dy++) {
					int rad = dy >= height - 1 ? 0 : (height - dy) % 2 == 0 ? 2 : 1;
					leafDisc(lx, y + dy, lz, rad, leaves, rad == 2);
				}
				extras.add(new int[] {lx, topY + 1, lz, leaves});
			} else {
				leafDisc(lx, topY - 1, lz, 2, leaves, true);
				leafDisc(lx, topY, lz, 2, leaves, true);
				leafDisc(lx, topY + 1, lz, 1, leaves, false);
				extras.add(new int[] {lx, topY + 2, lz, leaves});
			}
			for (int k = 0; k < height; k++) extras.add(new int[] {lx, y + k, lz, log});
		}

		void leafDisc(int cx, int y, int cz, int rad, int leaves, boolean trimCorners) {
			for (int dz = -rad; dz <= rad; dz++) {
				for (int dx = -rad; dx <= rad; dx++) {
					if (trimCorners && Math.abs(dx) == rad && Math.abs(dz) == rad) continue;
					int x = cx + dx, z = cz + dz;
					if (x < 0 || x > 15 || z < 0 || z > 15) continue;
					extras.add(new int[] {x, y, z, leaves});
				}
			}
		}
	}

	/** Accumulates inclusive runs and merges adjacent runs of the same material. */
	static final class RunBuilder {
		private int[] a = new int[48];
		private int n;

		void add(int y0, int y1, int m) {
			if (y1 < y0) return;
			if (n >= 3 && a[n - 1] == m && a[n - 2] == y0 - 1) {
				a[n - 2] = y1;
				return;
			}
			if (n + 3 > a.length) a = java.util.Arrays.copyOf(a, a.length * 2);
			a[n++] = y0;
			a[n++] = y1;
			a[n++] = m;
		}

		void compact() {
		}

		int[] build() {
			return java.util.Arrays.copyOf(a, n);
		}
	}
}
