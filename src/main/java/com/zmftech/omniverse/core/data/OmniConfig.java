package com.zmftech.omniverse.core.data;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import com.zmftech.omniverse.core.util.Json;

/** config/zmf_omniverse.json — every limit the Geographic Data Manager exposes. */
public final class OmniConfig {
	public enum DataMode {
		/** Only use data already in the local cache / imported packs. Never touches the network. */
		OFFLINE,
		/** Fetch only the tiles needed for chunks the game asks for (default). */
		ON_DEMAND,
		/** Like ON_DEMAND but with a small disk cache that is aggressively evicted. */
		LOW_STORAGE
	}

	public enum FallbackMode {
		/** Never invent terrain: chunk generation waits until real data is available. */
		PAUSE,
		/** After {@code fallbackTimeoutSeconds} of failures, generate a clearly-flagged approximate chunk. */
		APPROXIMATE_AFTER_TIMEOUT
	}

	public enum FeatureSource {
		/** OpenStreetMap as pre-built vector tiles from the OpenFreeMap CDN (default; fast, no query server). */
		OPENFREEMAP,
		/** Live OpenStreetMap queries through Overpass (fallback; can time out). */
		OVERPASS
	}

	public enum TravelRealism {
		/** Everything takes real-world time: walking 1.4 m/s, real car speeds, real flight durations. */
		REAL_TIME_1_TO_1,
		/** Minecraft walking speed, real vehicle speeds, flights x60 faster. */
		BALANCED,
		/** Flights take 20 seconds. */
		FAST
	}

	public DataMode dataMode = DataMode.ON_DEMAND;
	public FeatureSource featureSource = FeatureSource.OPENFREEMAP;
	public TravelRealism travelRealism = TravelRealism.BALANCED;
	/** Multiplier applied to real flight time in REAL_TIME_1_TO_1 mode (1 = exactly real). Player can speed up in flight. */
	public boolean realSkyTime = false;

	public enum PopulationMode { MANUAL, SPARSE, NORMAL, DENSE }

	public PopulationMode populationMode = PopulationMode.NORMAL;
	public int maxActiveHumans = 16;
	public int talkRange = 12;
	public String aiEndpoint = "http://127.0.0.1:8080/v1/chat/completions";
	public String aiModel = "local";
	public int aiMaxTokens = 120;
	public FallbackMode fallbackMode = FallbackMode.APPROXIMATE_AFTER_TIMEOUT;
	public int fallbackTimeoutSeconds = 120;

	public String elevationUrl = "https://s3.amazonaws.com/elevation-tiles-prod/terrarium/{z}/{x}/{y}.png";
	public int elevationZoom = 13;
	public String overpassUrl = "https://overpass-api.de/api/interpreter";
	/** Tried in order after the primary endpoint fails (public Overpass instances). */
	public java.util.List<String> overpassMirrors = new java.util.ArrayList<>(java.util.List.of(
			"https://overpass.kumi.systems/api/interpreter",
			"https://maps.mail.ru/osm/tools/overpass/api/interpreter",
			"https://overpass.private.coffee/api/interpreter"));
	public String nominatimUrl = "https://nominatim.openstreetmap.org/search";
	public String userAgent = "ZMF-Omniverse-Celestial-Genesis/0.1.2 (Minecraft Fabric mod; local player)";

	// ---- V0.1.2 ----
	public enum GrowthMode { REAL_TIME, MINECRAFT, ACCELERATED, CELESTIAL }

	public enum StoragePreset {
		MINIMAL(128), ULTRA_LOW(256), LOW(512), BALANCED(1024), EXTENDED(2048), CUSTOM(-1);

		public final int mb;

		StoragePreset(int mb) {
			this.mb = mb;
		}
	}

	public enum TtsEngine { WINDOWS_BUILTIN, PIPER_HTTP, OFF }

	public enum SttEngine { WINDOWS_BUILTIN, WHISPER_SERVER, OFF }

	public enum PerformanceProfile { BALANCED, GRAPHICS, AI_INTELLIGENCE, POPULATION, WORLD_GENERATION, MAX_LOW_END }

	public boolean interiors = true;
	public GrowthMode growthMode = GrowthMode.MINECRAFT;
	public double growthMultiplier = 10;
	public StoragePreset storagePreset = StoragePreset.EXTENDED;
	public TtsEngine ttsEngine = TtsEngine.WINDOWS_BUILTIN;
	public String piperUrl = "http://127.0.0.1:5000/";
	public SttEngine sttEngine = SttEngine.WINDOWS_BUILTIN;
	public String whisperUrl = "http://127.0.0.1:8081/inference";
	public boolean subtitles = true;
	public boolean moonAffectsSpells = true;
	public PerformanceProfile performanceProfile = PerformanceProfile.BALANCED;
	public boolean autoAdapt = true;

