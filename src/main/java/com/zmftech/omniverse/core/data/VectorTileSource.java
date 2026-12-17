package com.zmftech.omniverse.core.data;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.zip.GZIPInputStream;

import com.zmftech.omniverse.core.data.OsmModel.Feature;
import com.zmftech.omniverse.core.data.OsmModel.Kind;
import com.zmftech.omniverse.core.data.OsmModel.Ring;
import com.zmftech.omniverse.core.data.OsmModel.Tile;
import com.zmftech.omniverse.core.geo.WebMercator;
import com.zmftech.omniverse.core.util.Json;

/**
 * Primary map-feature source since v0.1.1: OpenStreetMap data as pre-built Mapbox Vector Tiles
 * (OpenMapTiles schema, zoom 14) from the free OpenFreeMap CDN. One small static file per ~2.4 x 1.8 km tile,
 * no query server involved, so it does not suffer the Overpass time-outs/rate limits seen in testing.
 *
 * Attribution (required): (c) OpenMapTiles, Data (c) OpenStreetMap contributors. Served by OpenFreeMap.
 * Features are converted to the same OsmModel the planner already understands (OSM-style tags).
 */
public final class VectorTileSource {
	public static final int Z = 14;
	public static final String TILEJSON = "https://tiles.openfreemap.org/planet";
	/** Used only if the TileJSON cannot be read (version current on 2026-12-16). */
	public static final String FALLBACK_TEMPLATE = "https://tiles.openfreemap.org/planet/20261214_190122_pt/{z}/{x}/{y}.pbf";

	private final OmniConfig config;
	private final HttpFetcher http;
	private final DiskCache disk;
	private final FutureLru<Tile> ram;
	private volatile CompletableFuture<String> template;

	public VectorTileSource(OmniConfig config, HttpFetcher http, DiskCache disk) {
		this.config = config;
		this.http = http;
		this.disk = disk;
		this.ram = new FutureLru<>(config.ramOsmTiles);
	}

	public void clearRam() {
		ram.clear();
	}

	public int ramTiles() {
		return ram.size();
	}

	static String key(int x, int y) {
		return "mvt/" + Z + "/" + x + "/" + y + ".pbf";
	}

	public boolean isCached(int x, int y) {
		return disk.has(key(x, y));
	}

	private CompletableFuture<String> template() {
		CompletableFuture<String> t = template;
		if (t != null && !t.isCompletedExceptionally()) return t;
		byte[] cached = disk.get("mvt/tilejson.json");
		if (cached != null && System.currentTimeMillis() - disk.lastModified("mvt/tilejson.json") < 86_400_000L) {
			String tpl = parseTemplate(new String(cached, StandardCharsets.UTF_8));
			if (tpl != null) return template = CompletableFuture.completedFuture(tpl);
		}
		t = http.get(TILEJSON).thenApply(b -> {
			String tpl = parseTemplate(new String(b, StandardCharsets.UTF_8));
			if (tpl == null) throw new CompletionException(new IOException("TileJSON without tiles"));
			disk.put("mvt/tilejson.json", b);
			return tpl;
		}).exceptionally(e -> FALLBACK_TEMPLATE);
		template = t;
		return t;
	}

	static String parseTemplate(String json) {
		Map<String, Object> m = Json.obj(Json.parse(json));
		List<Object> tiles = m == null ? null : Json.arr(m.get("tiles"));
		return tiles == null || tiles.isEmpty() ? null : Json.str(tiles.get(0), null);
	}

	public CompletableFuture<Tile> tile(int x, int y) {
		return ram.get(WebMercator.key(Z, x, y), k -> load(x, y));
	}

	private CompletableFuture<Tile> load(int x, int y) {
		byte[] cached = disk.get(key(x, y));
		if (cached != null) return CompletableFuture.supplyAsync(() -> decodeOrThrow(x, y, cached));
		return template().thenCompose(tpl -> http.get(tpl.replace("{z}", "" + Z).replace("{x}", "" + x).replace("{y}", "" + y)))
				.thenApply(b -> {
					Tile t = decodeOrThrow(x, y, b);
					disk.put(key(x, y), b);
					return t;
				});
	}

