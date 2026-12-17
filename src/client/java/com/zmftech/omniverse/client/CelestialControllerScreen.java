package com.zmftech.omniverse.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;

import com.zmftech.omniverse.core.data.OmniConfig;
import com.zmftech.omniverse.core.data.OmniStats;
import com.zmftech.omniverse.core.data.OsmTileService;
import com.zmftech.omniverse.core.geo.WebMercator;
import com.zmftech.omniverse.core.plan.Governor;
import com.zmftech.omniverse.mc.Omniverse;
import com.zmftech.omniverse.mc.OmniverseMod;

/**
 * Celestial Speed Controller + Geographic Data Manager + Performance Dashboard + Graphics presets.
 * Every number on the dashboard is a live measurement from the running game.
 */
public class CelestialControllerScreen extends Screen {
	public enum Tab { SPEED, REALISM, DATA, PERFORMANCE, GRAPHICS }

	private Tab tab;
	private String status = "";

	public CelestialControllerScreen(Tab tab) {
		super(Component.literal("Celestial Controller"));
		this.tab = tab;
	}

	@Override
	protected void init() {
		int x = 10;
		for (Tab t : Tab.values()) {
			Button b = addRenderableWidget(Button.builder(Component.literal(t.name()), btn -> {
				tab = t;
				rebuildWidgets();
			}).pos(x, 22).size(90, 18).build());
			b.active = t != tab;
			x += 94;
		}
		OmniConfig c = Omniverse.config();
		int y = 50;
		switch (tab) {
			case SPEED -> {
				for (Governor.Mode m : Governor.Mode.values()) {
					Button b = addRenderableWidget(Button.builder(Component.literal(pretty(m.name())), btn -> {
						Omniverse.governor().setMode(m);
						if (m == Governor.Mode.INSTANT_LOCAL) prefetchAroundPlayer(1);
						rebuildWidgets();
					}).pos(10 + (m.ordinal() % 3) * 124, y + (m.ordinal() / 3) * 22).size(120, 20).build());
					b.active = Omniverse.governor().mode() != m;
				}
				y += 54;
				toggle("Buildings", c.buildings, v -> c.buildings = v, 10, y);
				toggle("Roads & rail", c.roads, v -> c.roads = v, 134, y);
				toggle("Water", c.water, v -> c.water = v, 258, y);
				toggle("Vegetation", c.vegetation, v -> c.vegetation = v, 10, y + 22);
				addRenderableWidget(Button.builder(Component.literal("Tree density: " + c.treeDensity), b -> {
					c.treeDensity = c.treeDensity >= 2 ? 0.25 : c.treeDensity + 0.25;
					Omniverse.saveConfig();
					rebuildWidgets();
				}).pos(134, y + 22).size(120, 20).build());
			}
			case DATA -> {
				for (OmniConfig.DataMode m : OmniConfig.DataMode.values()) {
					Button b = addRenderableWidget(Button.builder(Component.literal(pretty(m.name())), btn -> {
						c.dataMode = m;
						Omniverse.saveConfig();
						rebuildWidgets();
					}).pos(10 + m.ordinal() * 124, y).size(120, 20).build());
					b.active = c.dataMode != m;
				}
				addRenderableWidget(Button.builder(Component.literal("Fallback: " + pretty(c.fallbackMode.name())), b -> {
					c.fallbackMode = c.fallbackMode == OmniConfig.FallbackMode.PAUSE ? OmniConfig.FallbackMode.APPROXIMATE_AFTER_TIMEOUT : OmniConfig.FallbackMode.PAUSE;
					Omniverse.saveConfig();
					rebuildWidgets();
				}).pos(10, y + 24).size(244, 20).build());
				addRenderableWidget(Button.builder(Component.literal("Disk cache cap: " + c.diskCacheMB + " MB"), b -> {
					c.diskCacheMB = c.diskCacheMB >= 16384 ? 256 : c.diskCacheMB * 2;
					Omniverse.saveConfig();
					rebuildWidgets();
				}).pos(258, y + 24).size(160, 20).build());
				addRenderableWidget(Button.builder(Component.literal("Max concurrent requests: " + c.maxConcurrentRequests), b -> {
					c.maxConcurrentRequests = c.maxConcurrentRequests >= 6 ? 1 : c.maxConcurrentRequests + 1;
					Omniverse.http().setConcurrency(c.maxConcurrentRequests);
					Omniverse.saveConfig();
					rebuildWidgets();
				}).pos(10, y + 48).size(244, 20).build());
				addRenderableWidget(Button.builder(Component.literal("Session download limit: " + c.maxSessionDownloadMB + " MB"), b -> {
					c.maxSessionDownloadMB = c.maxSessionDownloadMB >= 32768 ? 256 : c.maxSessionDownloadMB * 2;
					Omniverse.saveConfig();
					rebuildWidgets();
				}).pos(258, y + 48).size(200, 20).build());
				addRenderableWidget(Button.builder(Component.literal("Download region around me (radius " + c.regionalPrefetchRadiusTiles + " tiles)"), b -> prefetchAroundPlayer(c.regionalPrefetchRadiusTiles))
						.pos(10, y + 72).size(244, 20).build());
				addRenderableWidget(Button.builder(Component.literal("Radius +/-"), b -> {
					c.regionalPrefetchRadiusTiles = c.regionalPrefetchRadiusTiles >= 6 ? 0 : c.regionalPrefetchRadiusTiles + 1;
					Omniverse.saveConfig();
					rebuildWidgets();
				}).pos(258, y + 72).size(80, 20).build());
				addRenderableWidget(Button.builder(Component.literal("Clear source cache (world saves untouched)"), b -> {
					Omniverse.disk().clear();
					status = "Source cache cleared. Your worlds and builds are not affected.";
				}).pos(10, y + 96).size(244, 20).build());
			}
			case GRAPHICS -> {
				String[] presets = {"ULTRA_LOW", "LOW", "BALANCED", "CINEMATIC"};
				int[][] dist = {{4, 3}, {6, 4}, {10, 6}, {14, 8}};
				for (int i = 0; i < presets.length; i++) {
					String p = presets[i];
					int[] d = dist[i];
					Button b = addRenderableWidget(Button.builder(Component.literal(pretty(p)), btn -> {
						c.graphicsPreset = p;
						Omniverse.saveConfig();
						Minecraft mc = Minecraft.getInstance();
						mc.options.renderDistance().set(d[0]);
						mc.options.simulationDistance().set(d[1]);
						mc.options.save();
						status = "Applied " + pretty(p) + ": render " + d[0] + ", simulation " + d[1] + " chunks";
						rebuildWidgets();
					}).pos(10 + i * 124, y).size(120, 20).build());
					b.active = !c.graphicsPreset.equalsIgnoreCase(p);
				}
				addRenderableWidget(Button.builder(Component.literal("Replay opening cinematic"), b -> {
					double[] g = ClientGeo.playerGeo();
					this.minecraft.gui.setScreen(new CelestialCinematicScreen(g == null ? 43.2237 : g[0], g == null ? -77.1864 : g[1], null));
				}).pos(10, y + 30).size(244, 20).build());
				toggle("Opening cinematic on new worlds", c.showOpeningCinematic, v -> c.showOpeningCinematic = v, 258, y + 30);
				toggle("Geographic HUD", OmniverseClient.hudEnabled, v -> OmniverseClient.hudEnabled = v, 10, y + 54);
			}
			case PERFORMANCE -> {
			}
			case REALISM -> {
				for (OmniConfig.TravelRealism m : OmniConfig.TravelRealism.values()) {
					Button b = addRenderableWidget(Button.builder(Component.literal(m == OmniConfig.TravelRealism.REAL_TIME_1_TO_1 ? "1:1 Real time" : pretty(m.name())), btn -> {
						c.travelRealism = m;
						Omniverse.saveConfig();
						rebuildWidgets();
					}).pos(10 + m.ordinal() * 124, y).size(120, 20).build());
					b.active = c.travelRealism != m;
				}
				toggle("Real-time sky & Moon phase", c.realSkyTime, v -> c.realSkyTime = v, 10, y + 26);
				addRenderableWidget(Button.builder(Component.literal("Map data: " + pretty(c.featureSource.name())), b -> {
					c.featureSource = c.featureSource == OmniConfig.FeatureSource.OPENFREEMAP ? OmniConfig.FeatureSource.OVERPASS : OmniConfig.FeatureSource.OPENFREEMAP;
					Omniverse.saveConfig();
					rebuildWidgets();
				}).pos(10, y + 52).size(244, 20).build());
				addRenderableWidget(Button.builder(Component.literal("Open Observatory (real sky)"), b -> this.minecraft.gui.setScreen(new ObservatoryScreen())).pos(10, y + 78).size(244, 20).build());
				for (OmniConfig.GrowthMode gm : OmniConfig.GrowthMode.values()) {
					Button b = addRenderableWidget(Button.builder(Component.literal("Garden: " + pretty(gm.name())), btn -> {
						c.growthMode = gm;
						Omniverse.saveConfig();
						rebuildWidgets();
					}).pos(10 + gm.ordinal() * 124, y + 104).size(120, 20).build());
					b.active = c.growthMode != gm;
				}
				addRenderableWidget(Button.builder(Component.literal("Accelerated x" + (int) c.growthMultiplier), b -> {
					c.growthMultiplier = c.growthMultiplier >= 100 ? 2 : c.growthMultiplier >= 50 ? 100 : c.growthMultiplier >= 10 ? 50 : c.growthMultiplier >= 5 ? 10 : 5;
					Omniverse.saveConfig();
					rebuildWidgets();
				}).pos(10, y + 128).size(120, 20).build());
			}
		}
		addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).pos(this.width / 2 - 50, this.height - 26).size(100, 20).build());
	}

	private void toggle(String label, boolean value, java.util.function.Consumer<Boolean> set, int x, int y) {
		addRenderableWidget(Button.builder(Component.literal(label + ": " + (value ? "ON" : "OFF")), b -> {
			set.accept(!value);
			Omniverse.saveConfig();
			rebuildWidgets();
		}).pos(x, y).size(Math.max(120, this.font.width(label) + 50), 20).build());
	}

	private static String pretty(String s) {
		String l = s.replace('_', ' ').toLowerCase(Locale.ROOT);
		return Character.toUpperCase(l.charAt(0)) + l.substring(1);
	}

	/** Explicit regional download: only the tiles around the player, never a continent. */
	private void prefetchAroundPlayer(int radius) {
		double[] g = ClientGeo.playerGeo();
		if (g == null) {
			status = "Stand in a singleplayer Omniverse world first.";
			return;
		}
		if (Omniverse.config().dataMode == OmniConfig.DataMode.OFFLINE) {
			status = "Offline mode is on: switch to On-demand to download.";
			return;
		}
		int tx = WebMercator.tileX(g[1], OsmTileService.Z), ty = WebMercator.tileY(g[0], OsmTileService.Z);
		List<CompletableFuture<?>> fs = new ArrayList<>();
		Set<Long> elev = new HashSet<>();
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dy = -radius; dy <= radius; dy++) {
				fs.add(Omniverse.osm().tile(tx + dx, ty + dy));
				double[] bb = WebMercator.tileBounds(tx + dx, ty + dy, OsmTileService.Z);
				elev.addAll(Omniverse.elevation().tilesFor(bb[0], bb[1], bb[2], bb[3]));
			}
		}
		fs.add(Omniverse.elevation().sampler(elev));
		int n = (2 * radius + 1) * (2 * radius + 1);
		status = "Downloading " + n + " OSM tiles + " + elev.size() + " elevation tiles...";
		CompletableFuture.allOf(fs.toArray(new CompletableFuture[0])).whenComplete((v, e) -> Minecraft.getInstance().execute(() ->
				status = e == null ? "Region ready offline: " + n + " OSM tiles, " + elev.size() + " elevation tiles." : "Some tiles failed: " + e.getMessage()));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		this.extractBackground(g);
		super.extractRenderState(g);
		g.centeredText(this.font, "CELESTIAL CONTROLLER", this.width / 2, 8, 0xffffb060);
		int y = 160;
		List<String> lines = new ArrayList<>();
		OmniConfig c = Omniverse.config();
		switch (tab) {
			case SPEED -> {
				lines.add("Mode: " + pretty(Omniverse.governor().mode().name()) + "   planner workers: " + Omniverse.governor().cpuWorkers() + "   network slots: " + Omniverse.http().concurrency());
				lines.add("Pause holds new chunk generation; Adaptive MAX scales with the measured tick time.");
				lines.add("Feature toggles apply to chunks generated from now on (existing chunks are never rewritten).");
			}
			case DATA -> {
				lines.add("Mode: " + pretty(c.dataMode.name()) + "   fallback: " + pretty(c.fallbackMode.name()) + " (" + c.fallbackTimeoutSeconds + " s)");
				lines.add(String.format(Locale.ROOT, "Source cache: %.1f MB of %d MB cap   (%s)", OmniStats.diskCacheBytes.get() / 1048576.0, c.diskCapBytes() / 1048576, Omniverse.disk().root()));
				lines.add(String.format(Locale.ROOT, "Downloaded this session: %.1f MB of %d MB limit   requests %d, failed %d",
						OmniStats.bytesDownloaded.get() / 1048576.0, c.maxSessionDownloadMB, OmniStats.requests.get(), OmniStats.requestFailures.get()));
				lines.add("Offline mode never touches the network; uncached places need network access or a downloaded region.");
				lines.add("The whole planet is never downloaded: only tiles under chunks you actually load.");
			}
			case PERFORMANCE -> {
				Runtime rt = Runtime.getRuntime();
				IntegratedServer s = Minecraft.getInstance().getSingleplayerServer();
				double mspt = OmniverseMod.measuredMspt;
				lines.add(String.format(Locale.ROOT, "Server: %.2f ms/tick (measured)   TPS: %.1f (derived from measured ms/tick)", mspt, mspt <= 0 ? 0 : Math.min(20, 1000 / Math.max(50, mspt))));
				if (s != null) lines.add("Active (loaded) chunks in Overworld: " + s.overworld().getChunkSource().getLoadedChunksCount());
				lines.add(String.format(Locale.ROOT, "Memory: %d / %d MB", (rt.totalMemory() - rt.freeMemory()) / 1048576, rt.maxMemory() / 1048576));
				lines.add(String.format(Locale.ROOT, "Chunks planned: %d (avg %.2f ms CPU)   approximate: %d   queued: %d", OmniStats.chunksPlanned.get(), OmniStats.avgPlanMillis(), OmniStats.chunksApproximate.get(), OmniStats.queuedChunks.get()));
				lines.add("Building footprints placed (chunk-parts): " + OmniStats.buildingsPlaced.get());
				lines.add(String.format(Locale.ROOT, "RAM tiles: elevation %d, OSM %d   active downloads: %d   total downloaded: %.1f MB", OmniStats.ramElevationTiles.get(), OmniStats.ramOsmTiles.get(), OmniStats.activeRequests.get(), OmniStats.bytesDownloaded.get() / 1048576.0));
				lines.add(String.format(Locale.ROOT, "Source cache on disk: %.1f MB   evictions: %d", OmniStats.diskCacheBytes.get() / 1048576.0, OmniStats.diskEvictions.get()));
				lines.add("Humans: " + com.zmftech.omniverse.mc.HumanService.activeCount() + " with bodies nearby; see the Storage and Performance Manager for full numbers.");
				if (!OmniStats.lastError.isEmpty()) lines.add("Last data error: " + OmniStats.lastError);
			}
			case REALISM -> {
				lines.add("1:1 Real time: walking 1.4 m/s, real car speeds, flights last as long as real flights (speed up any time in flight).");
				lines.add("Balanced: Minecraft walking, real car speeds, flights x60.   Fast: flights take 20 s.");
				lines.add("Real-time sky: the day/night cycle follows your computer clock and the Moon shows its real phase.");
				lines.add("Map data: OpenFreeMap vector tiles (fast, default) or live Overpass queries (fallback).");
				lines.add("Garden growth: Real time (basil ~60 real days), Minecraft (1 MC day = 15 real days), Accelerated (x multiplier), Celestial (~2 min, fictional).");
			}
			case GRAPHICS -> {
				lines.add("Preset: " + pretty(c.graphicsPreset) + " (Low / Ultra low also use the lightweight cinematic)");
				lines.add("No NVIDIA-specific features are used. No shaders are required.");
			}
		}
		if (tab == Tab.PERFORMANCE) y = 50;
		for (String s : lines) {
			g.text(this.font, s.length() > 140 ? s.substring(0, 140) + "..." : s, 10, y, 0xffe0e0e0);
			y += 11;
		}
		if (!status.isEmpty()) g.centeredText(this.font, status, this.width / 2, this.height - 40, 0xffffcc66);
	}
}
