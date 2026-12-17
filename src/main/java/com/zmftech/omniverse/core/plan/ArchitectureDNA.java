package com.zmftech.omniverse.core.plan;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.zmftech.omniverse.core.data.OsmModel;
import com.zmftech.omniverse.core.data.OsmModel.Feature;
import com.zmftech.omniverse.core.data.OsmModel.Kind;
import com.zmftech.omniverse.core.data.OsmModel.Poi;
import com.zmftech.omniverse.core.data.OsmModel.Ring;

/**
 * ZMF ArchitectureDNA Reality V2 — building typing and interior planning.
 *
 * <p>OpenMapTiles building polygons carry only heights, so building <em>use</em> comes from mapped points of
 * interest that fall inside the footprint (a real OSM school, church, shop ...). Footprints with no POI are
 * classified by size as an <em>estimate</em> and tagged {@code zmf:estimated=yes}. Interiors are always
 * procedural: they never claim to reproduce a real private interior.
 */
public final class ArchitectureDNA {
	private ArchitectureDNA() {
	}

	/** Room types used by the interior planner. */
	public enum Room {
		BEDROOM, LIVING, KITCHEN, BATHROOM, DINING, OFFICE, CLASSROOM, RETAIL, RESTAURANT, STORAGE, WORSHIP, WARD, HALL
	}

	/** Maps an OpenMapTiles poi class / OSM subclass to an OSM-style building value. */
	public static String buildingFor(Poi p) {
		String c = p.cls() == null ? "" : p.cls(), s = p.subclass() == null ? "" : p.subclass();
		return switch (s) {
			case "school", "kindergarten" -> "school";
			case "university", "college" -> "university";
			case "hospital", "clinic", "doctors" -> "hospital";
			case "place_of_worship" -> "church";
			case "cinema", "theatre" -> "cinema";
			case "townhall", "courthouse", "police", "fire_station", "post_office", "library" -> "government";
			case "restaurant", "fast_food", "cafe", "bar", "pub", "ice_cream" -> "restaurant";
			case "supermarket", "convenience", "grocery", "greengrocer", "bakery", "butcher" -> "grocery";
			case "garden_centre", "florist" -> "garden_centre";
			case "hotel", "motel", "hostel" -> "hotel";
			case "warehouse" -> "warehouse";
			case "farm" -> "farm";
			default -> switch (c) {
				case "shop", "grocery", "clothing_store", "hardware", "furniture", "books", "jewelry", "gift", "mall", "department_store" -> "retail";
				case "school", "college" -> "school";
				case "hospital" -> "hospital";
				case "place_of_worship" -> "church";
				case "restaurant", "fast_food", "cafe", "bar", "beer" -> "restaurant";
				case "town_hall", "library", "police", "post" -> "government";
				case "cinema", "theatre" -> "cinema";
				case "lodging" -> "hotel";
				default -> null;
			};
		};
	}

	/** Gives every building polygon a type: from a contained POI (verified) or from its size (estimated). */
	public static void enrich(OsmModel.Tile tile) {
		for (Feature f : tile.features) {
			if (f.kind != Kind.BUILDING || f.outer.isEmpty()) continue;
			Map<String, String> t = f.tags;
			Ring r = f.outer.get(0);
			Poi hit = null;
			for (Poi p : tile.pois) {
				if (buildingFor(p) != null && contains(r, p.lat(), p.lon())) {
					hit = p;
					break;
				}
			}
			try {
				if (hit != null) {
					t.put("building", buildingFor(hit));
					if (!hit.name().isEmpty()) t.put("name", hit.name());
					t.put("zmf:poi", hit.cls() + "/" + hit.subclass());
				} else if ("yes".equals(t.get("building"))) {
					double area = areaM2(r);
					double h = parse(t.get("height"));
					String est = area < 40 ? "shed" : area < 350 && (Double.isNaN(h) || h <= 12) ? "house" : area < 900 && (Double.isNaN(h) || h <= 20) ? "apartments" : area > 4000 && (Double.isNaN(h) || h <= 16) ? "warehouse" : "commercial";
					t.put("building", est);
					t.put("zmf:estimated", "yes");
				}
				t.put("zmf:area_m2", String.format(Locale.ROOT, "%.0f", areaM2(r)));
			} catch (UnsupportedOperationException ignored) {
			}
		}
	}

	static double parse(String s) {
		try {
			return s == null ? Double.NaN : Double.parseDouble(s);
		} catch (NumberFormatException e) {
			return Double.NaN;
		}
	}

	public static boolean contains(Ring r, double lat, double lon) {
		boolean in = false;
		double[] y = r.lat(), x = r.lon();
		for (int i = 0, j = y.length - 1; i < y.length; j = i++) {
			if ((y[i] > lat) != (y[j] > lat) && lon < (x[j] - x[i]) * (lat - y[i]) / (y[j] - y[i]) + x[i]) in = !in;
		}
		return in;
	}

	/** Planar footprint area in square metres (equirectangular, fine at building scale). */
	public static double areaM2(Ring r) {
		double[] la = r.lat(), lo = r.lon();
		double k = Math.cos(Math.toRadians(la[0])) * 111_320.0, a = 0;
		for (int i = 0, j = la.length - 1; i < la.length; j = i++) a += (lo[j] * k) * (la[i] * 110_574.0) - (lo[i] * k) * (la[j] * 110_574.0);
		return Math.abs(a / 2);
	}

