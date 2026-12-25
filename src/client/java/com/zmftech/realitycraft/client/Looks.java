package com.zmftech.realitycraft.client;

import net.minecraft.resources.Identifier;

import com.zmftech.realitycraft.RealityCraft;

/** Colour looks: a small post-processing chain per look and exposure step (see assets/realitycraft/post_effect). */
public final class Looks {
	public static final String[] IDS = {"natural_realism", "nostalgic_christmas", "cozy_winter", "christmas_romance", "winter_wonderland", "cinematic_forest", "summer_vacation", "underwater_dream", "urban_christmas", "pinterest", "vintage_film", "snowfall_night"};

	private Looks() {
	}

	/** @param exposure -2..2 */
	public static Identifier effect(String look, int exposure) {
		return RealityCraft.id(look + "_" + (exposure + 2));
	}

	public static String next(String look, int step) {
		for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(look)) return IDS[Math.floorMod(i + step, IDS.length)];
		return IDS[0];
	}
}
