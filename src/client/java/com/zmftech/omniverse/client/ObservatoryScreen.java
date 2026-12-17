package com.zmftech.omniverse.client;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import com.zmftech.omniverse.core.sky.Astronomy;
import com.zmftech.omniverse.core.util.Json;

/**
 * The real sky above your real position, at the real time (or any time you step to): 116 brightest named stars
 * (Hipparcos positions via PyEphem's catalogue), the Sun, the Moon with its real phase, and Mercury, Venus, Mars,
 * Jupiter and Saturn from JPL orbital elements. All-sky dome: zenith in the centre, horizon on the rim, north up.
 */
public class ObservatoryScreen extends Screen {
	private record Star(String name, double ra, double dec, double mag) {
	}

	private static List<Star> stars;
	private long offsetMinutes = 0;
	private boolean labels = true;

	public ObservatoryScreen() {
		super(Component.literal("Observatory"));
	}

	static List<Star> stars() {
		if (stars != null) return stars;
		List<Star> l = new ArrayList<>();
		try (InputStream in = ObservatoryScreen.class.getResourceAsStream("/assets/zmf_omniverse/sky/bright_stars.json")) {
			if (in != null) {
				for (Object o : Json.arr(Json.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8)))) {
					List<Object> r = Json.arr(o);
					l.add(new Star(Json.str(r.get(0), "?"), Json.num(r.get(1), 0), Json.num(r.get(2), 0), Json.num(r.get(3), 5)));
				}
			}
		} catch (Exception ignored) {
		}
		return stars = l;
	}

	@Override
	protected void init() {
		int y = this.height - 26;
		addRenderableWidget(Button.builder(Component.literal("-1 day"), b -> offsetMinutes -= 1440).pos(6, y).size(54, 20).build());
		addRenderableWidget(Button.builder(Component.literal("-1 h"), b -> offsetMinutes -= 60).pos(62, y).size(44, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Now"), b -> offsetMinutes = 0).pos(108, y).size(44, 20).build());
		addRenderableWidget(Button.builder(Component.literal("+1 h"), b -> offsetMinutes += 60).pos(154, y).size(44, 20).build());
		addRenderableWidget(Button.builder(Component.literal("+1 day"), b -> offsetMinutes += 1440).pos(200, y).size(54, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Labels"), b -> labels = !labels).pos(256, y).size(54, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).pos(this.width - 60, y).size(54, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		double[] here = ClientGeo.playerGeo();
		double lat = here == null ? 43.2237 : here[0], lon = here == null ? -77.1864 : here[1];
		Instant t = Instant.now().plusSeconds(offsetMinutes * 60);
		double jd = Astronomy.julianDay(t);
		int w = this.width, h = this.height;
		float cx = w / 2f, cy = (h - 30) / 2f + 4, R = Math.min(w, h - 40) * 0.46f;
		double[] sunH = horiz(Astronomy.sun(jd), lat, lon, jd);
		float day = (float) Math.max(0, Math.min(1, (sunH[0] + 12) / 18));
		int sky = mix(0x02040c, 0x3d6fb0, day);
		g.fill(0, 0, w, h, 0xff000000);
		for (int yy = (int) (cy - R); yy < cy + R; yy += 2) {
			double dy = (yy - cy) / R, half = Math.sqrt(Math.max(0, 1 - dy * dy)) * R;
			g.fill((int) (cx - half), yy, (int) (cx + half), yy + 2, 0xff000000 | sky);
		}
		g.centeredText(this.font, "N", (int) cx, (int) (cy - R) - 10, 0xffff8080);
		g.centeredText(this.font, "S", (int) cx, (int) (cy + R) + 2, 0xffd0d0d0);
		g.text(this.font, "E", (int) (cx - R) - 10, (int) cy - 4, 0xffd0d0d0);
		g.text(this.font, "W", (int) (cx + R) + 4, (int) cy - 4, 0xffd0d0d0);
		for (Star s : stars()) {
			double[] a = Astronomy.horizontal(s.ra(), s.dec(), lat, lon, jd);
			float[] p = dome(a, cx, cy, R);
			if (p == null) continue;
			float vis = (float) Math.max(0, 1 - day * 1.4) * (float) Math.max(0.25, Math.min(1, (3.5 - s.mag()) / 3));
			if (vis <= 0.03f) continue;
			int size = s.mag() < 0.5 ? 2 : 1;
			g.fill((int) p[0], (int) p[1], (int) p[0] + size, (int) p[1] + size, argb(vis, 0xf2f4ff));
			if (labels && s.mag() < 1.3) g.text(this.font, s.name(), (int) p[0] + 3, (int) p[1] - 3, argb(vis * 0.7f, 0x9fb4d8));
		}
		for (int i = 0; i < Astronomy.PLANETS.length; i++) {
			float[] p = dome(horiz(Astronomy.planet(i, jd), lat, lon, jd), cx, cy, R);
			if (p == null) continue;
			g.fill((int) p[0] - 1, (int) p[1] - 1, (int) p[0] + 2, (int) p[1] + 2, 0xffffe3a0);
			if (labels) g.text(this.font, Astronomy.PLANETS[i], (int) p[0] + 4, (int) p[1] - 3, 0xffffd890);
		}
		float[] sp = dome(sunH, cx, cy, R);
		if (sp != null) {
			disc(g, sp[0], sp[1], 6, 0xffffe060);
			if (labels) g.text(this.font, "Sun", (int) sp[0] + 8, (int) sp[1] - 3, 0xffffe060);
		}
		float[] mp = dome(horiz(Astronomy.moon(jd), lat, lon, jd), cx, cy, R);
		double ill = Astronomy.moonIllumination(t), age = Astronomy.moonAge(t);
		if (mp != null) {
			drawMoon(g, mp[0], mp[1], 7, ill, age < Astronomy.SYNODIC_MONTH / 2);
			if (labels) g.text(this.font, "Moon", (int) mp[0] + 9, (int) mp[1] - 3, 0xffe0e0e0);
		}
		ZonedDateTime local = ZonedDateTime.ofInstant(t, ZoneId.systemDefault());
		g.text(this.font, String.format(Locale.ROOT, "Sky over %.4f, %.4f  |  %s", lat, lon, local.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm z"))), 6, 6, 0xffffffff);
		g.text(this.font, String.format(Locale.ROOT, "Moon: %.0f%% lit, %.1f days old  |  Sun altitude %.1f deg", ill * 100, age, sunH[0]), 6, 18, 0xffd0d8e8);
		g.text(this.font, "Real positions: 116 brightest stars, Sun, Moon (~1 deg), 5 planets (JPL elements). Fainter stars not shown.", 6, h - 40, 0xff808890);
		super.extractRenderState(g);
	}

	static double[] horiz(double[] radec, double lat, double lon, double jd) {
		return Astronomy.horizontal(radec[0], radec[1], lat, lon, jd);
	}

	/** Zenith-centred azimuthal projection; north up, east to the left (as seen looking up). */
	static float[] dome(double[] altAz, float cx, float cy, float R) {
		if (altAz[0] < 0) return null;
		double r = (90 - altAz[0]) / 90 * R, az = Math.toRadians(altAz[1]);
		return new float[] {(float) (cx - Math.sin(az) * r), (float) (cy - Math.cos(az) * r)};
	}

	static void disc(GuiGraphicsExtractor g, float x, float y, int r, int c) {
		for (int dy = -r; dy <= r; dy++) {
			int half = (int) Math.sqrt(r * r - dy * dy);
			g.fill((int) x - half, (int) y + dy, (int) x + half + 1, (int) y + dy + 1, c);
		}
	}

	/** Moon disc with the terminator placed from the real illuminated fraction. */
	static void drawMoon(GuiGraphicsExtractor g, float x, float y, int r, double ill, boolean waxing) {
		disc(g, x, y, r, 0xff2a2a30);
		for (int dy = -r; dy <= r; dy++) {
			double half = Math.sqrt(r * r - dy * dy);
			double term = half * (1 - 2 * ill);
			int x0, x1;
			if (waxing) {
				x0 = (int) (x + term);
				x1 = (int) (x + half);
			} else {
				x0 = (int) (x - half);
				x1 = (int) (x - term);
			}
			if (x1 > x0) g.fill(x0, (int) y + dy, x1 + 1, (int) y + dy + 1, 0xffe6e4dc);
		}
	}

	static int mix(int a, int b, float t) {
		int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t), gg = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t), bb = (int) ((a & 255) * (1 - t) + (b & 255) * t);
		return (r << 16) | (gg << 8) | bb;
	}

	static int argb(float a, int rgb) {
		return ((int) (Math.max(0, Math.min(1, a)) * 255) << 24) | (rgb & 0xffffff);
	}
}
