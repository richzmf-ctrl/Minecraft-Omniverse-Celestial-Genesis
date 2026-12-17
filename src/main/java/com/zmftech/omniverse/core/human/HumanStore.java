package com.zmftech.omniverse.core.human;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.zmftech.omniverse.core.util.Json;

/** All AI humans of one world, stored as zmf_omniverse/humans.json in the world folder (atomic writes + backup). */
public final class HumanStore {
	private final Path file;
	private final Map<UUID, HumanRecord> humans = new ConcurrentHashMap<>();

	public HumanStore(Path file) {
		this.file = file;
		load();
	}

	public Path file() {
		return file;
	}

	public void load() {
		humans.clear();
		try {
			if (!Files.exists(file)) return;
			Map<String, Object> root = Json.obj(Json.parse(Files.readString(file, StandardCharsets.UTF_8)));
			List<Object> list = root == null ? null : Json.arr(root.get("humans"));
			if (list != null) for (Object o : list) {
				HumanRecord h = HumanRecord.fromMap(Json.obj(o));
				humans.put(h.id, h);
			}
		} catch (Exception e) {
			System.err.println("[ZMF Omniverse] could not read " + file + ": " + e);
		}
	}

	public synchronized void save() {
		try {
			Files.createDirectories(file.getParent());
			Map<String, Object> root = new LinkedHashMap<>();
			root.put("format", 1);
			List<Object> list = new ArrayList<>();
			for (HumanRecord h : humans.values()) list.add(h.toMap());
			root.put("humans", list);
			Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(tmp, Json.write(root), StandardCharsets.UTF_8);
			if (Files.exists(file)) Files.copy(file, file.resolveSibling(file.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			System.err.println("[ZMF Omniverse] could not save humans: " + e);
		}
	}

	public void put(HumanRecord h) {
		humans.put(h.id, h);
	}

	public HumanRecord get(UUID id) {
		return humans.get(id);
	}

	public void remove(UUID id) {
		humans.remove(id);
	}

	public Collection<HumanRecord> all() {
		return humans.values();
	}

	public int size() {
		return humans.size();
	}
}
