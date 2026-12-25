package com.zmftech.realitycraft.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import com.zmftech.realitycraft.RealityModule;

/** Lists every planned system with its real state in this version. */
public class AboutScreen extends RcScreen {
	private int page;

	public AboutScreen() {
		super("about");
	}

	@Override
	protected String page() {
		return "about";
	}

	private int perPage() {
		return Math.max(3, (panelH - 84) / 22);
	}

	@Override
	protected void build() {
		y = top + panelH - 26;
		int pages = (RealityModule.values().length + perPage() - 1) / perPage();
		button(tr("previous"), cx, 80, () -> {
			page--;
			rebuildWidgets();
		}).active = page > 0;
		button(tr("next"), cx + cw - 80, 80, () -> {
			page++;
			rebuildWidgets();
		}).active = page < pages - 1;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		g.text(font, "RealityCraft 0.1.1 Big Brother Update, by ZMF Technologies", cx, top + 30, GOLD);
		RealityModule[] m = RealityModule.values();
		for (int i = 0; i < perPage() && page * perPage() + i < m.length; i++) {
			RealityModule r = m[page * perPage() + i];
			int ty = top + 48 + i * 22, col = r.status == RealityModule.Status.WORKING ? 0xFF7FBF7A : r.status == RealityModule.Status.PARTIAL ? GOLD : DIM;
			g.text(font, r.title, cx, ty, TEXT);
			String s = pretty(r.status);
			g.text(font, s, cx + cw - font.width(s), ty, col);
			g.text(font, font.plainSubstrByWidth(r.summary, cw), cx, ty + 10, DIM);
		}
	}
}
