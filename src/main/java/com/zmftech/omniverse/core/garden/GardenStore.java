package com.zmftech.omniverse.core.garden;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.zmftech.omniverse.core.util.Json;
import com.zmftech.omniverse.core.util.JsonFile;

/** All plantings of a world: world/zmf_omniverse/gardens.json. */
public final class GardenStore {
	private final Path file;
	private final Map<Long, Planting> byKey = new ConcurrentHashMap<>();

	public GardenStore(Path file) {
		this.file = file;
		Object o = JsonFile.read(file);
		List<Object> l = o == null ? null : Json.arr(Json.obj(o).get("plantings"));
		if (l != null) for (Object e : l) {
			Planting p = Planting.fromMap(Json.obj(e));
			byKey.put(p.key(), p);
		}
	}

	public void put(Planting p) {
		byKey.put(p.key(), p);
	}

	public Planting get(int x, int y, int z) {
		return byKey.get(Planting.key(x, y, z));
	}

	public void remove(int x, int y, int z) {
		byKey.remove(Planting.key(x, y, z));
	}

	public Collection<Planting> all() {
		return byKey.values();
	}

	public int size() {
		return byKey.size();
	}

	public void save() {
		List<Object> l = new ArrayList<>();
		for (Planting p : byKey.values()) l.add(p.toMap());
		JsonFile.write(file, Map.of("version", 1, "plantings", l));
	}
}
