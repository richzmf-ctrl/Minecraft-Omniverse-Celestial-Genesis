package com.zmftech.realitycraft.client;

import com.zmftech.realitycraft.core.QualityProfile;
import com.zmftech.realitycraft.core.RcConfig;

/** config/realitycraft/client.properties: everything the player can switch in the RealityCraft menu. */
public final class ClientConfig extends RcConfig {
	public QualityProfile profile = QualityProfile.LOW;
	public boolean humanAvatars = true, animateJoints = true, blinking = true, hairMotion = true, realisticHands = true;
	public boolean materials = true, colorGrade = false, treeGlow = true, ornamentSway = true;
	public boolean winterTheme = true, driftingSnow = true, coldBreath = true, winterWind = true;
	public boolean dashboard = false, autoQuality = false, reducedMotion = false;
	public int targetFps = 30;
	public int snowAmount = 2, windVolume = 40;
	public String look = "cozy_winter";
	/** Encoded AvatarSpec, or empty for the automatic avatar. */
	public String avatar = "";

	@Override
	protected void validate() {
		if (targetFps != 30 && targetFps != 45 && targetFps != 60) targetFps = 30;
		snowAmount = Math.max(0, Math.min(4, snowAmount));
		windVolume = Math.max(0, Math.min(100, windVolume));
		boolean ok = false;
		for (String l : Looks.IDS) ok |= l.equals(look);
		if (!ok) look = "cozy_winter";
	}
}
