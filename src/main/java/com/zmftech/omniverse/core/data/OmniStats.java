package com.zmftech.omniverse.core.data;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/** Real counters shown by the Performance Dashboard. Nothing here is estimated or faked. */
public final class OmniStats {
	public static final AtomicLong bytesDownloaded = new AtomicLong();
	public static final AtomicLong requests = new AtomicLong();
	public static final AtomicLong requestFailures = new AtomicLong();
	public static final AtomicInteger activeRequests = new AtomicInteger();
	public static final AtomicLong diskCacheBytes = new AtomicLong();
	public static final AtomicLong diskEvictions = new AtomicLong();
	public static final AtomicLong chunksPlanned = new AtomicLong();
	public static final AtomicLong chunksApproximate = new AtomicLong();
	public static final AtomicLong planNanos = new AtomicLong();
	public static final AtomicLong buildingsPlaced = new AtomicLong();
	public static final AtomicInteger queuedChunks = new AtomicInteger();
	public static final AtomicInteger ramElevationTiles = new AtomicInteger();
	public static final AtomicInteger ramOsmTiles = new AtomicInteger();
	public static volatile String lastError = "";

	private OmniStats() {
	}

	public static double avgPlanMillis() {
		long n = chunksPlanned.get();
		return n == 0 ? 0 : planNanos.get() / 1e6 / n;
	}
}
