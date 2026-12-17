package com.zmftech.omniverse.core.home;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.zmftech.omniverse.core.util.Json;
import com.zmftech.omniverse.core.util.JsonFile;

/** Player homes chosen with the Earth Property Deed: world/zmf_omniverse/homes.json. */
public final class HomeRegistry {
	public static final class Home {
		public String owner = "";
		public String name = "Home";
		public String dim = "minecraft:overworld";
		public int x, y, z;
		public double lat, lon;
		public String address = "";
		public final List<String> household = new ArrayList<>(); // AI human UUIDs
		public final List<String> rooms = new ArrayList<>(); // player-named rooms ("Witchcraft room @ x,y,z")
		public long claimedMillis;

		Map<String, Object> toMap() {
			Map<String, Object> m = new LinkedHashMap<>();
			m.put("owner", owner);
			m.put("name", name);
			m.put("dim", dim);
			m.put("x", x);
			m.put("y", y);
			m.put("z", z);
			m.put("lat", lat);
			m.put("lon", lon);
			m.put("address", address);
			m.put("household", new ArrayList<Object>(household));
			m.put("rooms", new ArrayList<Object>(rooms));
			m.put("claimed", claimedMillis);
			return m;
		}

		static Home fromMap(Map<String, Object> m) {
			Home h = new Home();
			h.owner = Json.str(m.get("owner"), "");
			h.name = Json.str(m.get("name"), "Home");
			h.dim = Json.str(m.get("dim"), h.dim);
			h.x = (int) Json.num(m.get("x"), 0);
			h.y = (int) Json.num(m.get("y"), 0);
			h.z = (int) Json.num(m.get("z"), 0);
			h.lat = Json.num(m.get("lat"), 0);
			h.lon = Json.num(m.get("lon"), 0);
			h.address = Json.str(m.get("address"), "");
			BookOfShadowsStrings.into(m.get("household"), h.household);
			BookOfShadowsStrings.into(m.get("rooms"), h.rooms);
			h.claimedMillis = (long) Json.num(m.get("claimed"), 0);
			return h;
		}
	}

	static final class BookOfShadowsStrings {
		static void into(Object o, List<String> l) {
			List<Object> a = Json.arr(o);
			if (a != null) for (Object x : a) l.add(String.valueOf(x));
		}
	}

	private final Path file;
	private final Map<String, Home> homes = new ConcurrentHashMap<>();

	public HomeRegistry(Path file) {
		this.file = file;
		Map<String, Object> m = Json.obj(JsonFile.read(file));
		List<Object> l = m == null ? null : Json.arr(m.get("homes"));
		if (l != null) for (Object o : l) {
			Home h = Home.fromMap(Json.obj(o));
			homes.put(h.owner, h);
		}
	}

	public Home get(String owner) {
		return homes.get(owner);
	}

	public Home claim(String owner, String dim, int x, int y, int z, double lat, double lon, String address, long now) {
		Home h = homes.computeIfAbsent(owner, k -> new Home());
		h.owner = owner;
		h.dim = dim;
		h.x = x;
		h.y = y;
		h.z = z;
		h.lat = lat;
		h.lon = lon;
		h.address = address;
		h.claimedMillis = now;
		return h;
	}

	public boolean near(String owner, int x, int z, int radius) {
		Home h = homes.get(owner);
		return h != null && Math.abs(h.x - x) <= radius && Math.abs(h.z - z) <= radius;
	}

	public void save() {
		List<Object> l = new ArrayList<>();
		for (Home h : homes.values()) l.add(h.toMap());
		JsonFile.write(file, Map.of("version", 1, "homes", l));
	}
}
