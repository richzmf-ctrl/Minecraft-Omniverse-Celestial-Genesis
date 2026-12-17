package com.zmftech.omniverse.core.data;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import com.zmftech.omniverse.core.data.OsmModel.Feature;
import com.zmftech.omniverse.core.data.OsmModel.Kind;
import com.zmftech.omniverse.core.data.OsmModel.Ring;
import com.zmftech.omniverse.core.data.OsmModel.Tile;
import com.zmftech.omniverse.core.geo.WebMercator;
import com.zmftech.omniverse.core.util.Json;

/**
 * OpenStreetMap features via the Overpass API, requested per z15 tile (~1.2 km x 0.9 km at 43N),
 * never per block or per chunk. Each tile is fetched once, gzip-cached on disk, and reused.
 * Large multipolygons (lakes, forests) are fetched once by relation id and cached separately.
 *
 * Data (c) OpenStreetMap contributors, ODbL 1.0 — https://www.openstreetmap.org/copyright
 */
public final class OsmTileService {
	public static final int Z = 15;
	/** Relations whose bounding box exceeds this (degrees) are skipped unless they are water. */
	private static final double MAX_REL_SPAN = 1.0, MAX_WATER_REL_SPAN = 6.0;

	private final OmniConfig config;
	private final HttpFetcher http;
	private final DiskCache disk;
	private final FutureLru<Tile> ram;
	private final Map<Long, CompletableFuture<List<Feature>>> relations = new ConcurrentHashMap<>();

	public OsmTileService(OmniConfig config, HttpFetcher http, DiskCache disk) {
		this.config = config;
		this.http = http;
		this.disk = disk;
		this.ram = new FutureLru<>(config.ramOsmTiles);
	}

	public int ramTiles() {
		return ram.size();
	}

	public void clearRam() {
		ram.clear();
		relations.clear();
	}

	public CompletableFuture<Tile> tile(int x, int y) {
		return ram.get(WebMercator.key(Z, x, y), this::load).whenComplete((t, e) -> OmniStats.ramOsmTiles.set(ram.size()));
	}

	public boolean isCached(int x, int y) {
		return disk.has(key(x, y));
	}

	static String key(int x, int y) {
		return "osm/" + Z + "/" + x + "/" + y + ".json.gz";
	}

	public static String query(double s, double w, double n, double e) {
		String b = String.format(Locale.ROOT, "%.7f,%.7f,%.7f,%.7f", s, w, n, e);
		return "[out:json][timeout:120];("
				+ "way[\"building\"](" + b + ");"
				+ "way[\"highway\"](" + b + ");"
				+ "way[\"railway\"~\"^(rail|light_rail|subway|tram|narrow_gauge|monorail)$\"](" + b + ");"
				+ "way[\"waterway\"~\"^(river|stream|canal|ditch|drain|riverbank)$\"](" + b + ");"
				+ "way[\"natural\"~\"^(water|wood|scrub|heath|grassland|wetland|sand|beach|bare_rock|glacier|scree)$\"](" + b + ");"
				+ "way[\"landuse\"~\"^(forest|grass|meadow|farmland|orchard|vineyard|residential|commercial|industrial|retail|cemetery|recreation_ground|village_green|allotments|reservoir|basin|quarry)$\"](" + b + ");"
				+ "way[\"leisure\"~\"^(park|pitch|golf_course|garden|playground)$\"](" + b + ");"
				+ "way[\"aeroway\"~\"^(runway|taxiway|apron)$\"](" + b + ");"
				+ "way[\"amenity\"=\"parking\"](" + b + ");"
				+ ")->.w;("
				+ "relation[\"type\"=\"multipolygon\"][\"building\"](" + b + ");"
				+ "relation[\"type\"=\"multipolygon\"][\"natural\"~\"^(water|wood|wetland|scrub|grassland|beach|sand|bare_rock|glacier)$\"](" + b + ");"
				+ "relation[\"type\"=\"multipolygon\"][\"landuse\"~\"^(forest|reservoir|basin|grass|meadow|farmland|residential|commercial|industrial|retail)$\"](" + b + ");"
				+ "relation[\"type\"=\"multipolygon\"][\"leisure\"~\"^(park|golf_course)$\"](" + b + ");"
				+ "relation[\"type\"=\"multipolygon\"][\"water\"](" + b + ");"
				+ ")->.r;.w out geom;.r out tags bb;";
	}

