package com.zmftech.omniverse.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import com.zmftech.omniverse.core.data.OsmTileService;
import com.zmftech.omniverse.core.geo.GeoAddress;
import com.zmftech.omniverse.core.geo.Geocoder;
import com.zmftech.omniverse.core.geo.Landmarks;
import com.zmftech.omniverse.core.geo.VerticalScale;
import com.zmftech.omniverse.core.geo.WebMercator;
import com.zmftech.omniverse.mc.EarthChunkGenerator;
import com.zmftech.omniverse.mc.Omniverse;

/**
 * Earth Atlas + Geographic Travel + Landmark Directory, all command-free.
 * Search: copy any place name or coordinates (e.g. from a map) and press "Search clipboard".
 * Fine positioning: the coordinate dial (+/- buttons).
 */
public class EarthAtlasScreen extends Screen {
	private static final int PER_PAGE = 8;
	private int page = 0;
	private double selLat = Double.NaN, selLon = Double.NaN;
	private String selLabel = "";
	private String status = "";
	private final List<Landmarks.Landmark> list = new ArrayList<>(Landmarks.ALL);

	public EarthAtlasScreen() {
		super(Component.literal("Earth Atlas"));
		double[] here = ClientGeo.playerGeo();
		if (here != null) {
			selLat = here[0];
			selLon = here[1];
			selLabel = "Current position";
		}
	}

	@Override
	protected void init() {
		int left = 10, top = 34;
		for (int i = 0; i < PER_PAGE; i++) {
			int k = page * PER_PAGE + i;
			if (k >= list.size()) break;
			Landmarks.Landmark l = list.get(k);
			addRenderableWidget(Button.builder(Component.literal(l.name()), b -> select(l)).pos(left, top + i * 22).size(170, 20).build());
		}
		addRenderableWidget(Button.builder(Component.literal("< Prev"), b -> {
			page = Math.max(0, page - 1);
			rebuildWidgets();
		}).pos(left, top + PER_PAGE * 22 + 2).size(82, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Next >"), b -> {
			page = Math.min((list.size() - 1) / PER_PAGE, page + 1);
			rebuildWidgets();
		}).pos(left + 88, top + PER_PAGE * 22 + 2).size(82, 20).build());

