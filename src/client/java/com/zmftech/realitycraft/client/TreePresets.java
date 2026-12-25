package com.zmftech.realitycraft.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeSet;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.core.TreeDecor;

/** Tree designs saved as small text files that players can share. */
public final class TreePresets {
	private static final String EXT = ".rctree";

	private TreePresets() {
	}

	public static Path folder() {
		Path p = RealityCraft.configDir().resolve("tree_presets");
		try {
			Files.createDirectories(p);
		} catch (IOException e) {
			RealityCraft.LOG.warn("Could not create {}", p, e);
		}
		return p;
	}

	public static TreeSet<String> list() {
		TreeSet<String> out = new TreeSet<>();
		try (DirectoryStream<Path> d = Files.newDirectoryStream(folder(), "*" + EXT)) {
			for (Path p : d) {
				String n = p.getFileName().toString();
				n = n.substring(0, n.length() - EXT.length());
				if (n.equals(TreeDecor.cleanName(n)) && !n.isEmpty()) out.add(n);
			}
		} catch (IOException e) {
			RealityCraft.LOG.warn("Could not list tree presets", e);
		}
		return out;
	}

	public static boolean save(String name, TreeDecor d) {
		String n = TreeDecor.cleanName(name);
		if (n.isEmpty()) return false;
		try {
			Files.writeString(folder().resolve(n + EXT), d.encode(), StandardCharsets.UTF_8);
			return true;
		} catch (IOException e) {
			RealityCraft.LOG.warn("Could not save tree preset {}", n, e);
			return false;
		}
	}

	/** Loads a design and drops ornaments that do not fit on a smaller tree. Returns null when the file is not a valid design. */
	public static TreeDecor load(String name, int maxPoints) {
		Path p = folder().resolve(TreeDecor.cleanName(name) + EXT);
		try {
			if (!Files.isRegularFile(p) || Files.size(p) > TreeDecor.MAX_ENCODED) return null;
			TreeDecor d = TreeDecor.decode(Files.readString(p, StandardCharsets.UTF_8).trim(), 1000);
			if (d != null) d.ornaments.keySet().removeIf(k -> k >= maxPoints);
			return d;
		} catch (IOException e) {
			return null;
		}
	}
}