	/** Which room a 4x4-block cell on a given floor of a building becomes. Deterministic. */
	public static Room room(String building, int floor, int cellX, int cellZ, long seed) {
		long h = mix(seed ^ (cellX * 0x9E3779B97F4A7C15L) ^ (cellZ * 0xC2B2AE3D27D4EB4FL) ^ (floor * 0x165667B19E3779F9L));
		int v = (int) Math.floorMod(h, 100);
		String b = building == null ? "yes" : building;
		switch (b) {
			case "house", "detached", "semidetached_house", "terrace", "bungalow", "farm", "cabin", "residential", "apartments", "dormitory" -> {
				if (floor == 0) return v < 35 ? Room.LIVING : v < 65 ? Room.KITCHEN : v < 80 ? Room.DINING : v < 90 ? Room.BATHROOM : Room.STORAGE;
				return v < 60 ? Room.BEDROOM : v < 80 ? Room.BATHROOM : v < 92 ? Room.OFFICE : Room.STORAGE;
			}
			case "school", "university", "college" -> {
				return v < 70 ? Room.CLASSROOM : v < 85 ? Room.OFFICE : v < 95 ? Room.HALL : Room.STORAGE;
			}
			case "retail", "grocery", "garden_centre", "commercial" -> {
				if (floor == 0) return v < 85 ? Room.RETAIL : Room.STORAGE;
				return v < 70 ? Room.OFFICE : Room.STORAGE;
			}
			case "restaurant" -> {
				return floor == 0 ? (v < 70 ? Room.RESTAURANT : v < 90 ? Room.KITCHEN : Room.STORAGE) : Room.OFFICE;
			}
			case "church", "cathedral", "chapel" -> {
				return Room.WORSHIP;
			}
			case "hospital" -> {
				return v < 70 ? Room.WARD : Room.OFFICE;
			}
			case "warehouse", "industrial", "shed", "hangar" -> {
				return Room.STORAGE;
			}
			case "hotel" -> {
				return floor == 0 ? Room.HALL : v < 75 ? Room.BEDROOM : Room.BATHROOM;
			}
			default -> {
				return v < 70 ? Room.OFFICE : v < 85 ? Room.HALL : Room.STORAGE;
			}
		}
	}

	/** The furniture material (or AIR) for one interior block. {@code lx,lz} are positions inside the 4x4 room cell. */
	public static int furniture(Room room, int lx, int lz, long h) {
		int v = (int) Math.floorMod(mix(h), 100);
		boolean edge = lx == 0 || lz == 0;
		return switch (room) {
			case BEDROOM -> lx == 1 && lz == 1 ? Mat.RED_BED_BLOCK : edge && v < 25 ? Mat.BOOKSHELF : lx == 2 && lz == 2 ? Mat.WHITE_CARPET : Mat.AIR;
			case LIVING -> lx == 2 && lz == 1 ? Mat.CHAIR : lx == 1 && lz == 2 ? Mat.RED_CARPET : edge && v < 12 ? Mat.FLOWER_POT : edge && v < 22 ? Mat.BOOKSHELF : Mat.AIR;
			case KITCHEN -> lz == 0 ? (lx == 1 ? Mat.STOVE : lx == 2 ? Mat.COUNTER : Mat.CUPBOARD) : Mat.AIR;
			case DINING -> lx == 1 && lz == 1 ? Mat.TABLE : (lx == 1 && lz == 2) || (lx == 2 && lz == 1) ? Mat.CHAIR : Mat.AIR;
			case BATHROOM -> lx == 1 && lz == 0 ? Mat.BATHTUB : lx == 2 && lz == 0 ? Mat.WHITE_CARPET : Mat.AIR;
			case OFFICE -> lx == 1 && lz == 1 ? Mat.TABLE : lx == 1 && lz == 2 ? Mat.CHAIR : edge && v < 30 ? Mat.BOOKSHELF : Mat.AIR;
			case CLASSROOM -> (lx & 1) == 1 && lz == 1 ? Mat.TABLE : (lx & 1) == 1 && lz == 2 ? Mat.CHAIR : lz == 0 && v < 30 ? Mat.BOOKSHELF : Mat.AIR;
			case RETAIL -> lz == 1 ? (v < 50 ? Mat.CUPBOARD : Mat.SHELF) : Mat.AIR;
			case RESTAURANT -> lx == 1 && lz == 1 ? Mat.TABLE : lx == 1 && lz == 2 || lx == 2 && lz == 1 ? Mat.CHAIR : Mat.AIR;
			case STORAGE -> edge && v < 55 ? Mat.CUPBOARD : Mat.AIR;
			case WORSHIP -> lz == 2 && lx != 0 ? Mat.CHAIR : Mat.AIR;
			case WARD -> lx == 1 && lz == 1 ? Mat.WHITE_BED_BLOCK : lx == 2 && lz == 1 ? Mat.CUPBOARD : Mat.AIR;
			case HALL -> edge && v < 10 ? Mat.FLOWER_POT : Mat.AIR;
		};
	}

	static long mix(long z) {
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	/** All room values that a building type can produce (for tests/docs). */
	public static List<Room> roomsFor(String building) {
		java.util.EnumSet<Room> s = java.util.EnumSet.noneOf(Room.class);
		for (int f = 0; f < 3; f++) for (int x = 0; x < 40; x++) s.add(room(building, f, x, x * 7, 99));
		return List.copyOf(s);
	}
}