		int rx = this.width - 214;
		addRenderableWidget(Button.builder(Component.literal("Search clipboard (place or lat, lon)"), b -> searchClipboard()).pos(rx, top).size(204, 20).build());
		String[] labels = {"Lat +1", "Lat +0.01", "Lat -0.01", "Lat -1", "Lon -1", "Lon -0.01", "Lon +0.01", "Lon +1"};
		double[][] deltas = {{1, 0}, {0.01, 0}, {-0.01, 0}, {-1, 0}, {0, -1}, {0, -0.01}, {0, 0.01}, {0, 1}};
		for (int i = 0; i < 8; i++) {
			double[] d = deltas[i];
			addRenderableWidget(Button.builder(Component.literal(labels[i]), b -> nudge(d[0], d[1])).pos(rx + (i % 4) * 51, top + 26 + (i / 4) * 22).size(49, 20).build());
		}
		addRenderableWidget(Button.builder(Component.literal("Use my current position"), b -> {
			double[] here = ClientGeo.playerGeo();
			if (here != null) {
				selLat = here[0];
				selLon = here[1];
				selLabel = "Current position";
			}
		}).pos(rx, top + 74).size(204, 20).build());
		addRenderableWidget(Button.builder(Component.literal("TRAVEL to selection"), b -> travel()).pos(rx, top + 98).size(204, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).pos(this.width / 2 - 50, this.height - 26).size(100, 20).build());
	}

	private void nudge(double dLat, double dLon) {
		if (Double.isNaN(selLat)) return;
		selLat = Math.max(-89.9, Math.min(89.9, selLat + dLat));
		selLon = ((selLon + dLon + 540) % 360) - 180;
		selLabel = "Custom coordinates";
	}

	private void select(Landmarks.Landmark l) {
		if (!l.needsGeocode()) {
			selLat = l.lat();
			selLon = l.lon();
			selLabel = l.name();
			status = l.confidence();
			return;
		}
		status = "Looking up " + l.name() + " (OpenStreetMap Nominatim)...";
		Geocoder.search(Omniverse.http(), Omniverse.config().nominatimUrl, l.query()).whenComplete((r, e) -> Minecraft.getInstance().execute(() -> {
			if (r == null) {
				status = "Lookup failed: " + (e == null ? "no result" : rootMsg(e));
				return;
			}
			selLat = r.lat();
			selLon = r.lon();
			selLabel = l.name();
			status = l.confidence();
		}));
	}

	private void searchClipboard() {
		String text = this.minecraft.keyboardHandler.getClipboard();
		if (text == null || text.isBlank()) {
			status = "Clipboard is empty. Copy a place name or 'lat, lon' first.";
			return;
		}
		String q = text.trim();
		if (q.length() > 200) q = q.substring(0, 200);
		final String query = q;
		status = "Searching: " + query;
		Geocoder.search(Omniverse.http(), Omniverse.config().nominatimUrl, query).whenComplete((r, e) -> Minecraft.getInstance().execute(() -> {
			if (r == null) {
				status = "No result for '" + query + "'" + (e == null ? "" : ": " + rootMsg(e));
				return;
			}
			selLat = r.lat();
			selLon = r.lon();
			selLabel = r.label().length() > 60 ? r.label().substring(0, 60) + "..." : r.label();
			status = "Found via " + (Geocoder.parseCoordinates(query) != null ? "coordinates" : "OpenStreetMap Nominatim");
		}));
	}

	private static String rootMsg(Throwable e) {
		while (e.getCause() != null) e = e.getCause();
		return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
	}

	private void travel() {
		if (Double.isNaN(selLat)) {
			status = "Pick a destination first.";
			return;
		}
		if (ClientGeo.generator() == null) {
			status = "Travel needs a singleplayer Omniverse Earth world (v0.1).";
			return;
		}
		double[] here = ClientGeo.playerGeo();
		if (VehicleClient.flying() && here != null) {
			this.minecraft.gui.setScreen(new FlightScreen(here[0], here[1], selLat, selLon, selLabel));
			return;
		}
		ClientGeo.travel(selLat, selLon, selLabel);
		onClose();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		this.extractBackground(g);
		super.extractRenderState(g);
		g.centeredText(this.font, "EARTH ATLAS  -  Geographic Travel  -  Landmark Directory", this.width / 2, 10, 0xffffd890);
		int rx = this.width - 214, y = 34 + 124;
		double[] here = ClientGeo.playerGeo();
		EarthChunkGenerator gen = ClientGeo.generator();
		List<String> lines = new ArrayList<>();
		if (here != null) {
			lines.add(String.format(Locale.ROOT, "You: %.5f, %.5f", here[0], here[1]));
			lines.add(String.format(Locale.ROOT, "Elevation: %.0f m", VerticalScale.toElevation(Minecraft.getInstance().player.getY())));
		} else lines.add("You: (not in a singleplayer Omniverse world)");
		if (!Double.isNaN(selLat)) {
			lines.add("Selected: " + selLabel);
			lines.add(String.format(Locale.ROOT, "%.5f, %.5f", selLat, selLon));
			lines.add("Address q:" + GeoAddress.of(selLat, selLon).region(16) + "...");
			if (gen != null) {
				double[] b = gen.projection().toBlock(selLat, selLon);
				lines.add(String.format(Locale.ROOT, "Block X %.0f  Z %.0f", b[0], b[1]));
				double[] d = gen.projection().distortion(selLat, selLon);
				lines.add(String.format(Locale.ROOT, "N-S scale here: %.3f (1.000 = true)", d[1]));
			}
			int tx = WebMercator.tileX(selLon, OsmTileService.Z), ty = WebMercator.tileY(selLat, OsmTileService.Z);
			boolean cached = Omniverse.osm().isCached(tx, ty);
			lines.add(cached ? "Data: cached locally (0 MB to download)" : "Data: not cached (~0.3-6 MB to download)");
			lines.add("Sources: Terrain Tiles (elev.), OSM (features)");
		}
		for (String s : lines) {
			g.text(this.font, s, rx, y, 0xffe0e0e0);
			y += 11;
		}
		if (!status.isEmpty()) g.centeredText(this.font, status.length() > 110 ? status.substring(0, 110) + "..." : status, this.width / 2, this.height - 40, 0xffffcc66);
		g.centeredText(this.font, "Map data (c) OpenStreetMap contributors (ODbL). Elevation: Terrain Tiles (USGS 3DEP/SRTM/GMTED, NOAA ETOPO1, EU-DEM & others).", this.width / 2, this.height - 52, 0xff909090);
		g.text(this.font, "Page " + (page + 1) + "/" + ((list.size() - 1) / PER_PAGE + 1), 10, 22, 0xffa0a0a0);
	}
}