	private CompletableFuture<Tile> load(long k) {
		int x = WebMercator.keyX(k), y = WebMercator.keyY(k);
		String ck = key(x, y);
		byte[] cached = disk.get(ck);
		CompletableFuture<String> json;
		if (cached != null) {
			json = CompletableFuture.supplyAsync(() -> gunzip(cached));
		} else {
			double[] bb = WebMercator.tileBounds(x, y, Z);
			json = overpass(query(bb[0], bb[1], bb[2], bb[3]), 0).thenApply(bytes -> {
				String s = new String(bytes, StandardCharsets.UTF_8);
				if (!s.trim().startsWith("{")) throw new CompletionException(new IOException("Overpass returned non-JSON (rate limited or error)"));
				Map<String, Object> root = Json.obj(Json.parse(s));
				Object remark = root == null ? null : root.get("remark");
				if (remark instanceof String r && r.contains("error")) throw new CompletionException(new IOException("Overpass: " + r));
				disk.put(ck, gzip(s));
				return s;
			});
		}
		return json.thenCompose(s -> {
			Tile t = parseTile(x, y, s);
			if (t.pendingRelations.isEmpty()) return CompletableFuture.completedFuture(t);
			List<CompletableFuture<List<Feature>>> rels = new ArrayList<>();
			for (long id : t.pendingRelations) rels.add(relation(id));
			return CompletableFuture.allOf(rels.toArray(new CompletableFuture[0])).handle((v, err) -> {
				for (CompletableFuture<List<Feature>> f : rels) {
					if (!f.isCompletedExceptionally()) t.features.addAll(f.join());
				}
				return t;
			});
		});
	}

	private CompletableFuture<List<Feature>> relation(long id) {
		return relations.computeIfAbsent(id, rid -> {
			String ck = "osmrel/" + rid + ".json.gz";
			byte[] cached = disk.get(ck);
			CompletableFuture<String> json = cached != null
					? CompletableFuture.supplyAsync(() -> gunzip(cached))
					: overpass("[out:json][timeout:180];relation(" + rid + ");out geom;", 0).thenApply(b -> {
						String s = new String(b, StandardCharsets.UTF_8);
						if (!s.trim().startsWith("{")) throw new CompletionException(new IOException("Overpass relation fetch failed"));
						disk.put(ck, gzip(s));
						return s;
					});
			return json.thenApply(OsmTileService::parseRelations);
		});
	}

	/** POSTs a query to the primary Overpass endpoint, then each mirror, until one returns valid JSON. */
	private CompletableFuture<byte[]> overpass(String q, int attempt) {
		java.util.List<String> eps = new java.util.ArrayList<>();
		eps.add(config.overpassUrl);
		eps.addAll(config.overpassMirrors);
		String url = eps.get(attempt % eps.size());
		return http.postForm(url, "data", q).thenApply(b -> {
			String head = new String(b, 0, Math.min(b.length, 64), StandardCharsets.UTF_8).trim();
			if (!head.startsWith("{")) throw new CompletionException(new IOException("non-JSON reply from " + url));
			return b;
		}).exceptionallyCompose(err -> {
			Throwable root = err;
			while (root.getCause() != null && root.getCause() != root) root = root.getCause();
			if (root instanceof HttpFetcher.OfflineException) return CompletableFuture.failedFuture(err);
			System.err.println("[ZMF Omniverse] Overpass request failed at " + url + ": " + root);
			if (attempt + 1 >= eps.size() * 2) return CompletableFuture.failedFuture(err);
			return CompletableFuture.supplyAsync(() -> null, CompletableFuture.delayedExecutor(2L + attempt * 3L, java.util.concurrent.TimeUnit.SECONDS))
					.thenCompose(x -> overpass(q, attempt + 1));
		});
	}

	static String rootCause(Throwable t) {
		while (t.getCause() != null && t.getCause() != t) t = t.getCause();
		return t.toString();
	}

	// ---------------------------------------------------------------- parsing