	private static Tile decodeOrThrow(int x, int y, byte[] b) {
		try {
			return decode(Z, x, y, b);
		} catch (IOException | RuntimeException e) {
			throw new CompletionException(new IOException("bad vector tile " + x + "/" + y + ": " + e.getMessage()));
		}
	}

	// ================================================================ MVT decoding

	static final class Pbf {
		final byte[] b;
		int p;
		final int end;

		Pbf(byte[] b, int p, int end) {
			this.b = b;
			this.p = p;
			this.end = end;
		}

		boolean more() {
			return p < end;
		}

		long varint() throws IOException {
			long r = 0;
			int s = 0;
			while (true) {
				if (p >= end) throw new IOException("truncated varint");
				int c = b[p++] & 0xff;
				r |= (long) (c & 0x7f) << s;
				if (c < 0x80) return r;
				s += 7;
			}
		}

		Pbf sub() throws IOException {
			int len = (int) varint();
			Pbf s = new Pbf(b, p, p + len);
			p += len;
			return s;
		}

		void skip(int wire) throws IOException {
			switch (wire) {
				case 0 -> varint();
				case 1 -> p += 8;
				case 2 -> p += (int) varint();
				case 5 -> p += 4;
				default -> throw new IOException("wire type " + wire);
			}
		}
	}

	static int zig(long n) {
		return (int) ((n >>> 1) ^ -(n & 1));
	}

	public static Tile decode(int z, int tx, int ty, byte[] data) throws IOException {
		if (data.length > 2 && (data[0] & 0xff) == 0x1f && (data[1] & 0xff) == 0x8b) {
			try (GZIPInputStream g = new GZIPInputStream(new ByteArrayInputStream(data))) {
				data = g.readAllBytes();
			}
		}
		Tile tile = new Tile(z, tx, ty);
		Pbf pb = new Pbf(data, 0, data.length);
		int layerIndex = 0;
		while (pb.more()) {
			long tag = pb.varint();
			if ((tag >>> 3) == 3 && (tag & 7) == 2) decodeLayer(pb.sub(), tile, layerIndex++);
			else pb.skip((int) (tag & 7));
		}
		com.zmftech.omniverse.core.plan.ArchitectureDNA.enrich(tile);
		return tile;
	}

	private static void decodeLayer(Pbf pb, Tile tile, int layerIndex) throws IOException {
		String name = "";
		int extent = 4096;
		List<String> keys = new ArrayList<>();
		List<Object> values = new ArrayList<>();
		List<Pbf> features = new ArrayList<>();
		while (pb.more()) {
			long tag = pb.varint();
			int f = (int) (tag >>> 3), w = (int) (tag & 7);
			if (f == 1 && w == 2) {
				Pbf s = pb.sub();
				name = new String(s.b, s.p, s.end - s.p, StandardCharsets.UTF_8);
			} else if (f == 2 && w == 2) features.add(pb.sub());
			else if (f == 3 && w == 2) {
				Pbf s = pb.sub();
				keys.add(new String(s.b, s.p, s.end - s.p, StandardCharsets.UTF_8));
			} else if (f == 4 && w == 2) values.add(value(pb.sub()));
			else if (f == 5 && w == 0) extent = (int) pb.varint();
			else pb.skip(w);
		}
		int fi = 0;
		for (Pbf fp : features) {
			Map<String, Object> props = new HashMap<>();
			int type = 0;
			int[] geom = new int[0];
			while (fp.more()) {
				long tag = fp.varint();
				int f = (int) (tag >>> 3), w = (int) (tag & 7);
				if (f == 2 && w == 2) {
					Pbf s = fp.sub();
					while (s.more()) {
						int k = (int) s.varint(), v = (int) s.varint();
						if (k < keys.size() && v < values.size()) props.put(keys.get(k), values.get(v));
					}
				} else if (f == 3 && w == 0) type = (int) fp.varint();
				else if (f == 4 && w == 2) {
					Pbf s = fp.sub();
					List<Integer> l = new ArrayList<>();
					while (s.more()) l.add((int) s.varint());
					geom = l.stream().mapToInt(Integer::intValue).toArray();
				} else fp.skip(w);
			}
			long id = -(((long) tile.x * 1_000_003L + tile.y) * 64 + layerIndex) * 1_000_000L - fi;
			fi++;
			toFeatures(tile, name, props, type, rings(geom), extent, id);
		}
	}

