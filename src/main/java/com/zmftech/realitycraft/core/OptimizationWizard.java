package com.zmftech.realitycraft.core;

/** Measures profiles from lightest to heaviest and recommends the best one that really held the target. */
public final class OptimizationWizard {
	private static final QualityProfile[] ORDER = {QualityProfile.POTATO, QualityProfile.LOW, QualityProfile.BALANCED, QualityProfile.HIGH};
	private final float targetMs;
	private final double settle, sample;
	private final float[] measured = new float[ORDER.length];
	private final FrameStats stats = new FrameStats();
	private int index;
	private double elapsed;
	private boolean done;
	private QualityProfile best = QualityProfile.POTATO;

	public OptimizationWizard(int targetFps, double settleSeconds, double sampleSeconds) {
		targetMs = 1000f / targetFps;
		settle = settleSeconds;
		sample = sampleSeconds;
	}

	public QualityProfile current() {
		return ORDER[Math.min(index, ORDER.length - 1)];
	}

	public boolean done() {
		return done;
	}

	public QualityProfile recommendation() {
		return best;
	}

	/** Average frame time of a profile, or 0 when it was not measured. */
	public float measured(QualityProfile p) {
		for (int i = 0; i < ORDER.length; i++) if (ORDER[i] == p) return measured[i];
		return 0;
	}

	public float progress() {
		return Math.min(1, (index + (float) (elapsed / (settle + sample))) / ORDER.length);
	}

	/** Feed one real frame. Returns true when the current profile changed. */
	public boolean frame(float ms) {
		if (done) return false;
		elapsed += ms / 1000.0;
		if (elapsed > settle) stats.add(ms);
		if (elapsed < settle + sample) return false;
		measured[index] = stats.average();
		boolean ok = stats.average() <= targetMs;
		if (ok) best = ORDER[index];
		stats.clear();
		elapsed = 0;
		index++;
		if (!ok || index >= ORDER.length) {
			done = true;
			index = Math.min(index, ORDER.length - 1);
		}
		return true;
	}
}
