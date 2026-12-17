package com.zmftech.omniverse.mc;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.zmftech.omniverse.core.data.DiskCache;
import com.zmftech.omniverse.core.data.HttpFetcher;
import com.zmftech.omniverse.core.data.OmniConfig;
import com.zmftech.omniverse.core.data.OsmTileService;
import com.zmftech.omniverse.core.data.TerrariumElevation;
import com.zmftech.omniverse.core.geo.GeoProjection;
import com.zmftech.omniverse.core.plan.ChunkPlanner;
import com.zmftech.omniverse.core.plan.Governor;

/** Process-wide services shared by the chunk generator, travel and the GUIs. */
public final class Omniverse {
	public static final String MOD_ID = "zmf_omniverse";
	public static final String VERSION = "0.1.2";

	private static OmniConfig config;
	private static Path configFile;
	private static HttpFetcher http;
	private static DiskCache disk;
	private static TerrariumElevation elevation;
	private static OsmTileService osm;
	private static com.zmftech.omniverse.core.data.VectorTileSource vectors;
	private static Governor governor;
	private static final Map<String, ChunkPlanner> planners = new ConcurrentHashMap<>();

	private Omniverse() {
	}

	public static synchronized void init(Path configDir, Path gameDir) {
		if (config != null) return;
		configFile = configDir.resolve("zmf_omniverse.json");
		config = OmniConfig.load(configFile);
		http = new HttpFetcher(config);
		disk = new DiskCache(gameDir.resolve("zmf_omniverse_cache"), config.diskCapBytes());
		elevation = new TerrariumElevation(config, http, disk);
		osm = new OsmTileService(config, http, disk);
		vectors = new com.zmftech.omniverse.core.data.VectorTileSource(config, http, disk);
		governor = new Governor(http);
	}

	public static OmniConfig config() {
		return config;
	}

	public static void saveConfig() {
		try {
			config.save(configFile);
			disk.setCap(config.diskCapBytes());
		} catch (Exception e) {
			com.zmftech.omniverse.core.data.OmniStats.lastError = "config save failed: " + e.getMessage();
		}
	}

	public static HttpFetcher http() {
		return http;
	}

	public static DiskCache disk() {
		return disk;
	}

	public static TerrariumElevation elevation() {
		return elevation;
	}

	public static OsmTileService osm() {
		return osm;
	}

	public static com.zmftech.omniverse.core.data.VectorTileSource vectors() {
		return vectors;
	}

	public static Path configFile() {
		return configFile;
	}

	public static Governor governor() {
		return governor;
	}

	/** One planner per projection origin (one per Omniverse world type). */
	public static ChunkPlanner planner(double originLat, double originLon) {
		String key = originLat + "," + originLon;
		return planners.computeIfAbsent(key, k -> {
			ChunkPlanner p = new ChunkPlanner(new GeoProjection(originLat, originLon), config, elevation, osm, governor);
			p.setVectorSource(vectors);
			return p;
		});
	}

	public static Iterable<ChunkPlanner> planners() {
		return planners.values();
	}

	/** Frees RAM caches (not the disk cache, never the world save) when a world closes. */
	public static void releaseRam() {
		for (ChunkPlanner p : planners.values()) p.shutdown();
		planners.clear();
		elevation.clearRam();
		osm.clearRam();
		vectors.clearRam();
	}
}
