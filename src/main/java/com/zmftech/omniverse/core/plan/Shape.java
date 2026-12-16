package com.zmftech.omniverse.core.plan;

import java.util.ArrayList;
import java.util.List;

import com.zmftech.omniverse.core.data.OsmModel;
import com.zmftech.omniverse.core.geo.GeoProjection;

/**
 * An OSM feature projected into Minecraft block space, with an edge index so that
 * point-in-polygon and distance tests stay fast even for huge polygons (e.g. Lake Ontario).
 */
public final class Shape {
	public final OsmModel.Feature src;
	/** Each ring: interleaved x,z pairs. Index 0 = outer rings first, then inner rings. */
	public final List<double[]> rings = new ArrayList<>();
	public final double minX, minZ, maxX, maxZ;
	private static final int BUCKET = 16;
	/** Edge buckets by floor(z / BUCKET) relative to minZ; each entry lists x1,z1,x2,z2. */
	private final double[][] buckets;
	private final int bucketBase;

	public Shape(OsmModel.Feature f, GeoProjection p) {
		this.src = f;
		double mnx = Double.MAX_VALUE, mnz = Double.MAX_VALUE, mxx = -Double.MAX_VALUE, mxz = -Double.MAX_VALUE;
		List<OsmModel.Ring> all = new ArrayList<>(f.outer);
		all.addAll(f.inner);
		for (OsmModel.Ring r : all) {
			double[] xz = new double[r.size() * 2];
			for (int i = 0; i < r.size(); i++) {
				double[] b = p.toBlock(r.lat()[i], r.lon()[i]);
				xz[i * 2] = b[0];
				xz[i * 2 + 1] = b[1];
				mnx = Math.min(mnx, b[0]);
				mxx = Math.max(mxx, b[0]);
				mnz = Math.min(mnz, b[1]);
				mxz = Math.max(mxz, b[1]);
			}
			rings.add(xz);
		}
		minX = mnx;
		minZ = mnz;
		maxX = mxx;
		maxZ = mxz;
		bucketBase = (int) Math.floor(minZ / BUCKET);
		int nb = (int) Math.floor(maxZ / BUCKET) - bucketBase + 1;
		if (nb > 0 && nb < 2_000_000) {
			List<List<double[]>> tmp = new ArrayList<>(nb);
			for (int i = 0; i < nb; i++) tmp.add(null);
			for (double[] xz : rings) {
				int n = xz.length / 2;
				for (int i = 0; i + 1 < n; i++) {
					double x1 = xz[i * 2], z1 = xz[i * 2 + 1], x2 = xz[i * 2 + 2], z2 = xz[i * 2 + 3];
					int b0 = (int) Math.floor(Math.min(z1, z2) / BUCKET) - bucketBase;
					int b1 = (int) Math.floor(Math.max(z1, z2) / BUCKET) - bucketBase;
					for (int b = b0; b <= b1; b++) {
						if (tmp.get(b) == null) tmp.set(b, new ArrayList<>());
						tmp.get(b).add(new double[] {x1, z1, x2, z2});
					}
				}
			}
			buckets = new double[nb][];
			for (int i = 0; i < nb; i++) {
				List<double[]> l = tmp.get(i);
				if (l == null) continue;
				double[] flat = new double[l.size() * 4];
				for (int k = 0; k < l.size(); k++) System.arraycopy(l.get(k), 0, flat, k * 4, 4);
				buckets[i] = flat;
			}
		} else {
			buckets = new double[0][];
		}
	}

	public boolean intersects(double x0, double z0, double x1, double z1, double pad) {
		return maxX + pad >= x0 && minX - pad <= x1 && maxZ + pad >= z0 && minZ - pad <= z1;
	}

	private double[] bucket(double z) {
		int b = (int) Math.floor(z / BUCKET) - bucketBase;
		return b >= 0 && b < buckets.length ? buckets[b] : null;
	}

	/** Even-odd point-in-polygon over all rings (inner rings punch holes). */
	public boolean contains(double x, double z) {
		if (x < minX || x > maxX || z < minZ || z > maxZ) return false;
		double[] e = bucket(z);
		if (e == null) return false;
		boolean in = false;
		for (int i = 0; i < e.length; i += 4) {
			double x1 = e[i], z1 = e[i + 1], x2 = e[i + 2], z2 = e[i + 3];
			if ((z1 > z) != (z2 > z)) {
				double xi = x1 + (z - z1) / (z2 - z1) * (x2 - x1);
				if (xi > x) in = !in;
			}
		}
		return in;
	}

	/** Distance from a point to the nearest edge/segment (lines and polygon outlines). */
	public double distance(double x, double z, double maxDist) {
		double best = Double.MAX_VALUE;
		int b0 = (int) Math.floor((z - maxDist) / BUCKET) - bucketBase;
		int b1 = (int) Math.floor((z + maxDist) / BUCKET) - bucketBase;
		for (int b = Math.max(0, b0); b <= Math.min(buckets.length - 1, b1); b++) {
			double[] e = buckets[b];
			if (e == null) continue;
			for (int i = 0; i < e.length; i += 4) best = Math.min(best, segDist(x, z, e[i], e[i + 1], e[i + 2], e[i + 3]));
		}
		return best;
	}

	static double segDist(double px, double pz, double x1, double z1, double x2, double z2) {
		double dx = x2 - x1, dz = z2 - z1;
		double l2 = dx * dx + dz * dz;
		double t = l2 == 0 ? 0 : Math.max(0, Math.min(1, ((px - x1) * dx + (pz - z1) * dz) / l2));
		double ex = x1 + t * dx - px, ez = z1 + t * dz - pz;
		return Math.sqrt(ex * ex + ez * ez);
	}

	/** Area-weighted centroid of the first outer ring (block space). */
	public double[] centroid() {
		double[] xz = rings.get(0);
		int n = xz.length / 2;
		double a = 0, cx = 0, cz = 0;
		for (int i = 0; i + 1 < n; i++) {
			double cr = xz[i * 2] * xz[i * 2 + 3] - xz[i * 2 + 2] * xz[i * 2 + 1];
			a += cr;
			cx += (xz[i * 2] + xz[i * 2 + 2]) * cr;
			cz += (xz[i * 2 + 1] + xz[i * 2 + 3]) * cr;
		}
		if (Math.abs(a) < 1e-9) return new double[] {(minX + maxX) / 2, (minZ + maxZ) / 2};
		return new double[] {cx / (3 * a), cz / (3 * a)};
	}

	/** Midpoint of the longest edge of the first outer ring: deterministic entrance location. */
	public double[] entrance() {
		double[] xz = rings.get(0);
		int n = xz.length / 2;
		double best = -1, ex = 0, ez = 0;
		for (int i = 0; i + 1 < n; i++) {
			double dx = xz[i * 2 + 2] - xz[i * 2], dz = xz[i * 2 + 3] - xz[i * 2 + 1];
			double l = dx * dx + dz * dz;
			if (l > best) {
				best = l;
				ex = xz[i * 2] + dx / 2;
				ez = xz[i * 2 + 1] + dz / 2;
			}
		}
		return new double[] {ex, ez};
	}
}
