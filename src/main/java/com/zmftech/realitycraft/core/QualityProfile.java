package com.zmftech.realitycraft.core;

/** Graphics profiles. Values are chosen budgets, not promised frame rates. */
public enum QualityProfile {
	POTATO(5, 64, 1, 8, 24, 0, false, false), LOW(7, 64, 1, 16, 32, 1, false, false), BALANCED(10, 128, 0, 24, 48, 2, true, true), HIGH(14, 128, 0, 48, 64, 2, true, true), CINEMATIC(16, 128, 0, 64, 96, 2, true, true);

	/** Render distance in chunks, material pack resolution, best avatar level of detail (0 = finest). */
	public final int chunks, texture, bestLod;
	/** Distance in blocks for realistic avatars at full detail / for decorations. */
	public final int avatarRange, decorRange;
	/** Particle budget: 0 minimal, 1 reduced, 2 full. */
	public final int particles;
	public final boolean colorGrade, hairMotion;

	QualityProfile(int chunks, int texture, int lod, int avatarRange, int decorRange, int particles, boolean grade, boolean hair) {
		this.chunks = chunks;
		this.texture = texture;
		this.bestLod = lod;
		this.avatarRange = avatarRange;
		this.decorRange = decorRange;
		this.particles = particles;
		this.colorGrade = grade;
		this.hairMotion = hair;
	}

	/** Avatar detail for a distance; 3 means "use the vanilla model". */
	public int lodFor(double distance) {
		int l = distance < avatarRange * .45 ? 0 : distance < avatarRange ? 1 : distance < avatarRange * 3 ? 2 : 3;
		return Math.max(l, bestLod);
	}
}
