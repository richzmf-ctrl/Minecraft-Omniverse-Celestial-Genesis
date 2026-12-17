package com.zmftech.omniverse.core.plan;

/**
 * Everything needed to write one 16x16 chunk. Columns are stored as runs
 * {y0, y1, material} (inclusive, ascending). Sparse extras (trees, plants) are quads {lx, y, lz, mat}.
 */
public final class ChunkPlan {
	public final int cx, cz;
	public final int[][] runs = new int[256][];
	public int[] extras = new int[0];
	public boolean approximate;
	public boolean offPlanet;
	public boolean featuresMissing;
	public String note = "";
	public int buildings, roads, waterColumns, trees, furniture;

	public ChunkPlan(int cx, int cz) {
		this.cx = cx;
		this.cz = cz;
	}

	public static int idx(int lx, int lz) {
		return (lz << 4) | lx;
	}

	/** Highest non-air Y in the column (runs + extras), or Integer.MIN_VALUE. */
	public int top(int lx, int lz, boolean includeExtras) {
		int[] r = runs[idx(lx, lz)];
		int t = Integer.MIN_VALUE;
		if (r != null) {
			for (int i = 0; i < r.length; i += 3) if (r[i + 2] != Mat.AIR) t = Math.max(t, r[i + 1]);
		}
		if (includeExtras) {
			for (int i = 0; i < extras.length; i += 4) {
				if (extras[i] == lx && extras[i + 2] == lz && extras[i + 3] != Mat.AIR) t = Math.max(t, extras[i + 1]);
			}
		}
		return t;
	}

	/** Material at an exact position (runs then extras), AIR if none. */
	public int materialAt(int lx, int y, int lz) {
		int m = Mat.AIR;
		int[] r = runs[idx(lx, lz)];
		if (r != null) {
			for (int i = 0; i < r.length; i += 3) if (y >= r[i] && y <= r[i + 1]) m = r[i + 2];
		}
		for (int i = 0; i < extras.length; i += 4) {
			if (extras[i] == lx && extras[i + 1] == y && extras[i + 2] == lz) m = extras[i + 3];
		}
		return m;
	}

	/** Y of the first two-high air gap above the highest solid block — a safe standing spot. */
	public int safeStandY(int lx, int lz) {
		int t = top(lx, lz, true);
		return t == Integer.MIN_VALUE ? 64 : t + 1;
	}
}
