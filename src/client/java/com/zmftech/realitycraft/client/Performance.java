package com.zmftech.realitycraft.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.packs.repository.PackRepository;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.client.avatar.AvatarManager;
import com.zmftech.realitycraft.client.render.TreeRenderer;
import com.zmftech.realitycraft.core.FrameStats;
import com.zmftech.realitycraft.core.OptimizationWizard;
import com.zmftech.realitycraft.core.QualityProfile;

/** Real frame-time measurements, the dashboard, profile switching and the optimisation wizard. */
public final class Performance {
	public static final FrameStats STATS = new FrameStats();
	public static OptimizationWizard wizard;
	public static String wizardResult = "";
	private static long last;
	private static int slowTicks, fastTicks;
	private static QualityProfile before;

	private Performance() {
	}

	/** Called once per rendered frame from the HUD hook. */
	private static float frame() {
		long now = System.nanoTime();
		float ms = last == 0 ? 0 : (now - last) / 1e6f;
		last = now;
		return ms;
	}

	public static void startWizard(int targetFps) {
		before = RealityCraftClient.CONFIG.profile;
		wizard = new OptimizationWizard(targetFps, 4, 6);
		wizardResult = "";
		applyLive(wizard.current());
	}

	static void cancelWizard() {
		if (wizard == null) return;
		wizard = null;
		applyLive(before);
	}

	/** Settings that change without reloading textures. */
	private static void applyLive(QualityProfile p) {
		Minecraft mc = Minecraft.getInstance();
		RealityCraftClient.CONFIG.profile = p;
		mc.options.renderDistance().set(p.chunks);
		mc.options.simulationDistance().set(Math.min(p.chunks, 8));
		mc.options.particles().set(p.particles == 0 ? ParticleStatus.MINIMAL : p.particles == 1 ? ParticleStatus.DECREASED : ParticleStatus.ALL);
		mc.options.entityShadows().set(p.particles > 0);
		RealityCraftClient.CONFIG.colorGrade = p.colorGrade;
		AvatarManager.clear();
		TreeRenderer.clear();
	}

	/** Applies a profile completely, including its material pack. */
	public static void apply(QualityProfile p) {
		applyLive(p);
		RealityCraftClient.saveConfig();
		Minecraft.getInstance().options.save();
		syncMaterials();
	}

	/** Selects the 64x or 128x material pack, or none, and reloads only when something changed. */
	public static void syncMaterials() {
		Minecraft mc = Minecraft.getInstance();
		PackRepository repo = mc.getResourcePackRepository();
		String want = RealityCraftClient.CONFIG.materials ? "realitycraft_materials_" + RealityCraftClient.CONFIG.profile.texture : "";
		boolean changed = false;
		for (String id : List.copyOf(repo.getAvailableIds())) {
			if (!id.contains("realitycraft_materials_")) continue;
			boolean on = !want.isEmpty() && id.endsWith(want), is = repo.getSelectedIds().contains(id);
			if (on && !is) changed |= repo.addPack(id);
			if (!on && is) changed |= repo.removePack(id);
		}
		if (changed) {
			mc.options.updateResourcePacks(repo);
			mc.options.save();
		}
	}

	static void tick(Minecraft mc) {
		ClientConfig c = RealityCraftClient.CONFIG;
		if (!c.autoQuality || wizard != null || mc.level == null || mc.gui.screen() != null || STATS.samples() < 200) return;
		float target = 1000f / c.targetFps, avg = STATS.average();
		slowTicks = avg > target * 1.15f ? slowTicks + 1 : 0;
		fastTicks = avg < target * .55f ? fastTicks + 1 : 0;
		// change detail only after ten steady seconds so quality never flickers; textures are left alone
		if (slowTicks > 200 && c.profile.ordinal() > 0) step(mc, -1);
		else if (fastTicks > 600 && c.profile.ordinal() < QualityProfile.HIGH.ordinal()) step(mc, 1);
	}

	private static void step(Minecraft mc, int d) {
		slowTicks = 0;
		fastTicks = 0;
		STATS.clear();
		applyLive(QualityProfile.values()[RealityCraftClient.CONFIG.profile.ordinal() + d]);
		if (mc.player != null) mc.player.sendOverlayMessage(Component.translatable("message.realitycraft.auto_quality", Component.translatable("profile.realitycraft." + RealityCraftClient.CONFIG.profile.name().toLowerCase(Locale.ROOT))));
	}

