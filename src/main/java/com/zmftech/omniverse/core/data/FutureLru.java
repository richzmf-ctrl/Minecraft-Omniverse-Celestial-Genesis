package com.zmftech.omniverse.core.data;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/** Bounded in-RAM cache of asynchronously loaded tiles. Failed loads are not cached. */
public final class FutureLru<V> {
	private final LinkedHashMap<Long, CompletableFuture<V>> map;
	private volatile int capacity;

	public FutureLru(int capacity) {
		this.capacity = capacity;
		this.map = new LinkedHashMap<>(64, 0.75f, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<Long, CompletableFuture<V>> e) {
				return size() > FutureLru.this.capacity && e.getValue().isDone();
			}
		};
	}

	public void setCapacity(int c) {
		this.capacity = Math.max(4, c);
	}

	public synchronized int size() {
		return map.size();
	}

	public CompletableFuture<V> get(long key, Function<Long, CompletableFuture<V>> loader) {
		CompletableFuture<V> f;
		boolean created = false;
		synchronized (this) {
			f = map.get(key);
			if (f == null || f.isCompletedExceptionally()) {
				f = new CompletableFuture<>();
				map.put(key, f);
				created = true;
			}
		}
		if (created) {
			CompletableFuture<V> target = f;
			loader.apply(key).whenComplete((v, t) -> {
				if (t != null) {
					synchronized (FutureLru.this) {
						map.remove(key, target);
					}
					target.completeExceptionally(t);
				} else {
					target.complete(v);
				}
			});
		}
		return f;
	}

	/** Returns the value if already loaded, else null (never triggers a load). */
	public synchronized V peek(long key) {
		CompletableFuture<V> f = map.get(key);
		if (f != null && f.isDone() && !f.isCompletedExceptionally()) return f.getNow(null);
		return null;
	}

	public synchronized void clear() {
		map.clear();
	}
}