	private static Object value(Pbf s) throws IOException {
		Object v = null;
		while (s.more()) {
			long tag = s.varint();
			int f = (int) (tag >>> 3), w = (int) (tag & 7);
			switch (f) {
				case 1 -> {
					Pbf t = s.sub();
					v = new String(t.b, t.p, t.end - t.p, StandardCharsets.UTF_8);
				}
				case 2 -> {
					int bits = (s.b[s.p] & 0xff) | (s.b[s.p + 1] & 0xff) << 8 | (s.b[s.p + 2] & 0xff) << 16 | (s.b[s.p + 3] & 0xff) << 24;
					s.p += 4;
					v = (double) Float.intBitsToFloat(bits);
				}
				case 3 -> {
					long bits = 0;
					for (int i = 7; i >= 0; i--) bits = (bits << 8) | (s.b[s.p + i] & 0xff);
					s.p += 8;
					v = Double.longBitsToDouble(bits);
				}
				case 4, 5 -> v = (double) s.varint();
				case 6 -> v = (double) zig(s.varint());
				case 7 -> v = s.varint() != 0;
				default -> s.skip(w);
			}
		}
		return v;
	}

	/** Decodes geometry commands into rings/lines of tile-local integer coordinates. */
	static List<int[]> rings(int[] g) {
		List<int[]> out = new ArrayList<>();
		int x = 0, y = 0, i = 0;
		List<Integer> cur = null;
		while (i < g.length) {
			int cmd = g[i] & 7, count = g[i] >>> 3;
			i++;
			if (cmd == 1 || cmd == 2) {
				for (int k = 0; k < count && i + 1 < g.length; k++) {
					x += zig(g[i++]);
					y += zig(g[i++]);
					if (cmd == 1) {
						if (cur != null && cur.size() >= 2) out.add(cur.stream().mapToInt(Integer::intValue).toArray());
						cur = new ArrayList<>();
					}
					if (cur == null) cur = new ArrayList<>();
					cur.add(x);
					cur.add(y);
				}
			} else if (cmd == 7 && cur != null && cur.size() >= 2) {
				cur.add(cur.get(0));
				cur.add(cur.get(1));
			}
		}
		if (cur != null && cur.size() >= 2) out.add(cur.stream().mapToInt(Integer::intValue).toArray());
		return out;
	}

	static double signedArea(int[] r) {
		double a = 0;
		for (int i = 0; i + 3 < r.length; i += 2) a += (double) r[i] * r[i + 3] - (double) r[i + 2] * r[i + 1];
		return a / 2;
	}

	private static Ring toRing(int[] r, Tile t, int extent) {
		int n = r.length / 2;
		double[] lat = new double[n], lon = new double[n];
		double scale = 1.0 / extent;
		for (int i = 0; i < n; i++) {
			double fx = t.x + r[i * 2] * scale, fy = t.y + r[i * 2 + 1] * scale;
			lon[i] = fx / (1 << t.z) * 360.0 - 180.0;
			lat[i] = Math.toDegrees(Math.atan(Math.sinh(Math.PI * (1 - 2 * fy / (1 << t.z)))));
		}
		return new Ring(lat, lon);
	}

	private static String s(Map<String, Object> p, String k) {
		Object v = p.get(k);
		if (v instanceof Double d) return d == Math.rint(d) ? String.valueOf(d.longValue()) : String.valueOf(d);
		return v == null ? null : String.valueOf(v);
	}

