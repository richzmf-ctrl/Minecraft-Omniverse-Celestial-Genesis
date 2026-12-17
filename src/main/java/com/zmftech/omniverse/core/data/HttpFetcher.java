package com.zmftech.omniverse.core.data;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;

/**
 * The only place the mod touches the network. Enforces: offline mode, max concurrent requests,
 * per-session download budget and an optional bandwidth cap. Every byte is counted in OmniStats.
 */
public final class HttpFetcher {
	public static final class OfflineException extends IOException {
		public OfflineException(String m) {
			super(m);
		}
	}

	private final OmniConfig config;
	private final HttpClient client;
	private final ExecutorService pool;
	private volatile Semaphore permits;
	private volatile int permitCount;

	public HttpFetcher(OmniConfig config) {
		this.config = config;
		this.client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(20)).followRedirects(HttpClient.Redirect.NORMAL).build();
		this.pool = Executors.newFixedThreadPool(8, r -> {
			Thread t = new Thread(r, "ZMF-Omniverse-Net");
			t.setDaemon(true);
			return t;
		});
		setConcurrency(config.maxConcurrentRequests);
	}

	public synchronized void setConcurrency(int n) {
		n = Math.max(1, Math.min(8, n));
		if (n != permitCount) {
			permits = new Semaphore(n, true);
			permitCount = n;
		}
	}

	public int concurrency() {
		return permitCount;
	}

	public boolean online() {
		return config.dataMode != OmniConfig.DataMode.OFFLINE;
	}

	public CompletableFuture<byte[]> get(String url) {
		return CompletableFuture.supplyAsync(() -> {
			try {
				return fetch(HttpRequest.newBuilder(URI.create(url)).GET());
			} catch (IOException e) {
				throw new java.util.concurrent.CompletionException(e);
			}
		}, pool);
	}

	public CompletableFuture<byte[]> postForm(String url, String field, String value) {
		String body = field + "=" + URLEncoder.encode(value, StandardCharsets.UTF_8);
		return CompletableFuture.supplyAsync(() -> {
			try {
				return fetch(HttpRequest.newBuilder(URI.create(url))
						.header("Content-Type", "application/x-www-form-urlencoded")
						.POST(HttpRequest.BodyPublishers.ofString(body)));
			} catch (IOException e) {
				throw new java.util.concurrent.CompletionException(e);
			}
		}, pool);
	}

	private byte[] fetch(HttpRequest.Builder rb) throws IOException {
		if (!online()) throw new OfflineException("Offline mode: geographic data is not in the local cache");
		long budget = (long) config.maxSessionDownloadMB * 1024 * 1024;
		if (OmniStats.bytesDownloaded.get() >= budget) {
			throw new OfflineException("Session download budget of " + config.maxSessionDownloadMB + " MB reached");
		}
		Semaphore s = permits;
		try {
			s.acquire();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("interrupted");
		}
		OmniStats.activeRequests.incrementAndGet();
		OmniStats.requests.incrementAndGet();
		try {
			HttpRequest req = rb.timeout(Duration.ofSeconds(180)).header("User-Agent", config.userAgent).header("Accept-Encoding", "identity").build();
			HttpResponse<InputStream> resp = client.send(req, HttpResponse.BodyHandlers.ofInputStream());
			try (InputStream in = resp.body()) {
				if (resp.statusCode() == 404) throw new java.io.FileNotFoundException(req.uri().toString());
				if (resp.statusCode() != 200) throw new IOException("HTTP " + resp.statusCode() + " from " + req.uri().getHost());
				ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 16);
				byte[] buf = new byte[16384];
				long start = System.nanoTime();
				long total = 0;
				int n;
				while ((n = in.read(buf)) > 0) {
					out.write(buf, 0, n);
					total += n;
					OmniStats.bytesDownloaded.addAndGet(n);
					throttle(total, start);
				}
				return out.toByteArray();
			}
		} catch (IOException e) {
			OmniStats.requestFailures.incrementAndGet();
			OmniStats.lastError = e.getClass().getSimpleName() + ": " + e.getMessage();
			throw e;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("interrupted");
		} finally {
			OmniStats.activeRequests.decrementAndGet();
			s.release();
		}
	}

	private void throttle(long bytes, long startNanos) {
		int kbps = config.maxDownloadKBps;
		if (kbps <= 0) return;
		double expectedSec = bytes / (kbps * 1024.0 * Math.max(1, permitCount));
		double elapsed = (System.nanoTime() - startNanos) / 1e9;
		if (expectedSec > elapsed) {
			try {
				Thread.sleep((long) ((expectedSec - elapsed) * 1000));
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
	}

	public void shutdown() {
		pool.shutdownNow();
	}
}
