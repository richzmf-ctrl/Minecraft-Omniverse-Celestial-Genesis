package com.zmftech.omniverse.client;

import java.util.Locale;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Long-distance flight: a great-circle route drawn over the real Earth (land mask) while the destination
 * is prepared. Time is compressed (a real Rochester-Paris flight takes ~7.5 h); the screen states both.
 */
public class FlightScreen extends Screen {
	private final double lat1, lon1, lat2, lon2;
	private final String label;
	private long last = System.nanoTime();
	private double simulated; // seconds of flight already flown
	private double speedUp;
	private final double realSeconds;
	private boolean done;

	public FlightScreen(double lat1, double lon1, double lat2, double lon2, String label) {
		super(Component.literal("Flight"));
		this.lat1 = lat1;
		this.lon1 = lon1;
		this.lat2 = lat2;
		this.lon2 = lon2;
		this.label = label;
		this.realSeconds = (distanceKm() / 850.0 + 0.5) * 3600.0;
		this.speedUp = switch (com.zmftech.omniverse.mc.Omniverse.config().travelRealism) {
			case REAL_TIME_1_TO_1 -> 1;
			case BALANCED -> 60;
			case FAST -> realSeconds / 20.0;
		};
	}

	@Override
	protected void init() {
		addRenderableWidget(Button.builder(Component.literal("Arrive now >"), b -> arrive()).pos(this.width - 90, 6).size(84, 18).build());
		double[] options = {1, 10, 60, 600};
		for (int i = 0; i < options.length; i++) {
			double o = options[i];
			addRenderableWidget(Button.builder(Component.literal(o == 1 ? "1:1 real time" : "x" + (int) o), b -> speedUp = o).pos(6 + i * 74, 6).size(70, 18).build());
		}
	}

	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		arrive();
	}

	private void arrive() {
		if (done) return;
		done = true;
		ClientGeo.travel(lat2, lon2, label);
		this.minecraft.gui.setScreen(null);
	}

	/** Point at fraction f along the great circle: {lat, lon}. */
	double[] gc(double f) {
		double p1 = Math.toRadians(lat1), l1 = Math.toRadians(lon1), p2 = Math.toRadians(lat2), l2 = Math.toRadians(lon2);
		double d = 2 * Math.asin(Math.sqrt(Math.pow(Math.sin((p2 - p1) / 2), 2) + Math.cos(p1) * Math.cos(p2) * Math.pow(Math.sin((l2 - l1) / 2), 2)));
		if (d < 1e-9) return new double[] {lat1, lon1};
		double a = Math.sin((1 - f) * d) / Math.sin(d), b = Math.sin(f * d) / Math.sin(d);
		double x = a * Math.cos(p1) * Math.cos(l1) + b * Math.cos(p2) * Math.cos(l2);
		double y = a * Math.cos(p1) * Math.sin(l1) + b * Math.cos(p2) * Math.sin(l2);
		double z = a * Math.sin(p1) + b * Math.sin(p2);
		return new double[] {Math.toDegrees(Math.atan2(z, Math.sqrt(x * x + y * y))), Math.toDegrees(Math.atan2(y, x))};
	}

	double distanceKm() {
		double p1 = Math.toRadians(lat1), p2 = Math.toRadians(lat2), dl = Math.toRadians(lon2 - lon1);
		return 6371.0 * 2 * Math.asin(Math.sqrt(Math.pow(Math.sin((p2 - p1) / 2), 2) + Math.cos(p1) * Math.cos(p2) * Math.pow(Math.sin(dl / 2), 2)));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		long now = System.nanoTime();
		simulated += (now - last) / 1e9 * speedUp;
		last = now;
		if (simulated >= realSeconds) {
			arrive();
			return;
		}
		float f = (float) (simulated / realSeconds);
		int w = this.width, h = this.height;
		g.fill(0, 0, w, h, 0xff02030a);
		double[] here = gc(f);
		float cx = w / 2f, cy = h / 2f, rad = Math.min(w, h) * 0.38f;
		double phi0 = Math.toRadians(here[0]), sp = Math.sin(phi0), cp = Math.cos(phi0);
		int cell = 3;
		for (int sy = (int) (cy - rad); sy < cy + rad; sy += cell) {
			for (int sx = (int) (cx - rad); sx < cx + rad; sx += cell) {
				double nx = (sx - cx) / rad, ny = (sy - cy) / rad, r2 = nx * nx + ny * ny;
				if (r2 > 1) continue;
				double rho = Math.sqrt(r2), c = Math.asin(Math.min(1, rho)), sc = Math.sin(c), cc = Math.cos(c);
				double lat = rho < 1e-9 ? here[0] : Math.toDegrees(Math.asin(cc * sp + (-ny) * sc * cp / rho));
				double lon = rho < 1e-9 ? here[1] : here[1] + Math.toDegrees(Math.atan2(nx * sc, rho * cc * cp - (-ny) * sc * sp));
				lon = ((lon + 540) % 360) - 180;
				boolean land = EarthMask.land(lat, lon) > 0.5f;
				float lit = (float) (0.35 + 0.65 * Math.sqrt(1 - r2));
				int col = land ? (Math.abs(lat) > 66 ? 0xe8eef2 : 0x4f8a3a) : 0x123d7a;
				int r = (int) (((col >> 16) & 255) * lit), gg = (int) (((col >> 8) & 255) * lit), b = (int) ((col & 255) * lit);
				g.fill(sx, sy, sx + cell, sy + cell, 0xff000000 | (r << 16) | (gg << 8) | b);
			}
		}
		for (int i = 0; i <= 120; i++) {
			double[] q = gc(i / 120.0);
			double[] s = project(q[0], q[1], here[0], here[1]);
			if (s == null) continue;
			int x = (int) (cx + s[0] * rad), y = (int) (cy + s[1] * rad);
			g.fill(x, y, x + 2, y + 2, i / 120.0 <= f ? 0xffffd27a : 0x80ffffff);
		}
		g.fill((int) cx - 3, (int) cy - 3, (int) cx + 3, (int) cy + 3, 0xffff5a1e);
		double km = distanceKm();
		double realHours = km / 850.0 + 0.5;
		g.centeredText(this.font, "Flight to " + label, w / 2, 10, 0xffffffff);
		double left = (realSeconds - simulated) / speedUp;
		g.centeredText(this.font, String.format(Locale.ROOT, "%.0f km  |  real flight %dh %02dm  |  speed %s  |  %.1f%% flown  |  arrival in %dh %02dm %02ds",
				km, (int) realHours, (int) ((realHours % 1) * 60), speedUp == 1 ? "1:1 REAL TIME" : "x" + (int) speedUp, f * 100,
				(int) (left / 3600), (int) (left % 3600 / 60), (int) (left % 60)), w / 2, h - 30, 0xffd8e4ff);
		g.centeredText(this.font, String.format(Locale.ROOT, "Now over %.2f, %.2f  -  your destination is being prepared", here[0], here[1]), w / 2, h - 18, 0xffa0a0a0);
		super.extractRenderState(g);
	}

	/** Orthographic projection centred on (lat0, lon0); null if on the far side. */
	static double[] project(double lat, double lon, double lat0, double lon0) {
		double p = Math.toRadians(lat), l = Math.toRadians(lon - lon0), p0 = Math.toRadians(lat0);
		double cosc = Math.sin(p0) * Math.sin(p) + Math.cos(p0) * Math.cos(p) * Math.cos(l);
		if (cosc < 0) return null;
		return new double[] {Math.cos(p) * Math.sin(l), -(Math.cos(p0) * Math.sin(p) - Math.sin(p0) * Math.cos(p) * Math.cos(l))};
	}
}