	public void applyStoragePreset(StoragePreset p) {
		storagePreset = p;
		if (p.mb > 0) {
			diskCacheMB = p.mb;
			lowStorageDiskCacheMB = Math.min(p.mb, lowStorageDiskCacheMB);
		}
	}

	public boolean buildings = true;
	public boolean roads = true;
	public boolean water = true;
	public boolean vegetation = true;
	public double treeDensity = 1.0;
	public int crustDepth = 64;

	public int ramElevationTiles = 48;
	public int ramOsmTiles = 32;
	public int diskCacheMB = 2048;
	public int lowStorageDiskCacheMB = 192;
	public int maxSessionDownloadMB = 4096;
	public int maxConcurrentRequests = 2;
	public int maxDownloadKBps = 0; // 0 = unlimited
	public int regionalPrefetchRadiusTiles = 2;

	public boolean showOpeningCinematic = true;
	public String graphicsPreset = "LOW";

	public long diskCapBytes() {
		return (long) (dataMode == DataMode.LOW_STORAGE ? lowStorageDiskCacheMB : diskCacheMB) * 1024L * 1024L;
	}

	public static OmniConfig load(Path file) {
		OmniConfig c = new OmniConfig();
		try {
			if (Files.exists(file)) {
				Map<String, Object> m = Json.obj(Json.parse(Files.readString(file, StandardCharsets.UTF_8)));
				if (m != null) c.apply(m);
			}
			c.save(file);
		} catch (Exception e) {
			System.err.println("[ZMF Omniverse] Could not read config " + file + ": " + e + " (using defaults)");
		}
		return c;
	}

	void apply(Map<String, Object> m) {
		dataMode = enumOr(DataMode.class, m.get("dataMode"), dataMode);
		featureSource = enumOr(FeatureSource.class, m.get("featureSource"), featureSource);
		travelRealism = enumOr(TravelRealism.class, m.get("travelRealism"), travelRealism);
		realSkyTime = Json.bool(m.get("realSkyTime"), realSkyTime);
		populationMode = enumOr(PopulationMode.class, m.get("populationMode"), populationMode);
		maxActiveHumans = Math.max(0, Math.min(64, (int) Json.num(m.get("maxActiveHumans"), maxActiveHumans)));
		talkRange = Math.max(3, Math.min(48, (int) Json.num(m.get("talkRange"), talkRange)));
		aiEndpoint = Json.str(m.get("aiEndpoint"), aiEndpoint);
		aiModel = Json.str(m.get("aiModel"), aiModel);
		aiMaxTokens = Math.max(16, Math.min(512, (int) Json.num(m.get("aiMaxTokens"), aiMaxTokens)));
		fallbackMode = enumOr(FallbackMode.class, m.get("fallbackMode"), fallbackMode);
		fallbackTimeoutSeconds = (int) Json.num(m.get("fallbackTimeoutSeconds"), fallbackTimeoutSeconds);
		elevationUrl = Json.str(m.get("elevationUrl"), elevationUrl);
		elevationZoom = Math.max(8, Math.min(15, (int) Json.num(m.get("elevationZoom"), elevationZoom)));
		overpassUrl = Json.str(m.get("overpassUrl"), overpassUrl);
		java.util.List<Object> mirrors = Json.arr(m.get("overpassMirrors"));
		if (mirrors != null) {
			overpassMirrors = new java.util.ArrayList<>();
			for (Object o : mirrors) if (o instanceof String str) overpassMirrors.add(str);
		}
		nominatimUrl = Json.str(m.get("nominatimUrl"), nominatimUrl);
		userAgent = Json.str(m.get("userAgent"), userAgent);
		buildings = Json.bool(m.get("buildings"), buildings);
		roads = Json.bool(m.get("roads"), roads);
		water = Json.bool(m.get("water"), water);
		vegetation = Json.bool(m.get("vegetation"), vegetation);
		treeDensity = Math.max(0, Math.min(4, Json.num(m.get("treeDensity"), treeDensity)));
		crustDepth = Math.max(32, Math.min(256, (int) Json.num(m.get("crustDepth"), crustDepth)));
		ramElevationTiles = Math.max(4, (int) Json.num(m.get("ramElevationTiles"), ramElevationTiles));
		ramOsmTiles = Math.max(4, (int) Json.num(m.get("ramOsmTiles"), ramOsmTiles));
		diskCacheMB = Math.max(16, (int) Json.num(m.get("diskCacheMB"), diskCacheMB));
		lowStorageDiskCacheMB = Math.max(16, (int) Json.num(m.get("lowStorageDiskCacheMB"), lowStorageDiskCacheMB));
		maxSessionDownloadMB = Math.max(1, (int) Json.num(m.get("maxSessionDownloadMB"), maxSessionDownloadMB));
		maxConcurrentRequests = Math.max(1, Math.min(8, (int) Json.num(m.get("maxConcurrentRequests"), maxConcurrentRequests)));
		maxDownloadKBps = Math.max(0, (int) Json.num(m.get("maxDownloadKBps"), maxDownloadKBps));
		regionalPrefetchRadiusTiles = Math.max(0, Math.min(8, (int) Json.num(m.get("regionalPrefetchRadiusTiles"), regionalPrefetchRadiusTiles)));
		showOpeningCinematic = Json.bool(m.get("showOpeningCinematic"), showOpeningCinematic);
		graphicsPreset = Json.str(m.get("graphicsPreset"), graphicsPreset);
		interiors = Json.bool(m.get("interiors"), interiors);
		growthMode = enumOr(GrowthMode.class, m.get("growthMode"), growthMode);
		growthMultiplier = Math.max(1, Math.min(10000, Json.num(m.get("growthMultiplier"), growthMultiplier)));
		storagePreset = enumOr(StoragePreset.class, m.get("storagePreset"), storagePreset);
		ttsEngine = enumOr(TtsEngine.class, m.get("ttsEngine"), ttsEngine);
		piperUrl = Json.str(m.get("piperUrl"), piperUrl);
		sttEngine = enumOr(SttEngine.class, m.get("sttEngine"), sttEngine);
		whisperUrl = Json.str(m.get("whisperUrl"), whisperUrl);
		subtitles = Json.bool(m.get("subtitles"), subtitles);
		moonAffectsSpells = Json.bool(m.get("moonAffectsSpells"), moonAffectsSpells);
		performanceProfile = enumOr(PerformanceProfile.class, m.get("performanceProfile"), performanceProfile);
		autoAdapt = Json.bool(m.get("autoAdapt"), autoAdapt);
	}