	public static Tile parseTile(int x, int y, String json) {
		Tile t = new Tile(Z, x, y);
		Map<String, Object> root = Json.obj(Json.parse(json));
		List<Object> els = root == null ? null : Json.arr(root.get("elements"));
		if (els == null) return t;
		for (Object o : els) {
			Map<String, Object> e = Json.obj(o);
			if (e == null) continue;
			String type = Json.str(e.get("type"), "");
			long id = (long) Json.num(e.get("id"), 0);
			Map<String, String> tags = tags(e);
			if (type.equals("way")) {
				Ring r = ring(Json.arr(e.get("geometry")));
				if (r == null || r.size() < 2) continue;
				Feature f = classify(id, tags, r.closed());
				if (f == null) continue;
				f.outer.add(r);
				t.features.add(f);
			} else if (type.equals("relation")) {
				Map<String, Object> b = Json.obj(e.get("bounds"));
				if (b == null) continue;
				double span = Math.max(Json.num(b.get("maxlat"), 0) - Json.num(b.get("minlat"), 0), Json.num(b.get("maxlon"), 0) - Json.num(b.get("minlon"), 0));
				Feature probe = classify(-id, tags, true);
				if (probe == null) continue;
				double limit = probe.kind == Kind.WATER_AREA ? MAX_WATER_REL_SPAN : MAX_REL_SPAN;
				if (span <= limit) t.pendingRelations.add(id);
			}
		}
		return t;
	}

	public static List<Feature> parseRelations(String json) {
		List<Feature> out = new ArrayList<>();
		Map<String, Object> root = Json.obj(Json.parse(json));
		List<Object> els = root == null ? null : Json.arr(root.get("elements"));
		if (els == null) return out;
		for (Object o : els) {
			Map<String, Object> e = Json.obj(o);
			if (e == null || !"relation".equals(e.get("type"))) continue;
			long id = (long) Json.num(e.get("id"), 0);
			Feature f = classify(-id, tags(e), true);
			if (f == null) continue;
			List<Ring> outerParts = new ArrayList<>(), innerParts = new ArrayList<>();
			List<Object> members = Json.arr(e.get("members"));
			if (members == null) continue;
			for (Object mo : members) {
				Map<String, Object> m = Json.obj(mo);
				if (m == null || !"way".equals(m.get("type"))) continue;
				Ring r = ring(Json.arr(m.get("geometry")));
				if (r == null || r.size() < 2) continue;
				("inner".equals(m.get("role")) ? innerParts : outerParts).add(r);
			}
			f.outer.addAll(assemble(outerParts));
			f.inner.addAll(assemble(innerParts));
			if (!f.outer.isEmpty()) out.add(f);
		}
		return out;
	}

	private static Map<String, String> tags(Map<String, Object> e) {
		Map<String, String> tags = new HashMap<>();
		Map<String, Object> t = Json.obj(e.get("tags"));
		if (t != null) t.forEach((k, v) -> tags.put(k, String.valueOf(v)));
		return tags;
	}

	private static Ring ring(List<Object> geom) {
		if (geom == null) return null;
		int n = 0;
		double[] lat = new double[geom.size()], lon = new double[geom.size()];
		for (Object p : geom) {
			Map<String, Object> m = Json.obj(p);
			if (m == null) continue; // Overpass emits null for nodes outside a clipped geometry
			lat[n] = Json.num(m.get("lat"), 0);
			lon[n] = Json.num(m.get("lon"), 0);
			n++;
		}
		if (n < geom.size()) {
			lat = java.util.Arrays.copyOf(lat, n);
			lon = java.util.Arrays.copyOf(lon, n);
		}
		return new Ring(lat, lon);
	}

