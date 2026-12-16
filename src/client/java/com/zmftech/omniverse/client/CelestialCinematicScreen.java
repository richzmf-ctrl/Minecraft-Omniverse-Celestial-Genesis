package com.zmftech.omniverse.client;

import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;

import com.zmftech.omniverse.mc.Omniverse;
import com.zmftech.omniverse.mc.OmniverseMod;

/**
 * The opening "Creation of Earth" cinematic: ~2 minutes, five scenes, fully procedural and animated
 * every frame (no static slides). Everything here is original: the Celestial design, the animation and
 * the synthesized score. The planet is drawn from the real Earth land mask (NOAA GLOBE derived) and the
 * final descent targets the player's real arrival coordinates. The cinematic only closes into gameplay
 * once the arrival chunk is actually loaded on the client.
 */
public class CelestialCinematicScreen extends Screen {
	private static final float S1 = 20, S2 = 45, S3 = 70, S4 = 95, END = 120;
	private static final String[][] SUBS = {
			{"0", "8", "Before the first dawn, before the first breath..."},
			{"8", "17", "...there was only possibility."},
			{"21", "31", "And from the silence, a Celestial gathered the dust of stars."},
			{"32", "44", "Stone found stone. A world began to turn."},
			{"46", "56", "Water filled the deep places. Air wrapped the world in light."},
			{"57", "69", "Life spread across the continents."},
			{"71", "82", "Then came people: villages, then cities, then roads between them."},
			{"83", "94", "Rails, harbours, airports. The night side began to glow."},
			{"96", "106", "This is Earth, as it stands in 2026."},
			{"106", "119", "Your story begins here."}};

	private final long startNanos = System.nanoTime();
	private final double targetLat, targetLon;
	private final Runnable onFinish;
	private final boolean light;
	private final float[][] stars;
	private final float[][] particles;
	private SimpleSoundInstance music;
	private boolean finished;
	private float holdOffset = 0;

