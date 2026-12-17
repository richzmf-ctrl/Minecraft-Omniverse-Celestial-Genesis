package com.zmftech.omniverse.core.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Crash-safe JSON persistence: write temp, keep .bak of the previous file, atomic move. */
public final class JsonFile {
	private JsonFile() {
	}

	public static Object read(Path f) {
		for (Path p : new Path[] {f, f.resolveSibling(f.getFileName() + ".bak")}) {
			try {
				if (Files.exists(p)) return Json.parse(Files.readString(p, StandardCharsets.UTF_8));
			} catch (Exception e) {
				System.err.println("[ZMF Omniverse] unreadable " + p + ": " + e);
			}
		}
		return null;
	}

	public static synchronized void write(Path f, Object value) {
		try {
			Files.createDirectories(f.getParent());
			Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
			Files.writeString(tmp, Json.write(value), StandardCharsets.UTF_8);
			if (Files.exists(f)) Files.copy(f, f.resolveSibling(f.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
			try {
				Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			System.err.println("[ZMF Omniverse] could not save " + f + ": " + e);
		}
	}
}
