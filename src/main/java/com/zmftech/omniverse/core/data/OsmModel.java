package com.zmftech.omniverse.core.data;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Plain geographic features (lat/lon) extracted from OpenStreetMap. */
public final class OsmModel {
	private OsmModel() {
	}

	public enum Kind {
		BUILDING, WATER_AREA, LANDCOVER, ROAD, RAIL, WATERWAY, RUNWAY, PAVED_AREA
	}

	/** A polyline or polygon ring in lat/lon. */
	public record Ring(double[] lat, double[] lon) {
		public int size() {
			return lat.length;
		}

		public boolean closed() {
			int n = lat.length;
			return n >= 4 && lat[0] == lat[n - 1] && lon[0] == lon[n - 1];
		}
	}

	/**
	 * A mapped feature. Areas carry outer and inner rings; lines carry a single ring in {@code outer}.
	 * {@code id} is the OSM id with the type folded in (ways positive, relations negative).
	 */
	public static final class Feature {
		public final long id;
		public final Kind kind;
		public final Map<String, String> tags;
		public final List<Ring> outer = new ArrayList<>();
		public final List<Ring> inner = new ArrayList<>();
		public final boolean area;

		public Feature(long id, Kind kind, Map<String, String> tags, boolean area) {
			this.id = id;
			this.kind = kind;
			this.tags = tags;
			this.area = area;
		}

		public String tag(String k) {
			return tags.get(k);
		}

		/** {south, west, north, east}. */
		public double[] bounds() {
			double s = 90, w = 180, n = -90, e = -180;
			for (Ring r : outer) {
				for (int i = 0; i < r.size(); i++) {
					s = Math.min(s, r.lat()[i]);
					n = Math.max(n, r.lat()[i]);
					w = Math.min(w, r.lon()[i]);
					e = Math.max(e, r.lon()[i]);
				}
			}
			return new double[] {s, w, n, e};
		}
	}

	public static final class Tile {
		public final int z, x, y;
		public final List<Feature> features = new ArrayList<>();
		/** Relation ids whose geometry must be fetched/loaded separately (large multipolygons). */
		public final List<Long> pendingRelations = new ArrayList<>();
		/** Mapped points of interest (shops, schools, churches ...) — real OSM businesses/places. */
		public final List<Poi> pois = new ArrayList<>();

		public Tile(int z, int x, int y) {
			this.z = z;
			this.x = x;
			this.y = y;
		}
	}

	/** A mapped point of interest. {@code cls}/{@code subclass} follow the OpenMapTiles poi layer (subclass = raw OSM value). */
	public record Poi(double lat, double lon, String cls, String subclass, String name) {
	}
}
