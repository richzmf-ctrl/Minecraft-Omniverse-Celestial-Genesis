package com.zmftech.realitycraft.client.screen;

import com.zmftech.realitycraft.client.ClientConfig;
import com.zmftech.realitycraft.client.RealityCraftClient;

public class EnvironmentScreen extends RcScreen {
	public EnvironmentScreen() {
		super("environment");
	}

	@Override
	protected String page() {
		return "environment";
	}

	@Override
	protected void build() {
		ClientConfig c = RealityCraftClient.CONFIG;
		toggle("winter_theme", cx, half(), () -> c.winterTheme, v -> c.winterTheme = v);
		toggle("drifting_snow", second(), half(), () -> c.driftingSnow, v -> c.driftingSnow = v);
		row();
		slider("snow_amount", cx, half(), 0, 4, c.snowAmount, true, v -> c.snowAmount = (int) v);
		toggle("cold_breath", second(), half(), () -> c.coldBreath, v -> c.coldBreath = v);
		row();
		toggle("winter_wind", cx, half(), () -> c.winterWind, v -> c.winterWind = v);
		slider("wind_volume", second(), half(), 0, 100, c.windVolume, true, v -> c.windVolume = (int) v);
		row();
		toggle("ornament_sway", cx, half(), () -> c.ornamentSway, v -> c.ornamentSway = v);
	}

	@Override
	public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		g.textWithWordWrap(font, tr("environment_help"), cx, top + 130, cw, DIM);
	}
}