	public Map<String, Object> toMap() {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("dataMode", dataMode.name());
		m.put("featureSource", featureSource.name());
		m.put("travelRealism", travelRealism.name());
		m.put("realSkyTime", realSkyTime);
		m.put("populationMode", populationMode.name());
		m.put("maxActiveHumans", maxActiveHumans);
		m.put("talkRange", talkRange);
		m.put("aiEndpoint", aiEndpoint);
		m.put("aiModel", aiModel);
		m.put("aiMaxTokens", aiMaxTokens);
		m.put("fallbackMode", fallbackMode.name());
		m.put("fallbackTimeoutSeconds", fallbackTimeoutSeconds);
		m.put("elevationUrl", elevationUrl);
		m.put("elevationZoom", elevationZoom);
		m.put("overpassUrl", overpassUrl);
		m.put("overpassMirrors", new java.util.ArrayList<Object>(overpassMirrors));
		m.put("nominatimUrl", nominatimUrl);
		m.put("userAgent", userAgent);
		m.put("buildings", buildings);
		m.put("roads", roads);
		m.put("water", water);
		m.put("vegetation", vegetation);
		m.put("treeDensity", treeDensity);
		m.put("crustDepth", crustDepth);
		m.put("ramElevationTiles", ramElevationTiles);
		m.put("ramOsmTiles", ramOsmTiles);
		m.put("diskCacheMB", diskCacheMB);
		m.put("lowStorageDiskCacheMB", lowStorageDiskCacheMB);
		m.put("maxSessionDownloadMB", maxSessionDownloadMB);
		m.put("maxConcurrentRequests", maxConcurrentRequests);
		m.put("maxDownloadKBps", maxDownloadKBps);
		m.put("regionalPrefetchRadiusTiles", regionalPrefetchRadiusTiles);
		m.put("showOpeningCinematic", showOpeningCinematic);
		m.put("graphicsPreset", graphicsPreset);
		m.put("interiors", interiors);
		m.put("growthMode", growthMode.name());
		m.put("growthMultiplier", growthMultiplier);
		m.put("storagePreset", storagePreset.name());
		m.put("ttsEngine", ttsEngine.name());
		m.put("piperUrl", piperUrl);
		m.put("sttEngine", sttEngine.name());
		m.put("whisperUrl", whisperUrl);
		m.put("subtitles", subtitles);
		m.put("moonAffectsSpells", moonAffectsSpells);
		m.put("performanceProfile", performanceProfile.name());
		m.put("autoAdapt", autoAdapt);
		return m;
	}

	public void save(Path file) throws IOException {
		Files.createDirectories(file.getParent());
		Files.writeString(file, Json.write(toMap()) + "\n", StandardCharsets.UTF_8);
	}

	private static <E extends Enum<E>> E enumOr(Class<E> type, Object v, E def) {
		if (!(v instanceof String s)) return def;
		try {
			return Enum.valueOf(type, s.trim().toUpperCase());
		} catch (IllegalArgumentException e) {
			return def;
		}
	}
}