	public static List<String> lines() {
		Minecraft mc = Minecraft.getInstance();
		Runtime rt = Runtime.getRuntime();
		ClientConfig c = RealityCraftClient.CONFIG;
		List<String> l = new ArrayList<>();
		l.add(String.format(Locale.ROOT, "FPS %d   avg %.1f ms   1%% worst %.1f ms", mc.getFps(), STATS.average(), STATS.percentile(.99f)));
		l.add("Frame spikes (last " + STATS.samples() + "): " + STATS.spikes());
		l.add(String.format(Locale.ROOT, "Java memory %d / %d MB", (rt.totalMemory() - rt.freeMemory()) >> 20, rt.maxMemory() >> 20));
		l.add(String.format(Locale.ROOT, "Avatar textures ~%.1f MB (estimate)", AvatarManager.textureBytes() / 1048576f));
		l.add("Avatars drawn " + AvatarManager.drawnLastFrame + "   trees " + TreeRenderer.drawnLastFrame + "   ornaments " + TreeRenderer.ornamentsLastFrame);
		l.add("Profile " + c.profile + "   materials " + (c.materials ? c.profile.texture + "x" : "vanilla"));
		l.add("Avatar detail: " + (c.profile.bestLod == 0 ? "full to " + (int) (c.profile.avatarRange * .45) + " m, " : "") + "medium to " + c.profile.avatarRange + " m, far to " + c.profile.avatarRange * 3 + " m");
		l.add("Active: " + (c.humanAvatars ? "avatars " : "") + (c.materials ? "materials " : "") + (c.colorGrade ? "colour " : "") + (c.driftingSnow ? "snow " : "") + (c.coldBreath ? "breath" : ""));
		return l;
	}

	static void hud(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		float ms = frame();
		if (ms > 0 && ms < 2000 && !mc.isPaused()) {
			STATS.add(ms);
			if (wizard != null) {
				if (wizard.frame(ms) && !wizard.done()) applyLive(wizard.current());
				if (wizard.done()) finishWizard(mc);
			}
		}
		AvatarManager.endFrame();
		TreeRenderer.endFrame();
		if (wizard != null) {
			String t = "Testing " + wizard.current() + "  " + (int) (wizard.progress() * 100) + "%";
			int w = 180, x = g.guiWidth() / 2 - w / 2;
			g.fill(x - 6, 12, x + w + 6, 38, 0xD0101216);
			g.centeredText(mc.font, t, g.guiWidth() / 2, 17, 0xFFF2E6CF);
			g.fill(x, 30, x + w, 33, 0xFF33363C);
			g.fill(x, 30, x + (int) (w * wizard.progress()), 33, 0xFFD9A93F);
		}
		if (!RealityCraftClient.CONFIG.dashboard || mc.gui.hud.isHidden()) return;
		List<String> l = lines();
		int w = 0;
		for (String s : l) w = Math.max(w, mc.font.width(s));
		int h = l.size() * 10 + 34;
		g.fill(4, 4, w + 14, h + 6, 0xC0101216);
		g.fill(4, 4, 6, h + 6, 0xFFB5202A);
		for (int i = 0; i < l.size(); i++) g.text(mc.font, l.get(i), 10, 8 + i * 10, i == 0 ? 0xFFF0CB6A : 0xFFE4E2DC);
		// frame-time graph, newest on the right; the line marks the target
		float target = 1000f / RealityCraftClient.CONFIG.targetFps;
		int gx = 10, gy = 12 + l.size() * 10, gw = Math.min(w, 200);
		for (int i = 0; i < gw; i++) {
			float v = STATS.at(gw - 1 - i);
			int bh = Math.min(22, (int) (v / target * 11));
			g.fill(gx + i, gy + 22 - bh, gx + i + 1, gy + 22, v > target ? 0xFFD0504A : 0xFF6FA36B);
		}
		g.fill(gx, gy + 11, gx + gw, gy + 12, 0x80F0CB6A);
	}

	private static void finishWizard(Minecraft mc) {
		OptimizationWizard w = wizard;
		wizard = null;
		StringBuilder b = new StringBuilder();
		for (QualityProfile p : QualityProfile.values()) if (w.measured(p) > 0) b.append(String.format(Locale.ROOT, "%s %.0f FPS  ", p, 1000 / w.measured(p)));
		wizardResult = b.toString().trim();
		RealityCraft.LOG.info("Optimisation wizard measured: {}; recommended {}", wizardResult, w.recommendation());
		apply(w.recommendation());
		if (mc.player != null) mc.player.sendSystemMessage(Component.translatable("message.realitycraft.wizard_done", w.recommendation().toString(), wizardResult));
	}
}
