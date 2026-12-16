package com.zmftech.omniverse.core.geo;

import java.util.List;

/**
 * LandmarkDNA directory (v0.1). Each entry has a persistent id, reference coordinates and published
 * dimensions. IMPORTANT: in v0.1 no landmark has a hand-built blueprint. Every landmark is generated
 * from its real OpenStreetMap footprint + height tags (reconstruction level 1-2), and the directory
 * says so. Entries with {@code query != null} are resolved at runtime via Nominatim rather than
 * from hard-coded coordinates.
 */
public final class Landmarks {
	public record Landmark(String id, String name, String region, double lat, double lon, String dimensions, String query, int level, String confidence) {
		public boolean needsGeocode() {
			return Double.isNaN(lat);
		}
	}

	private static Landmark L(String id, String name, String region, double lat, double lon, String dims) {
		return new Landmark(id, name, region, lat, lon, dims, null, 2,
				"Coordinates: published reference point. Geometry: OpenStreetMap footprint + height tags (Level 1-2). No custom blueprint yet.");
	}

	private static Landmark Q(String id, String name, String region, String query) {
		return new Landmark(id, name, region, Double.NaN, Double.NaN, "from OpenStreetMap", query, 1,
				"Resolved live with Nominatim (OpenStreetMap geocoder); geometry from OSM footprints.");
	}

	public static final List<Landmark> ALL = List.of(
			Q("ny.williamson", "Williamson, NY", "New York", "Williamson, Wayne County, New York"),
			Q("ny.wayne_county", "Wayne County, NY", "New York", "Wayne County, New York"),
			Q("ny.webster", "Webster, NY", "New York", "Webster, Monroe County, New York"),
			Q("ny.amc_webster", "AMC Webster 12", "New York", "2190 Empire Boulevard, Webster, NY 14580"),
			Q("ny.rochester", "Rochester, NY", "New York", "Rochester, Monroe County, New York"),
			Q("ny.brockport", "Brockport, NY", "New York", "Brockport, Monroe County, New York"),
			Q("ny.suny_brockport", "SUNY Brockport", "New York", "State University of New York at Brockport"),
			Q("ny.pultneyville", "Pultneyville (Lake Ontario shore)", "New York", "Pultneyville, New York"),
			L("air.roc", "Rochester Airport (ROC)", "Airports", 43.1189, -77.6724, "runways 4L/22R 2,682 m"),
			L("air.cdg", "Paris Charles de Gaulle (CDG)", "Airports", 49.0097, 2.5479, "4 runways"),
			L("air.jfk", "New York JFK", "Airports", 40.6413, -73.7781, "4 runways"),
			L("air.lhr", "London Heathrow (LHR)", "Airports", 51.4700, -0.4543, "2 runways"),
			L("air.hnd", "Tokyo Haneda (HND)", "Airports", 35.5494, 139.7798, "4 runways"),
			L("us.statue_of_liberty", "Statue of Liberty", "New York", 40.68925, -74.04450, "93 m ground to torch"),
			L("us.empire_state", "Empire State Building", "New York", 40.74844, -73.98566, "381 m roof, 443 m tip"),
			L("us.times_square", "Times Square", "New York", 40.75800, -73.98550, "urban plaza"),
			L("fr.eiffel", "Eiffel Tower", "Europe", 48.85826, 2.29450, "330 m, 125 m base"),
			L("uk.big_ben", "Big Ben (Elizabeth Tower)", "Europe", 51.50073, -0.12462, "96 m"),
			L("uk.buckingham", "Buckingham Palace", "Europe", 51.50136, -0.14189, "108 m facade, 24 m high"),
			L("us.golden_gate", "Golden Gate Bridge", "North America", 37.81989, -122.47864, "1,280 m main span, 227 m towers"),
			L("us.hollywood_sign", "Hollywood Sign", "North America", 34.13410, -118.32150, "letters 13.7 m tall, 110 m long"),
			L("eg.great_pyramid", "Great Pyramid of Giza", "Africa", 29.97923, 31.13420, "138.5 m today, 230.3 m base"),
			L("eg.sphinx", "Great Sphinx", "Africa", 29.97527, 31.13757, "73 m long, 20 m high"),
			L("gr.acropolis", "Acropolis of Athens", "Europe", 37.97153, 23.72575, "citadel ~ 270 x 156 m"),
			L("gr.parthenon", "Parthenon", "Europe", 37.97153, 23.72664, "69.5 x 30.9 m, 13.7 m high"),
			L("it.colosseum", "Colosseum", "Europe", 41.89021, 12.49223, "189 x 156 m, 48 m high"),
			L("in.taj_mahal", "Taj Mahal", "Asia", 27.17502, 78.04216, "73 m"),
			L("cn.forbidden_city", "Forbidden City", "Asia", 39.91692, 116.39723, "961 x 753 m"),
			L("cn.great_wall_badaling", "Great Wall (Badaling)", "Asia", 40.35950, 116.01970, "wall ~ 7.8 m high here"),
			L("ae.burj_khalifa", "Burj Khalifa", "Asia", 25.19720, 55.27440, "828 m"),
			L("au.sydney_opera", "Sydney Opera House", "Oceania", -33.85678, 151.21530, "65 m"),
			L("jp.tokyo_tower", "Tokyo Tower", "Asia", 35.65858, 139.74543, "333 m"),
			L("br.rio", "Rio de Janeiro (Copacabana)", "South America", -22.97110, -43.18220, "city"),
			L("za.cape_town", "Cape Town (Table Mountain)", "Africa", -33.96280, 18.40980, "1,085 m summit"),
			L("aq.mcmurdo", "McMurdo Station", "Antarctica", -77.84630, 166.66820, "research station"),
			L("np.everest", "Mount Everest", "Asia", 27.98810, 86.92500, "8,849 m (vertically compressed above 1,200 m)"));

	private Landmarks() {
	}
}
