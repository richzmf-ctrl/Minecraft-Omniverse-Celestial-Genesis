package com.zmftech.omniverse.core.data;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import javax.imageio.ImageIO;

import com.zmftech.omniverse.core.geo.WebMercator;

/**
 * Real-world elevation + bathymetry from the AWS Open Data "Terrain Tiles" set (Terrarium PNG
 * encoding: metres = R*256 + G + B/256 - 32768). The set merges USGS 3DEP (US), SRTM, GMTED2010,
 * ETOPO1 bathymetry, EU-DEM, ArcticDEM and others; see docs/DATASET_MANIFEST.md.
 *
 * Tiles are downloaded only for the area a chunk actually needs, cached on disk, kept in a bounded
 * RAM LRU, and sampled with bilinear interpolation. Values are interpolated, not 1 m surveys.
 */
public final class TerrariumElevation {
	public static final int TILE = 256;

	private final OmniConfig config;
	private final HttpFetcher http;
	private final DiskCache disk;
	private final FutureLru<float[]> ram;

	public TerrariumElevation(OmniConfig config, HttpFetcher http, DiskCache disk) {
		this.config = config;
		this.http = http;
		this.disk = disk;
		this.ram = new FutureLru<>(config.ramElevationTiles);
	}

	public int zoom() {
		return config.elevationZoom;
	}

	public int ramTiles() {
		return ram.size();
	}

	public void clearRam() {
		ram.clear();
	}

	/** Metres per pixel at a latitude for the configured zoom. */
	public double metersPerPixel(double lat) {
		return 156543.03392 * Math.cos(Math.toRadians(lat)) / (1 << zoom());
	}

	static String cacheKey(int z, int x, int y) {
		return "terrarium/" + z + "/" + x + "/" + y + ".png";
	}

	private CompletableFuture<float[]> load(long key) {
		int z = WebMercator.keyZ(key), x = WebMercator.keyX(key), y = WebMercator.keyY(key);
		String ck = cacheKey(z, x, y);
		byte[] cached = disk.get(ck);
		if (cached != null) {
			return CompletableFuture.supplyAsync(() -> decodeOrThrow(cached));
		}
		String url = config.elevationUrl.replace("{z}", "" + z).replace("{x}", "" + x).replace("{y}", "" + y);
		return http.get(url).thenApply(bytes -> {
			float[] d = decodeOrThrow(bytes);
			disk.put(ck, bytes);
			return d;
		});
	}

	private static float[] decodeOrThrow(byte[] png) {
		try {
			return decode(png);
		} catch (IOException e) {
			throw new CompletionException(e);
		}
	}

	/** Decodes a Terrarium PNG into a 256x256 row-major array of metres. */
	public static float[] decode(byte[] png) throws IOException {
		BufferedImage img = ImageIO.read(new ByteArrayInputStream(png));
		if (img == null) throw new IOException("not a PNG");
		int w = img.getWidth(), h = img.getHeight();
		if (w != TILE || h != TILE) throw new IOException("unexpected tile size " + w + "x" + h);
		int[] argb = img.getRGB(0, 0, w, h, null, 0, w);
		float[] out = new float[w * h];
		for (int i = 0; i < out.length; i++) {
			int p = argb[i];
			int r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255;
			out[i] = (float) (r * 256.0 + g + b / 256.0 - 32768.0);
		}
		return out;
	}

	public CompletableFuture<float[]> tile(int x, int y) {
		int z = zoom();
		return ram.get(WebMercator.key(z, x, y), this::load);
	}

	/** Tile keys covering a lat/lon box (plus one pixel of margin for bilinear sampling). */
	public Set<Long> tilesFor(double south, double west, double north, double east) {
		int z = zoom();
		Set<Long> keys = new HashSet<>();
		int n = 1 << z;
		double px0 = WebMercator.pixelX(west, z, TILE) - 1, px1 = WebMercator.pixelX(east, z, TILE) + 1;
		double py0 = WebMercator.pixelY(north, z, TILE) - 1, py1 = WebMercator.pixelY(south, z, TILE) + 1;
		int tx0 = (int) Math.floor(px0 / TILE), tx1 = (int) Math.floor(px1 / TILE);
		int ty0 = Math.max(0, (int) Math.floor(py0 / TILE)), ty1 = Math.min(n - 1, (int) Math.floor(py1 / TILE));
		if (tx1 - tx0 > 64 || ty1 - ty0 > 64) throw new IllegalArgumentException("area too large for one request");
		for (int tx = tx0; tx <= tx1; tx++) {
			for (int ty = ty0; ty <= ty1; ty++) keys.add(WebMercator.key(z, Math.floorMod(tx, n), ty));
		}
		return keys;
	}

	/** Loads (from RAM, disk or network) all tiles and returns a sampler pinned to them. */
	public CompletableFuture<Sampler> sampler(Set<Long> keys) {
		java.util.Map<Long, CompletableFuture<float[]>> fs = new java.util.HashMap<>();
		for (long k : keys) fs.put(k, ram.get(k, this::load));
		return CompletableFuture.allOf(fs.values().toArray(new CompletableFuture[0])).thenApply(v -> {
			java.util.Map<Long, float[]> m = new java.util.HashMap<>();
			fs.forEach((k, f) -> m.put(k, f.join()));
			OmniStats.ramElevationTiles.set(ram.size());
			return new Sampler(zoom(), m);
		});
	}

	/** Sampler over tiles currently in RAM (never downloads). */
	public Sampler ramSampler() {
		return new Sampler(zoom(), null);
	}

	/** Bilinear elevation sampler pinned to a set of tiles so RAM eviction cannot remove them mid-plan. */
	public final class Sampler {
		private final int z;
		private final java.util.Map<Long, float[]> pinned;

		Sampler(int z, java.util.Map<Long, float[]> pinned) {
			this.z = z;
			this.pinned = pinned;
		}

		private float pixel(int gx, int gy) {
			int n = 1 << z;
			gy = Math.max(0, Math.min(n * TILE - 1, gy));
			gx = Math.floorMod(gx, n * TILE);
			long key = WebMercator.key(z, gx / TILE, gy / TILE);
			float[] t = pinned != null ? pinned.get(key) : null;
			if (t == null) t = ram.peek(key);
			if (t == null) return Float.NaN;
			return t[(gy % TILE) * TILE + (gx % TILE)];
		}

		/** Bilinear elevation in metres, or NaN when a needed tile is not available. */
		public double sample(double lat, double lon) {
			double px = WebMercator.pixelX(lon, z, TILE) - 0.5;
			double py = WebMercator.pixelY(lat, z, TILE) - 0.5;
			int x0 = (int) Math.floor(px), y0 = (int) Math.floor(py);
			double fx = px - x0, fy = py - y0;
			float a = pixel(x0, y0), b = pixel(x0 + 1, y0), c = pixel(x0, y0 + 1), d = pixel(x0 + 1, y0 + 1);
			if (Float.isNaN(a) || Float.isNaN(b) || Float.isNaN(c) || Float.isNaN(d)) return Double.NaN;
			return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy;
		}
	}

	/** For tests / offline packs: install a decoded tile directly. */
	public void install(int x, int y, float[] data) {
		ram.get(WebMercator.key(zoom(), x, y), k -> CompletableFuture.completedFuture(data)).join();
	}
}
