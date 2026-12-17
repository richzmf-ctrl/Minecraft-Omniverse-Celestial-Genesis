package com.zmftech.omniverse.core.data;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Bounded on-disk cache for SOURCE data (elevation tiles, OSM tiles). This is NOT the Minecraft
 * world save: deleting it never loses player progress. Least-recently-used files are evicted when
 * the configured cap is exceeded.
 */
public final class DiskCache {
	private final Path root;
	private volatile long capBytes;
	private final Object lock = new Object();

	public DiskCache(Path root, long capBytes) {
		this.root = root;
		this.capBytes = capBytes;
		try {
			Files.createDirectories(root);
		} catch (IOException ignored) {
		}
		OmniStats.diskCacheBytes.set(scanSize());
	}

	public Path root() {
		return root;
	}

	public void setCap(long capBytes) {
		this.capBytes = capBytes;
		evictIfNeeded();
	}

	public long cap() {
		return capBytes;
	}

	private Path path(String key) {
		return root.resolve(key.replace('/', java.io.File.separatorChar));
	}

	public long lastModified(String key) {
		try {
			return Files.getLastModifiedTime(path(key)).toMillis();
		} catch (IOException e) {
			return 0;
		}
	}

	public boolean has(String key) {
		return Files.isRegularFile(path(key));
	}

	public byte[] get(String key) {
		Path p = path(key);
		try {
			if (!Files.isRegularFile(p)) return null;
			byte[] b = Files.readAllBytes(p);
			try {
				Files.setLastModifiedTime(p, FileTime.fromMillis(System.currentTimeMillis()));
			} catch (IOException ignored) {
			}
			return b;
		} catch (IOException e) {
			return null;
		}
	}

	public void put(String key, byte[] data) {
		Path p = path(key);
		try {
			Files.createDirectories(p.getParent());
			Path tmp = p.resolveSibling(p.getFileName() + ".tmp" + Thread.currentThread().threadId());
			Files.write(tmp, data);
			long old = Files.exists(p) ? Files.size(p) : 0;
			Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			OmniStats.diskCacheBytes.addAndGet(data.length - old);
		} catch (IOException e) {
			OmniStats.lastError = "disk cache write failed: " + e.getMessage();
		}
		evictIfNeeded();
	}

	public long scanSize() {
		try (Stream<Path> s = Files.walk(root)) {
			return s.filter(Files::isRegularFile).mapToLong(p -> {
				try {
					return Files.size(p);
				} catch (IOException e) {
					return 0;
				}
			}).sum();
		} catch (IOException e) {
			return 0;
		}
	}

	public void evictIfNeeded() {
		if (OmniStats.diskCacheBytes.get() <= capBytes) return;
		synchronized (lock) {
			List<Path> files = new ArrayList<>();
			try (Stream<Path> s = Files.walk(root)) {
				s.filter(Files::isRegularFile).forEach(files::add);
			} catch (IOException e) {
				return;
			}
			files.sort(Comparator.comparingLong(p -> {
				try {
					return Files.getLastModifiedTime(p).toMillis();
				} catch (IOException e) {
					return 0L;
				}
			}));
			long total = 0;
			for (Path f : files) {
				try {
					total += Files.size(f);
				} catch (IOException ignored) {
				}
			}
			long target = (long) (capBytes * 0.9);
			for (Path f : files) {
				if (total <= target) break;
				try {
					long sz = Files.size(f);
					Files.deleteIfExists(f);
					total -= sz;
					OmniStats.diskEvictions.incrementAndGet();
				} catch (IOException ignored) {
				}
			}
			OmniStats.diskCacheBytes.set(total);
		}
	}

	/** Deletes the whole source cache (never touches world saves). */
	public void clear() {
		synchronized (lock) {
			try (Stream<Path> s = Files.walk(root)) {
				s.sorted(Comparator.reverseOrder()).filter(p -> !p.equals(root)).forEach(p -> {
					try {
						Files.deleteIfExists(p);
					} catch (IOException ignored) {
					}
				});
			} catch (IOException ignored) {
			}
			OmniStats.diskCacheBytes.set(0);
		}
	}
}
