package com.zmftech.realitycraft.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import com.zmftech.realitycraft.client.TreePresets;
import com.zmftech.realitycraft.client.render.CustomOrnaments;

public class ChristmasScreen extends RcScreen {
	private int images;

	/** Opens a RealityCraft folder in the system file manager. */
	private static void openFolder(java.nio.file.Path p) {
		if (!org.lwjgl.sdl.SDLMisc.SDL_OpenURL(p.toAbsolutePath().toUri().toString())) com.zmftech.realitycraft.RealityCraft.LOG.warn("Could not open {}", p);
	}

	public ChristmasScreen() {
		super("christmas");
	}

	@Override
	protected String page() {
		return "christmas";
	}

	@Override
	protected void build() {
		images = CustomOrnaments.list().size();
		y = top + 118;
		button(tr("open_ornaments"), cx, half(), () -> openFolder(CustomOrnaments.folder()));
		button(tr("reload_ornaments"), second(), half(), () -> {
			CustomOrnaments.reload();
			rebuildWidgets();
		});
		row();
		button(tr("open_presets"), cx, half(), () -> openFolder(TreePresets.folder()));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		g.textWithWordWrap(font, tr("workshop_help"), cx, top + 30, cw, TEXT);
		g.text(font, tr("custom_images", images), cx, top + 104, GOLD);
		g.textWithWordWrap(font, tr("custom_help"), cx, top + 170, cw, DIM);
	}
}
