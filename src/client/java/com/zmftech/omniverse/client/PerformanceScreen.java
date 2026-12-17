package com.zmftech.omniverse.client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.level.storage.LevelResource;

import com.zmftech.omniverse.core.data.OmniConfig;
import com.zmftech.omniverse.core.data.OmniStats;
import com.zmftech.omniverse.mc.GardenService;
import com.zmftech.omniverse.mc.HumanService;
import com.zmftech.omniverse.mc.Omniverse;
import com.zmftech.omniverse.mc.OmniverseMod;

/** Storage and Performance Manager: measured numbers only, cache presets, priority profiles. */
public class PerformanceScreen extends OmniScreen {
	static volatile int fps;
	private static int frames;
	private static long frameWindow;
	private static int lowSeconds;
	private volatile long cacheBytes = -1, saveBytes = -1;
	private volatile String serverLine = "";

	public PerformanceScreen() {
		super("STORAGE AND PERFORMANCE MANAGER");
		CompletableFuture.runAsync(() -> cacheBytes = Omniverse.disk().scanSize());
		Srv.call(p -> {
			var srv = p.level().getServer();
			Path world = srv.getWorldPath(LevelResource.ROOT);
			CompletableFuture.runAsync(() -> saveBytes = size(world));
			int chunks = 0;
			for (var l : srv.getAllLevels()) chunks += l.getChunkSource().getLoadedChunksCount();
			int total = HumanService.store() == null ? 0 : HumanService.store().size();
			return String.format(Locale.ROOT, "Server tick: %.1f ms (50 = limit)   Loaded chunks: %d   Gardens tracked: %d   AI humans: %d active bodies, %d abstract records",
					OmniverseMod.measuredMspt, chunks, GardenService.store() == null ? 0 : GardenService.store().size(), HumanService.activeCount(), Math.max(0, total - HumanService.activeCount()));
		}, s -> serverLine = s);
	}

	static long size(Path dir) {
		try (Stream<Path> w = Files.walk(dir)) {
			return w.filter(Files::isRegularFile).mapToLong(f -> {
				try {
					return Files.size(f);
				} catch (Exception e) {
					return 0;
				}
			}).sum();
		} catch (Exception e) {
			return -1;
		}
	}

	/** Called every rendered frame from the HUD: counts real frames; auto-adapts render distance. */
	static void frame() {
		frames++;
		long now = System.currentTimeMillis();
		if (now - frameWindow >= 1000) {
			fps = frames;
			frames = 0;
			frameWindow = now;
			OmniConfig c = Omniverse.config();
			Minecraft mc = Minecraft.getInstance();
			if (c.autoAdapt && mc.level != null && fps > 0 && fps < 20) {
				if (++lowSeconds >= 10) {
					lowSeconds = 0;
					int rd = mc.options.renderDistance().get();
					if (rd > 6) {
						mc.options.renderDistance().set(rd - 2);
						ClientMsg.chat("[Performance] " + fps + " FPS for 10 s - render distance lowered to " + (rd - 2) + " (gameplay unchanged). Turn off in the Storage and Performance Manager.");
					} else if (c.maxActiveHumans > 4) {
						c.maxActiveHumans = Math.max(4, c.maxActiveHumans / 2);
						Omniverse.saveConfig();
						ClientMsg.chat("[Performance] Fewer AI bodies shown nearby (" + c.maxActiveHumans + "); everyone still exists.");
					}
				}
			} else lowSeconds = 0;
		}
	}

	static String mb(long b) {
		return b < 0 ? "measuring..." : String.format(Locale.ROOT, "%.1f MB", b / 1048576.0);
	}

