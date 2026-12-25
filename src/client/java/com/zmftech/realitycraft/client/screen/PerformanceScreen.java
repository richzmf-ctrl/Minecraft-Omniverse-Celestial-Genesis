package com.zmftech.realitycraft.client.screen;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import com.zmftech.realitycraft.client.ClientConfig;
import com.zmftech.realitycraft.client.Performance;
import com.zmftech.realitycraft.client.RealityCraftClient;

public class PerformanceScreen extends RcScreen {
	public PerformanceScreen() {
		super("performance");
	}

	@Override
	protected String page() {
		return "performance";
	}

	@Override
	protected void build() {
		ClientConfig c = RealityCraftClient.CONFIG;
		cycle("target_fps", cx, half(), List.of(30, 45, 60), c.targetFps, v -> Component.literal(v + " FPS"), v -> c.targetFps = v);
		toggle("auto_quality", second(), half(), () -> c.autoQuality, v -> c.autoQuality = v);
		row();
		toggle("dashboard", cx, half(), () -> c.dashboard, v -> c.dashboard = v);
		button(tr("start_wizard"), second(), half(), () -> {
			onClose();
			Performance.startWizard(c.targetFps);
		}).active = minecraft.level != null;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		int ty = top + 80 + g.textWithWordWrap(font, tr(minecraft.level == null ? "wizard_need_world" : "wizard_help"), cx, top + 80, cw, DIM) + 6;
		List<String> l = Performance.lines();
		for (int i = 0; i < l.size(); i++) g.text(font, font.plainSubstrByWidth(l.get(i), cw), cx, ty + i * 11, i == 0 ? GOLD : TEXT);
		if (!Performance.wizardResult.isEmpty()) g.text(font, font.plainSubstrByWidth("Measured: " + Performance.wizardResult, cw), cx, ty + l.size() * 11 + 4, GOLD);
	}
}