	/** Joins open member ways that share end points into closed rings. */
	public static List<Ring> assemble(List<Ring> parts) {
		List<Ring> done = new ArrayList<>();
		List<Ring> open = new ArrayList<>();
		for (Ring r : parts) (r.closed() ? done : open).add(r);
		while (!open.isEmpty()) {
			List<double[]> pts = new ArrayList<>();
			Ring first = open.remove(0);
			for (int i = 0; i < first.size(); i++) pts.add(new double[] {first.lat()[i], first.lon()[i]});
			boolean progress = true;
			while (progress && !samePt(pts.get(0), pts.get(pts.size() - 1))) {
				progress = false;
				double[] end = pts.get(pts.size() - 1);
				for (int k = 0; k < open.size(); k++) {
					Ring c = open.get(k);
					int n = c.size();
					if (samePt(end, new double[] {c.lat()[0], c.lon()[0]})) {
						for (int i = 1; i < n; i++) pts.add(new double[] {c.lat()[i], c.lon()[i]});
					} else if (samePt(end, new double[] {c.lat()[n - 1], c.lon()[n - 1]})) {
						for (int i = n - 2; i >= 0; i--) pts.add(new double[] {c.lat()[i], c.lon()[i]});
					} else continue;
					open.remove(k);
					progress = true;
					break;
				}
			}
			if (!samePt(pts.get(0), pts.get(pts.size() - 1))) pts.add(pts.get(0)); // force-close broken rings
			if (pts.size() < 4) continue;
			double[] la = new double[pts.size()], lo = new double[pts.size()];
			for (int i = 0; i < pts.size(); i++) {
				la[i] = pts.get(i)[0];
				lo[i] = pts.get(i)[1];
			}
			done.add(new Ring(la, lo));
		}
		return done;
	}

	private static boolean samePt(double[] a, double[] b) {
		return Math.abs(a[0] - b[0]) < 1e-9 && Math.abs(a[1] - b[1]) < 1e-9;
	}

	/** Decides what a tagged OSM object becomes in Minecraft, or null to ignore it. */
	public static Feature classify(long id, Map<String, String> t, boolean closed) {
		String building = t.get("building");
		if (building != null && !building.equals("no")) return closed ? new Feature(id, Kind.BUILDING, t, true) : null;
		if (closed && ("water".equals(t.get("natural")) || "riverbank".equals(t.get("waterway"))
				|| "reservoir".equals(t.get("landuse")) || "basin".equals(t.get("landuse")) || (t.containsKey("water") && !"no".equals(t.get("water"))))) {
			return new Feature(id, Kind.WATER_AREA, t, true);
		}
		String hw = t.get("highway");
		if (hw != null) {
			if (hw.equals("proposed") || hw.equals("construction") || hw.equals("platform") || hw.equals("elevator") || hw.equals("bus_stop") || hw.equals("abandoned")) return null;
			if (closed && ("yes".equals(t.get("area")) || hw.equals("pedestrian") && "yes".equals(t.get("area")))) return new Feature(id, Kind.PAVED_AREA, t, true);
			return new Feature(id, Kind.ROAD, t, false);
		}
		String rail = t.get("railway");
		if (rail != null) return new Feature(id, Kind.RAIL, t, false);
		String ww = t.get("waterway");
		if (ww != null && !ww.equals("riverbank")) return new Feature(id, Kind.WATERWAY, t, false);
		String aero = t.get("aeroway");
		if ("runway".equals(aero) || "taxiway".equals(aero)) return new Feature(id, Kind.RUNWAY, t, false);
		if (closed && ("apron".equals(aero) || "parking".equals(t.get("amenity")))) return new Feature(id, Kind.PAVED_AREA, t, true);
		if (closed && (t.containsKey("natural") || t.containsKey("landuse") || t.containsKey("leisure"))) return new Feature(id, Kind.LANDCOVER, t, true);
		return null;
	}

	// ---------------------------------------------------------------- gzip

	static byte[] gzip(String s) {
		try {
			ByteArrayOutputStream bo = new ByteArrayOutputStream();
			try (GZIPOutputStream g = new GZIPOutputStream(bo)) {
				g.write(s.getBytes(StandardCharsets.UTF_8));
			}
			return bo.toByteArray();
		} catch (IOException e) {
			throw new CompletionException(e);
		}
	}

	static String gunzip(byte[] b) {
		try (GZIPInputStream g = new GZIPInputStream(new ByteArrayInputStream(b))) {
			return new String(g.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new CompletionException(e);
		}
	}

	/** Small summary used by the atlas / data manager. */
	public static Map<String, Integer> summarize(Tile t) {
		Map<String, Integer> m = new LinkedHashMap<>();
		for (Feature f : t.features) m.merge(f.kind.name(), 1, Integer::sum);
		return m;
	}
}
