package com.zmftech.realitycraft.core;

import java.util.Arrays;

/** Ring buffer of real frame times in milliseconds. */
public final class FrameStats {
	private final float[] ms = new float[240];
	private int next, count;

	public void add(float v) {
		ms[next] = v;
		next = (next + 1) % ms.length;
		if (count < ms.length) count++;
	}

	public void clear() {
		count = 0;
		next = 0;
	}

	public int samples() {
		return count;
	}

	public float average() {
		float s = 0;
		for (int i = 0; i < count; i++) s += ms[i];
		return count == 0 ? 0 : s / count;
	}

	/** Frame time that the given share of frames stays below, e.g. 0.99. */
	public float percentile(float p) {
		if (count == 0) return 0;
		float[] a = Arrays.copyOf(ms, count);
		Arrays.sort(a);
		return a[Math.min(count - 1, (int) (p * count))];
	}

	/** Frames that took more than twice the average. */
	public int spikes() {
		float a = average() * 2;
		int n = 0;
		for (int i = 0; i < count; i++) if (ms[i] > a) n++;
		return n;
	}

	public float at(int back) {
		return back >= count ? 0 : ms[Math.floorMod(next - 1 - back, ms.length)];
	}
}
