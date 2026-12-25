package com.zmftech.realitycraft.client.screen;

import com.zmftech.realitycraft.client.ClientConfig;
import com.zmftech.realitycraft.client.RealityCraftClient;

public class AccessibilityScreen extends RcScreen {
	public AccessibilityScreen() {
		super("accessibility");
	}

	@Override
	protected String page() {
		return "accessibility";
	}

	@Override
	protected void build() {
		ClientConfig c = RealityCraftClient.CONFIG;
		toggle("reduced_motion", cx, cw, () -> c.reducedMotion, v -> c.reducedMotion = v);
		row();
		toggle("blinking", cx, cw, () -> c.blinking, v -> c.blinking = v);
	}

	@Override
	public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		g.textWithWordWrap(font, tr("accessibility_help"), cx, top + 84, cw, DIM);
	}
}