	/** Maps an OpenMapTiles feature to OSM-style tags understood by OsmTileService.classify. */
	static Map<String, String> tags(String layer, Map<String, Object> p) {
		Map<String, String> t = new HashMap<>();
		String cls = s(p, "class");
		switch (layer) {
			case "building" -> {
				t.put("building", "yes");
				if (s(p, "render_height") != null) t.put("height", s(p, "render_height"));
				if (s(p, "render_min_height") != null) t.put("min_height", s(p, "render_min_height"));
				if (s(p, "colour") != null) t.put("building:colour", s(p, "colour"));
				t.put("source:height", "openmaptiles render_height (OSM height/levels or default)");
			}
			case "transportation" -> {
				if (cls == null) return null;
				String brunnel = s(p, "brunnel");
				if ("bridge".equals(brunnel)) t.put("bridge", "yes");
				if ("tunnel".equals(brunnel)) t.put("tunnel", "yes");
				switch (cls) {
					case "rail", "transit" -> t.put("railway", "rail");
					case "minor" -> t.put("highway", "residential");
					case "path" -> t.put("highway", "footway");
					case "pier", "bridge", "ferry", "busway", "bus_guideway", "raceway", "courtyard" -> {
						return null;
					}
					default -> t.put("highway", cls);
				}
				if (s(p, "ramp") != null && "1".equals(s(p, "ramp"))) t.put("highway", t.getOrDefault("highway", "service"));
				if (s(p, "surface") != null && "unpaved".equals(s(p, "surface"))) t.put("surface", "unpaved");
			}
			case "water" -> {
				if ("tunnel".equals(s(p, "brunnel"))) return null;
				t.put("natural", "water");
				if ("ocean".equals(cls)) {
					t.put("water", "ocean");
					t.put("ele", "0");
				} else if (cls != null) t.put("water", cls);
			}
			case "waterway" -> {
				if (cls == null || "tunnel".equals(s(p, "brunnel"))) return null;
				t.put("waterway", cls);
			}
			case "landcover" -> {
				switch (cls == null ? "" : cls) {
					case "wood" -> t.put("natural", "wood");
					case "grass" -> t.put("landuse", "grass");
					case "farmland" -> t.put("landuse", "farmland");
					case "sand" -> t.put("natural", "sand");
					case "ice" -> t.put("natural", "glacier");
					case "wetland" -> t.put("natural", "wetland");
					case "rock" -> t.put("natural", "bare_rock");
					default -> {
						return null;
					}
				}
			}
			case "landuse" -> {
				if (cls == null) return null;
				switch (cls) {
					case "residential", "commercial", "industrial", "retail", "cemetery", "quarry" -> t.put("landuse", cls);
					case "stadium", "pitch", "playground", "garden" -> t.put("leisure", cls.equals("stadium") ? "pitch" : cls);
					default -> {
						return null;
					}
				}
			}
			case "park" -> t.put("leisure", "park");
			case "aeroway" -> {
				if (cls == null) return null;
				t.put("aeroway", cls);
			}
			default -> {
				return null;
			}
		}
		return t;
	}

	private static void toFeatures(Tile tile, String layer, Map<String, Object> props, int type, List<int[]> rings, int extent, long id) {
		if (layer.equals("poi") && type == 1) {
			for (int[] r : rings) {
				if (r.length < 2) continue;
				Ring g = toRing(new int[] {r[0], r[1]}, tile, extent);
				String nm = s(props, "name:latin") != null ? s(props, "name:latin") : s(props, "name");
				tile.pois.add(new OsmModel.Poi(g.lat()[0], g.lon()[0], String.valueOf(s(props, "class")), String.valueOf(s(props, "subclass")), nm == null ? "" : nm));
			}
			return;
		}
		Map<String, String> tags = tags(layer, props);
		if (tags == null || rings.isEmpty()) return;
		if (type == 3) {
			// Polygon(s): an exterior ring (positive area in tile coordinates) starts a new polygon.
			Feature cur = null;
			int k = 0;
			for (int[] r : rings) {
				if (r.length < 8) continue;
				boolean outer = signedArea(r) > 0;
				if (outer || cur == null) {
					// copy: OpenMapTiles groups many buildings into one multipolygon; each part needs its own tags
					cur = OsmTileService.classify(id - (k++) * 7919L, new java.util.HashMap<>(tags), true);
					if (cur == null) return;
					tile.features.add(cur);
					cur.outer.add(toRing(r, tile, extent));
				} else cur.inner.add(toRing(r, tile, extent));
			}
		} else if (type == 2) {
			int k = 0;
			for (int[] r : rings) {
				Feature f = OsmTileService.classify(id - (k++) * 7919L, new java.util.HashMap<>(tags), false);
				if (f == null || f.kind == Kind.BUILDING) continue;
				f.outer.add(toRing(r, tile, extent));
				tile.features.add(f);
			}
		}
	}
}
