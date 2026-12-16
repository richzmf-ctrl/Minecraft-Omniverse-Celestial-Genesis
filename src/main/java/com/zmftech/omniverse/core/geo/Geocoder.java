package com.zmftech.omniverse.core.geo;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.zmftech.omniverse.core.data.HttpFetcher;
import com.zmftech.omniverse.core.util.Json;

/**
 * Atlas search. Coordinates are parsed locally; place names use the public Nominatim geocoder
 * (one request per explicit user search, never automatic — per the Nominatim usage policy).
 */
public final class Geocoder {
	public record Result(double lat, double lon, String label) {
	}

	private static final Pattern DECIMAL = Pattern.compile("^\\s*(-?\\d{1,2}(?:\\.\\d+)?)\\s*[,;\\s]\\s*(-?\\d{1,3}(?:\\.\\d+)?)\\s*$");
	private static final Pattern HEMI = Pattern.compile("(\\d{1,3}(?:\\.\\d+)?)\\s*°?\\s*([NSEW])", Pattern.CASE_INSENSITIVE);

	private Geocoder() {
	}

	/** Parses "43.22, -77.18" or "43.22° N, 77.18° W". Returns null when the text is not coordinates. */
	public static Result parseCoordinates(String text) {
		if (text == null) return null;
		Matcher m = DECIMAL.matcher(text);
		if (m.matches()) {
			double lat = Double.parseDouble(m.group(1)), lon = Double.parseDouble(m.group(2));
			return valid(lat, lon) ? new Result(lat, lon, String.format(java.util.Locale.ROOT, "%.5f, %.5f", lat, lon)) : null;
		}
		Matcher h = HEMI.matcher(text);
		Double lat = null, lon = null;
		while (h.find()) {
			double v = Double.parseDouble(h.group(1));
			char c = Character.toUpperCase(h.group(2).charAt(0));
			if (c == 'N' || c == 'S') lat = c == 'S' ? -v : v;
			else lon = c == 'W' ? -v : v;
		}
		if (lat != null && lon != null && valid(lat, lon)) return new Result(lat, lon, String.format(java.util.Locale.ROOT, "%.5f, %.5f", lat, lon));
		return null;
	}

	static boolean valid(double lat, double lon) {
		return lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180;
	}

	public static CompletableFuture<Result> search(HttpFetcher http, String baseUrl, String query) {
		Result c = parseCoordinates(query);
		if (c != null) return CompletableFuture.completedFuture(c);
		String url = baseUrl + "?format=jsonv2&limit=1&q=" + URLEncoder.encode(query.trim(), StandardCharsets.UTF_8);
		return http.get(url).thenApply(b -> parseNominatim(new String(b, StandardCharsets.UTF_8)));
	}

	public static Result parseNominatim(String json) {
		List<Object> arr = Json.arr(Json.parse(json));
		if (arr == null || arr.isEmpty()) return null;
		Map<String, Object> o = Json.obj(arr.get(0));
		double lat = Double.parseDouble(Json.str(o.get("lat"), "NaN")), lon = Double.parseDouble(Json.str(o.get("lon"), "NaN"));
		if (!valid(lat, lon)) return null;
		return new Result(lat, lon, Json.str(o.get("display_name"), "result"));
	}
}
