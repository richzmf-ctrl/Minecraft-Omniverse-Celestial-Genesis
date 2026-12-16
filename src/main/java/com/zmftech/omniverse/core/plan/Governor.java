package com.zmftech.omniverse.core.plan;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Semaphore;

import com.zmftech.omniverse.core.data.HttpFetcher;

/**
 * Celestial Speed Controller backend. Controls how much CPU and network the geographic engine may
 * use. ADAPTIVE_MAX scales up only while the measured server tick time stays healthy.
 */
public final class Governor {
	public enum Mode {
		PAUSE(0, 0), NORMAL(1, 2), ACCELERATED(2, 3), CELESTIAL(3, 4), INSTANT_LOCAL(3, 4), ADAPTIVE_MAX(-1, -1);

		public final int cpu, net;

		Mode(int cpu, int net) {
			this.cpu = cpu;
			this.net = net;
		}
	}

	private final HttpFetcher http;
	private volatile Mode mode = Mode.NORMAL;
	private volatile CompletableFuture<Void> gate = CompletableFuture.completedFuture(null);
	private final Semaphore cpuPermits = new Semaphore(16);
	private volatile int cpuTarget = 16;
	private volatile int cpuWanted = 1;
	private volatile double lastMspt = 0;
	private final int maxCpu;

	public Governor(HttpFetcher http) {
		this.http = http;
		this.maxCpu = Math.max(1, Runtime.getRuntime().availableProcessors() - 1);
		applyCpu(1);
	}

	public Mode mode() {
		return mode;
	}

	public double lastMspt() {
		return lastMspt;
	}

	public int cpuWorkers() {
		return cpuWanted;
	}

	public synchronized void setMode(Mode m) {
		Mode old = mode;
		mode = m;
		if (m == Mode.PAUSE) {
			if (gate.isDone()) gate = new CompletableFuture<>();
			return;
		}
		if (old == Mode.PAUSE) gate.complete(null);
		if (m != Mode.ADAPTIVE_MAX) {
			applyCpu(Math.min(maxCpu, m.cpu));
			http.setConcurrency(m.net);
		}
	}

	/** Called once per second from the server thread with the measured average ms per tick. */
	public synchronized void reportMspt(double mspt) {
		lastMspt = mspt;
		if (mode != Mode.ADAPTIVE_MAX) return;
		int cpu = cpuWanted;
		if (mspt > 45) cpu = Math.max(1, cpu - 1);
		else if (mspt < 30) cpu = Math.min(maxCpu, cpu + 1);
		applyCpu(cpu);
		http.setConcurrency(Math.max(2, Math.min(6, cpu + 1)));
	}

	private void applyCpu(int n) {
		n = Math.max(1, n);
		int diff = n - cpuWanted;
		cpuWanted = n;
		// Permits model: 16 total, (16 - n) parked so only n can run.
		if (cpuTarget == 16) {
			cpuPermits.acquireUninterruptibly(16 - n);
			cpuTarget = n;
			return;
		}
		if (diff > 0) cpuPermits.release(diff);
		else if (diff < 0) {
			int take = -diff;
			// Reduce asynchronously: a worker that finishes will not get its permit back until balance is restored.
			Thread th = new Thread(() -> cpuPermits.acquireUninterruptibly(take), "ZMF-Governor");
			th.setDaemon(true);
			th.start();
		}
		cpuTarget = n;
	}

	public CompletableFuture<Void> gate() {
		return gate;
	}

	public void acquireCpu() {
		cpuPermits.acquireUninterruptibly();
	}

	public void releaseCpu() {
		cpuPermits.release();
	}
}