	public CelestialCinematicScreen(double targetLat, double targetLon, Runnable onFinish) {
		super(Component.literal("Celestial Genesis"));
		this.targetLat = targetLat;
		this.targetLon = targetLon;
		this.onFinish = onFinish;
		String preset = Omniverse.config().graphicsPreset;
		this.light = preset.equalsIgnoreCase("ULTRA_LOW") || preset.equalsIgnoreCase("LOW");
		Random r = new Random(2026);
		stars = new float[light ? 140 : 360][];
		for (int i = 0; i < stars.length; i++) stars[i] = new float[] {r.nextFloat(), r.nextFloat(), 0.3f + r.nextFloat() * 0.7f, r.nextFloat() * 6.28f, r.nextFloat() * 20};
		particles = new float[light ? 160 : 420][];
		for (int i = 0; i < particles.length; i++) particles[i] = new float[] {r.nextFloat() * 6.28f, 0.6f + r.nextFloat() * 0.8f, r.nextFloat(), r.nextFloat()};
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(Component.literal("Skip >"), b -> finish()).pos(this.width - 64, 6).size(58, 18).build());
		if (music == null && OmniverseMod.GENESIS_SCORE != null) {
			music = SimpleSoundInstance.forUI(OmniverseMod.GENESIS_SCORE, 1.0F, 1.0F);
			Minecraft.getInstance().getSoundManager().play(music);
		}
	}

	// Kept without @Override so a signature change cannot break compilation; vanilla calls it if present.
	public boolean isPauseScreen() {
		return false; // the integrated server keeps preparing the arrival area while the cinematic plays
	}

	@Override
	public void onClose() {
		finish();
	}

	private void finish() {
		if (finished) return;
		finished = true;
		if (music != null) Minecraft.getInstance().getSoundManager().stop(music);
		if (onFinish != null) onFinish.run();
		this.minecraft.gui.setScreen(null);
	}

	/** Offline preview renderer hook (tools/cinematic-preview); null in the game. */
	static java.util.function.DoubleSupplier previewClock;

	private float time() {
		if (previewClock != null) return (float) previewClock.getAsDouble() - holdOffset;
		return (System.nanoTime() - startNanos) / 1e9f - holdOffset;
	}

	private boolean arrivalReady() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return false;
		int cx = (int) Math.floor(mc.player.getX()) >> 4, cz = (int) Math.floor(mc.player.getZ()) >> 4;
		return mc.level.getChunkSource().hasChunk(cx, cz);
	}

	private static float clamp01(float v) {
		return Math.max(0, Math.min(1, v));
	}

	private static float smooth(float a, float b, float t) {
		float x = clamp01((t - a) / (b - a));
		return x * x * (3 - 2 * x);
	}

	private static int argb(float a, int rgb) {
		return ((int) (clamp01(a) * 255) << 24) | (rgb & 0xffffff);
	}

	private static int mix(int c1, int c2, float t) {
		t = clamp01(t);
		int r = (int) (((c1 >> 16) & 255) * (1 - t) + ((c2 >> 16) & 255) * t);
		int g = (int) (((c1 >> 8) & 255) * (1 - t) + ((c2 >> 8) & 255) * t);
		int b = (int) ((c1 & 255) * (1 - t) + (c2 & 255) * t);
		return (r << 16) | (g << 8) | b;
	}

	private static int shade(int rgb, float k) {
		k = Math.max(0, k);
		int r = Math.min(255, (int) (((rgb >> 16) & 255) * k)), g = Math.min(255, (int) (((rgb >> 8) & 255) * k)), b = Math.min(255, (int) ((rgb & 255) * k));
		return (r << 16) | (g << 8) | b;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		float t = time();
		// Scene 5 must not hand over control before the arrival chunk exists.
		if (t > END - 6 && !arrivalReady()) {
			holdOffset += Math.max(0, t - (END - 6));
			t = END - 6;
		}
		if (t >= END) {
			finish();
			return;
		}
		int w = this.width, h = this.height;
		float reveal = smooth(END - 8, END - 1, t); // fade from cinematic to the real world
		g.fill(0, 0, w, h, argb(1 - reveal, 0x02030a));
		drawStars(g, t, w, h, 1 - smooth(S4 + 6, S4 + 14, t));
		if (t < S2 + 4) drawCelestial(g, t, w, h, 1 - smooth(S2 - 2, S2 + 4, t));
		if (t >= S1 + 4 && t < S1 + 22) drawParticles(g, t, w, h);
		if (t >= S1 + 8) drawPlanetScene(g, t, w, h, 1 - reveal);
		drawTitles(g, t, w, h);
		drawSubtitles(g, t, w, h);
		if (t > END - 7 && !arrivalReady()) g.centeredText(this.font, "Preparing arrival chunks...", w / 2, h - 40, 0xffffcc66);
		super.extractRenderState(g); // widgets (Skip)
	}

	private void drawStars(GuiGraphicsExtractor g, float t, int w, int h, float alpha) {
		if (alpha <= 0) return;
		for (float[] s : stars) {
			float appear = smooth(s[4] * 0.6f, s[4] * 0.6f + 2, t);
			float tw = 0.65f + 0.35f * (float) Math.sin(t * 2 + s[3]);
			float a = alpha * appear * s[2] * tw;
			if (a < 0.03f) continue;
			int x = (int) (s[0] * w), y = (int) (s[1] * h);
			int c = argb(a, s[2] > 0.9f ? 0xfff2d0 : 0xdfe8ff);
			g.fill(x, y, x + 1, y + 1, c);
			if (s[2] > 0.92f && !light) g.fill(x - 1, y, x + 2, y + 1, argb(a * 0.4f, 0xffffff));
		}
	}

	/** The Celestial: an original six-eyed armoured cosmic architect built from layered plates. */
	private void drawCelestial(GuiGraphicsExtractor g, float t, int w, int h, float alpha) {
		if (alpha <= 0) return;
		float appear = smooth(2, 10, t) * alpha;
		float u = h / 100f; // layout unit
		float cx = w / 2f;
		float rise = (1 - smooth(2, 12, t)) * 25 * u;
		float top = h * 0.08f + rise;
		int armor = argb(appear, 0x15151f), plate = argb(appear, 0x24243a), plate2 = argb(appear, 0x1c1c2c), edge = argb(appear, 0x46466a);
		float glow = appear * (0.55f + 0.45f * (float) Math.sin(t * 2.3f));
		float raise = smooth(S1 - 1, S1 + 5, t);
		// arms behind the torso
		for (int side = -1; side <= 1; side += 2) {
			float sx = cx + side * 34 * u, sy = top + 31 * u;
			float ex = cx + side * (46 - raise * 4) * u, ey = top + (54 - raise * 8) * u;
			float hx = cx + side * (42 - raise * 26) * u, hy = top + (78 - raise * 34) * u;
			line(g, sx, sy, ex, ey, 10 * u, armor);
			line(g, ex, ey, hx, hy, 8.5f * u, armor);
			line(g, sx, sy, ex, ey, 2.2f * u, plate);
			line(g, ex, ey, hx, hy, 2.0f * u, plate);
			line(g, ex - side * 2 * u, ey, hx - side * 2 * u, hy, 0.6f * u, argb(glow * 0.8f, 0xff6a1e)); // energy under the vambrace
		}
		// torso: broad chest tapering to the waist, banded plates with glowing seams
		for (float y = top + 23 * u; y < top + 82 * u; y += Math.max(1, u * 0.5f)) {
			float k = (y - (top + 23 * u)) / (59 * u);
			float half = (k < 0.6f ? 31 - k * 25 : 16 + (k - 0.6f) * 12) * u;
			int band = (int) ((y - top) / (6 * u)) % 2 == 0 ? plate : plate2;
			g.fill((int) (cx - half), (int) y, (int) (cx + half), (int) (y + Math.max(1, u * 0.5f)) + 1, band);
		}
		for (int i = 0; i < 9; i++) {
			float y = top + (29 + i * 6) * u;
			float k = (y - (top + 23 * u)) / (59 * u);
			float half = (k < 0.6f ? 31 - k * 25 : 16 + (k - 0.6f) * 12) * u;
			g.fill((int) (cx - half * 0.9f), (int) y, (int) (cx + half * 0.9f), (int) (y + Math.max(1, u * 0.35f)), argb(glow * 0.55f, 0xff5a14));
		}
		// pauldrons
		for (int side = -1; side <= 1; side += 2) {
			float pcx = cx + side * 32 * u, pcy = top + 28 * u;
			for (float dy = -9 * u; dy <= 9 * u; dy += Math.max(1, u * 0.5f)) {
				float half = (float) Math.sqrt(Math.max(0, 1 - (dy * dy) / (81 * u * u))) * 15 * u;
				g.fill((int) (pcx - half), (int) (pcy + dy), (int) (pcx + half), (int) (pcy + dy + Math.max(1, u * 0.5f)) + 1, dy < -3 * u ? edge : plate);
			}
			ring(g, pcx, pcy, 4 * u, u * 0.35f, argb(glow * 0.9f, 0xffa040)); // cosmic sigil
		}
		// gauntlets drawn in front of the torso so the raised hands cup the forming world
		for (int side = -1; side <= 1; side += 2) {
			float hx = cx + side * (42 - raise * 26) * u, hy = top + (78 - raise * 34) * u;
			g.fill((int) (hx - 6 * u), (int) (hy - 4 * u), (int) (hx + 6 * u), (int) (hy + 5 * u), plate);
			g.fill((int) (hx - 6 * u), (int) (hy - 4 * u), (int) (hx + 6 * u), (int) (hy - 3 * u), edge);
			for (int f = 0; f < 4; f++) g.fill((int) (hx - 5.5f * u + f * 3 * u), (int) (hy + 5 * u), (int) (hx - 4 * u + f * 3 * u), (int) (hy + 9 * u), plate2);
			if (raise > 0.4f) g.fill((int) (hx - 3 * u), (int) (hy - 1 * u), (int) (hx + 3 * u), (int) (hy + 2 * u), argb(glow * raise, 0xff7a24));
		}
		// energy fractures across the chest
		line(g, cx - 20 * u, top + 32 * u, cx - 5 * u, top + 50 * u, u * 0.7f, argb(glow, 0xff5a14));
		line(g, cx + 21 * u, top + 35 * u, cx + 6 * u, top + 54 * u, u * 0.7f, argb(glow, 0xff7a1e));
		line(g, cx - 5 * u, top + 50 * u, cx + 6 * u, top + 54 * u, u * 0.6f, argb(glow, 0xffb040));
		ring(g, cx, top + 41 * u, 6.5f * u, u * 0.45f, argb(appear * 0.85f, 0xd08a40));
		ring(g, cx, top + 41 * u, 3 * u, u * 0.45f, argb(glow, 0xff9a3a));
		// neck + helmet
		g.fill((int) (cx - 5 * u), (int) (top + 18 * u), (int) (cx + 5 * u), (int) (top + 25 * u), armor);
		for (float y = top; y < top + 21 * u; y += Math.max(1, u * 0.5f)) {
			float k = (y - top) / (21 * u);
			float half = (k < 0.45f ? 6 + k * 8 : 9.6f - (k - 0.45f) * 6) * u;
			g.fill((int) (cx - half), (int) y, (int) (cx + half), (int) (y + Math.max(1, u * 0.5f)) + 1, k < 0.15f ? edge : armor);
		}
		g.fill((int) (cx - 1.2f * u), (int) (top - 7 * u), (int) (cx + 1.2f * u), (int) (top + 3 * u), edge); // crest
		g.fill((int) (cx - 0.6f * u), (int) (top + 3 * u), (int) (cx + 0.6f * u), (int) (top + 19 * u), plate); // face ridge
		// six eyes: three down each side of the face, igniting one after another
		for (int i = 0; i < 6; i++) {
			float on = smooth(4 + i * 1.3f, 5 + i * 1.3f, t) * alpha;
			if (on <= 0) continue;
			int side = i % 2 == 0 ? -1 : 1;
			int row = i / 2;
			float ex = cx + side * (4.2f + row * 0.6f) * u, ey = top + (5.5f + row * 4.5f) * u;
			float pulse = 0.8f + 0.2f * (float) Math.sin(t * 3 + i);
			if (!light) g.fill((int) (ex - 2.6f * u), (int) (ey - 1.4f * u), (int) (ex + 2.6f * u), (int) (ey + 1.4f * u), argb(on * 0.22f * pulse, 0xff5a1e));
			g.fill((int) (ex - 1.6f * u), (int) (ey - 0.6f * u), (int) (ex + 1.6f * u), (int) (ey + 0.6f * u), argb(on * pulse, 0xff8a2a));
		}
		// the lower body dissolves into the void
		for (int i = 0; i < 24; i++) {
			float y0 = top + (64 + i * 1.5f) * u;
			g.fill(0, (int) y0, w, (int) (y0 + 1.5f * u) + 1, argb(i / 24f * alpha, 0x02030a));
		}
	}

	private void line(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float thick, int color) {
		float len = (float) Math.hypot(x1 - x0, y1 - y0);
		int steps = Math.max(1, (int) (len / Math.max(1, thick * 0.6f)));
		int r = Math.max(1, (int) (thick / 2));
		for (int i = 0; i <= steps; i++) {
			int x = (int) (x0 + (x1 - x0) * i / steps), y = (int) (y0 + (y1 - y0) * i / steps);
			g.fill(x - r, y - r, x + r, y + r, color);
		}
	}

	private void ring(GuiGraphicsExtractor g, float cx, float cy, float rad, float thick, int color) {
		int n = Math.max(12, (int) (rad * 2));
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n;
			int x = (int) (cx + Math.cos(a) * rad), y = (int) (cy + Math.sin(a) * rad);
			int r = Math.max(1, (int) thick);
			g.fill(x - r, y - r, x + r, y + r, color);
		}
	}

	private void drawParticles(GuiGraphicsExtractor g, float t, int w, int h) {
		float local = t - (S1 + 4);
		float fade = 1 - smooth(S1 + 18, S1 + 22, t);
		int cx = w / 2, cy = (int) (h * 0.52f);
		for (float[] p : particles) {
			float phase = (local * 0.35f + p[2]) % 1f;
			float rad = (1 - phase) * p[1] * h * 0.45f;
			double ang = p[0] + phase * 7 + local * 0.4f;
			int x = (int) (cx + Math.cos(ang) * rad), y = (int) (cy + Math.sin(ang) * rad * 0.6f);
			int c = argb(fade * (0.4f + 0.6f * phase), p[3] > 0.5f ? 0xffa040 : 0xc0d8ff);
			g.fill(x, y, x + 1 + (p[3] > 0.8f ? 1 : 0), y + 1, c);
		}
	}

	private void drawPlanetScene(GuiGraphicsExtractor g, float t, int w, int h, float alpha) {
		if (alpha <= 0) return;
		float form = smooth(S1 + 8, S1 + 20, t);
		float ocean = smooth(S2 + 1, S2 + 9, t), clouds = smooth(S2 + 5, S2 + 14, t), veg = smooth(S2 + 10, S3 - 2, t);
		float civ = smooth(S3 + 2, S4 - 2, t);
		float night = smooth(S3, S3 + 6, t) * (1 - smooth(S4 + 2, S4 + 8, t));
		float descend = smooth(S4 + 2, END - 6, t);
		float baseR = Math.min(w, h) * 0.30f * form;
		float rad = baseR * (1 + descend * descend * 9);
		float rot = (float) (-t * 12 % 360);
		double cLon = targetLon + (1 - smooth(S4, S4 + 10, t)) * (rot + 140);
		double cLat = 20 + (targetLat - 20) * smooth(S4, S4 + 10, t);
		float cy = h * (0.52f - 0.02f * descend);
		drawPlanet(g, w / 2f, cy, rad, cLat, cLon, form, ocean, clouds, veg, civ, night, t, alpha * (0.2f + 0.8f * form));
	}

	private void drawPlanet(GuiGraphicsExtractor g, float cx, float cy, float rad, double lat0, double lon0, float form, float ocean, float clouds, float veg, float civ, float night, float t, float alpha) {
		if (rad < 2) return;
		int cell = light ? 5 : 3;
		if (rad > 400) cell = light ? 8 : 5;
		double phi0 = Math.toRadians(lat0);
		double sp = Math.sin(phi0), cp = Math.cos(phi0);
		float sunX = -0.62f + night * 1.1f, sunY = 0.28f, sunZ = 0.73f;
		float sl = (float) Math.sqrt(sunX * sunX + sunY * sunY + sunZ * sunZ);
		int x0 = (int) Math.max(0, cx - rad), x1 = (int) Math.min(width, cx + rad);
		int y0 = (int) Math.max(0, cy - rad), y1 = (int) Math.min(height, cy + rad);
		// atmosphere halo
		if (ocean > 0 && !light) ring(g, cx, cy, rad + 2, 1.5f, argb(alpha * 0.45f * ocean, 0x6fb4ff));
		for (int sy = y0; sy < y1; sy += cell) {
			for (int sx = x0; sx < x1; sx += cell) {
				double nx = (sx + cell / 2.0 - cx) / rad, ny = (sy + cell / 2.0 - cy) / rad;
				double rho2 = nx * nx + ny * ny;
				if (rho2 > 1) continue;
				double rho = Math.sqrt(rho2), c = Math.asin(Math.min(1, rho));
				double sc = Math.sin(c), cc = Math.cos(c);
				double lat, lon;
				if (rho < 1e-9) {
					lat = lat0;
					lon = lon0;
				} else {
					lat = Math.toDegrees(Math.asin(cc * sp + (-ny) * sc * cp / rho));
					lon = lon0 + Math.toDegrees(Math.atan2(nx * sc, rho * cc * cp - (-ny) * sc * sp));
				}
				lon = ((lon + 540) % 360) - 180;
				float landF = EarthMask.land(lat, lon);
				boolean land = landF > 0.5f;
				double nz = Math.sqrt(1 - rho2);
				float lit = (float) ((nx * sunX - ny * sunY + nz * sunZ) / sl);
				float light01 = Math.max(0.08f, lit);
				double al = Math.abs(lat);
				int rock = mix(0x3a3230, 0x6b5a48, (float) noise(lat * 0.2, lon * 0.2, 0));
				int color;
				if (land) {
					int biome = al > 66 ? 0xe8eef2 : (al > 15 && al < 35 ? mix(0x6f8a3a, 0xc8a868, 0.65f) : (al < 15 ? 0x2f7a2e : 0x4f8a3a));
					color = mix(rock, biome, veg);
				} else {
					int sea = al > 70 ? 0xcfe3ef : 0x123d7a;
					color = ocean > 0 ? mix(mix(rock, 0x1a1418, 0.5f), sea, ocean) : mix(rock, 0x1a1418, 0.4f);
				}
				if (form < 1) color = mix(0x5a3a2a, color, form);
				color = shade(color, light01 * 1.15f);
				if (clouds > 0) {
					double cn = noise(lat * 0.11 + t * 0.03, lon * 0.06 - t * 0.05, 3);
					if (cn > 0.62) color = mix(color, shade(0xffffff, light01), (float) ((cn - 0.62) / 0.38 * clouds * 0.85));
				}
				g.fill(sx, sy, sx + cell, sy + cell, argb(alpha, color));
				// city lights on the night side (illustrative: lights grow on land over the montage)
				if (land && civ > 0 && lit < 0.15f && al < 70) {
					double cn = noise(lat * 1.7, lon * 1.7, 9);
					if (cn > 1 - civ * 0.45) g.fill(sx + cell / 2, sy + cell / 2, sx + cell / 2 + 1, sy + cell / 2 + 1, argb(alpha * civ, 0xffd27a));
				}
			}
		}
	}

	/** Cheap deterministic value noise in [0,1]. */
	private static double noise(double x, double y, int seed) {
		int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
		double fx = x - xi, fy = y - yi;
		double a = hash(xi, yi, seed), b = hash(xi + 1, yi, seed), c = hash(xi, yi + 1, seed), d = hash(xi + 1, yi + 1, seed);
		fx = fx * fx * (3 - 2 * fx);
		fy = fy * fy * (3 - 2 * fy);
		return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy;
	}

	private static double hash(int x, int y, int s) {
		long h = x * 374761393L + y * 668265263L + s * 2147483647L;
		h = (h ^ (h >>> 13)) * 1274126177L;
		return ((h ^ (h >>> 16)) & 0xffffff) / (double) 0xffffff;
	}

	private void drawTitles(GuiGraphicsExtractor g, float t, int w, int h) {
		float a = smooth(END - 16, END - 13, t) * (1 - smooth(END - 4, END - 1, t));
		if (a <= 0.02f) return;
		g.pose().pushMatrix();
		g.pose().translate(w / 2f, h * 0.30f);
		g.pose().scale(3.0f);
		g.centeredText(this.font, "EARTH 2026", 0, 0, argb(a, 0xffffff));
		g.pose().popMatrix();
		g.centeredText(this.font, "A ZMF OMNIVERSE", w / 2, (int) (h * 0.30f) + 34, argb(a, 0xffb060));
		g.centeredText(this.font, "THE CREATION OF EARTH", w / 2, (int) (h * 0.30f) + 48, argb(a * 0.9f, 0xd8e4ff));
	}

	private void drawSubtitles(GuiGraphicsExtractor g, float t, int w, int h) {
		for (String[] s : SUBS) {
			float a = Float.parseFloat(s[0]), b = Float.parseFloat(s[1]);
			if (t < a || t > b) continue;
			float alpha = smooth(a, a + 0.8f, t) * (1 - smooth(b - 0.8f, b, t));
			int tw = this.font.width(s[2]);
			g.fill(w / 2 - tw / 2 - 6, h - 26, w / 2 + tw / 2 + 6, h - 12, argb(alpha * 0.45f, 0x000000));
			g.centeredText(this.font, s[2], w / 2, h - 23, argb(alpha, 0xf0f0f0));
		}
	}
}