	@Override
	protected void init() {
		OmniConfig c = Omniverse.config();
		int y = this.height - 98, x = 10;
		for (OmniConfig.StoragePreset p : OmniConfig.StoragePreset.values()) {
			if (p == OmniConfig.StoragePreset.CUSTOM) continue;
			var b = btn(p.name().replace('_', ' ').toLowerCase(Locale.ROOT) + " " + (p.mb >= 1024 ? p.mb / 1024 + " GB" : p.mb + " MB"), x, y, 104, () -> {
				c.applyStoragePreset(p);
				Omniverse.saveConfig();
				status = "Geographic cache limit set to " + p.mb + " MB. Oldest cached map tiles are evicted automatically.";
				refresh();
			});
			b.active = c.storagePreset != p;
			x += 108;
		}
		btn("Clear map cache", x, y, 110, () -> CompletableFuture.runAsync(() -> {
			long before = Omniverse.disk().scanSize();
			Omniverse.disk().setCap(1);
			Omniverse.disk().setCap(c.diskCapBytes());
			cacheBytes = Omniverse.disk().scanSize();
			status = "Freed " + mb(before - cacheBytes) + " of re-downloadable map data. Your world and saves are untouched.";
		}));
		y += 24;
		x = 10;
		for (OmniConfig.PerformanceProfile pr : OmniConfig.PerformanceProfile.values()) {
			var b = btn(pr.name().replace('_', ' ').toLowerCase(Locale.ROOT), x, y, 110, () -> {
				apply(pr);
				refresh();
			});
			b.active = c.performanceProfile != pr;
			x += 114;
		}
		btn("Auto-adapt: " + (c.autoAdapt ? "ON" : "OFF"), 10, this.height - 50, 120, () -> {
			c.autoAdapt = !c.autoAdapt;
			Omniverse.saveConfig();
			refresh();
		});
		closeButton();
	}

	void apply(OmniConfig.PerformanceProfile pr) {
		OmniConfig c = Omniverse.config();
		Minecraft mc = Minecraft.getInstance();
		c.performanceProfile = pr;
		int rd;
		switch (pr) {
			case MAX_LOW_END -> {
				rd = 6;
				c.maxActiveHumans = 4;
				c.populationMode = OmniConfig.PopulationMode.SPARSE;
				c.aiMaxTokens = 80;
				c.maxConcurrentRequests = 2;
			}
			case GRAPHICS -> {
				rd = 12;
				c.maxActiveHumans = 8;
			}
			case AI_INTELLIGENCE -> {
				rd = 8;
				c.maxActiveHumans = 8;
				c.aiMaxTokens = 240;
			}
			case POPULATION -> {
				rd = 8;
				c.maxActiveHumans = 32;
				c.populationMode = OmniConfig.PopulationMode.DENSE;
			}
			case WORLD_GENERATION -> {
				rd = 10;
				c.maxActiveHumans = 8;
				c.maxConcurrentRequests = 4;
				c.regionalPrefetchRadiusTiles = 3;
			}
			default -> {
				rd = 10;
				c.maxActiveHumans = 16;
				c.populationMode = OmniConfig.PopulationMode.NORMAL;
				c.aiMaxTokens = 120;
				c.maxConcurrentRequests = 2;
			}
		}
		mc.options.renderDistance().set(rd);
		Omniverse.saveConfig();
		HumanService.applyConfig();
		status = "Profile " + pr + ": render distance " + rd + ", " + c.maxActiveHumans + " AI bodies max. Every gameplay system stays available.";
	}

	@Override
	protected void body(GuiGraphicsExtractor g) {
		Runtime rt = Runtime.getRuntime();
		OmniConfig c = Omniverse.config();
		var brain = HumanService.BRAIN;
		String[] l = {String.format(Locale.ROOT, "FPS: %d (measured)   Render distance: %d   RAM: %d / %d MB", fps, Minecraft.getInstance().options.renderDistance().get(),
				(rt.totalMemory() - rt.freeMemory()) >> 20, rt.maxMemory() >> 20), serverLine,
				String.format(Locale.ROOT, "Buildings placed this session: %d   Map data downloaded this session: %s in %d requests", OmniStats.buildingsPlaced.get(), mb(OmniStats.bytesDownloaded.get()), OmniStats.requests.get()),
				"Local AI: " + (brain.replies == 0 ? "no model replies yet (offline dialogue in use)" : brain.avgMillis + " ms per reply (avg, measured), " + brain.replies + " replies")
						+ "   Model memory: not visible to the mod (it runs in llama.cpp/Ollama)",
				"", "Geographic cache: " + mb(cacheBytes) + " of " + (c.diskCapBytes() >> 20) + " MB limit (" + c.storagePreset + ")  -  safe to delete, re-downloads when needed",
				"World save: " + mb(saveBytes) + "  -  NOT deleted by the cache limit: your builds, inventories, homes, gardens, AI people, memories, purchases, Book of Shadows",
				"Note: Minecraft keeps every chunk you visited in the save; v0.1.2 does not prune region files (unsafe to automate)."};
		int y = 26;
		for (String s : l) {
			line(g, s, 10, y, 0xffe0e0e0);
			y += 12;
		}
		g.text(this.font, "Geographic cache limit:", 10, this.height - 108, 0xffa0a0a0);
		g.text(this.font, "Priority:", 10, this.height - 84 + 10, 0xff606060);
	}
}
