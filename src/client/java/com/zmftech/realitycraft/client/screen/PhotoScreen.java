package com.zmftech.realitycraft.client.screen;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import com.zmftech.realitycraft.client.Looks;
import com.zmftech.realitycraft.client.RealityCraftClient;

/**
 * Photo mode. The camera stays on the player (first person, behind or in front), so it never shows anything the player could not
 * already see on a multiplayer server.
 */
public class PhotoScreen extends Screen {
	private String look = RealityCraftClient.CONFIG.look;
	private int exposure, guide = 1, shoot = -1;
	private float fov;
	private final CameraType before;
	private final boolean hudHidden;
	private long shown = System.currentTimeMillis();

	public PhotoScreen() {
		super(Component.translatable("screen.realitycraft.photo"));
		var mc = net.minecraft.client.Minecraft.getInstance();
		before = mc.options.getCameraType();
		hudHidden = mc.gui.hud.isHidden();
		fov = mc.options.fov().get();
	}

	@Override
	public void added() {
		super.added();
		RealityCraftClient.photo = this;
		if (!hudHidden) minecraft.gui.hud.toggle();
	}

	@Override
	public void removed() {
		super.removed();
		RealityCraftClient.photo = null;
		minecraft.options.setCameraType(before);
		if (minecraft.gui.hud.isHidden() != hudHidden) minecraft.gui.hud.toggle();
	}

	public Identifier effect() {
		return Looks.effect(look, exposure);
	}

	public float fov() {
		return fov;
	}

	/** Used by the automated screenshot tests. */
	public void set(String look, float fov, int guide) {
		this.look = look;
		this.fov = fov;
		this.guide = guide;
		shown = 0;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		shown = System.currentTimeMillis();
		int k = e.key();
		if (k == InputConstants.KEY_RIGHT) look = Looks.next(look, 1);
		else if (k == InputConstants.KEY_LEFT) look = Looks.next(look, -1);
		else if (k == InputConstants.KEY_UP) exposure = Math.min(2, exposure + 1);
		else if (k == InputConstants.KEY_DOWN) exposure = Math.max(-2, exposure - 1);
		else if (k == InputConstants.KEY_G) guide = (guide + 1) % 4;
		else if (k == InputConstants.KEY_V) minecraft.options.setCameraType(minecraft.options.getCameraType().cycle());
		else if (k == InputConstants.KEY_SPACE || k == InputConstants.KEY_RETURN) shoot = 2;
		else return super.keyPressed(e);
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (minecraft.player != null) minecraft.player.turn(-dx * fov / 40, -dy * fov / 40);
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sx, double sy) {
		fov = (float) Math.max(12, Math.min(100, fov - sy * 4));
		shown = System.currentTimeMillis();
		return true;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		if (shoot >= 0) {
			// one clean frame without guides, then the picture
			if (shoot-- == 0) {
				Screenshot.grab(minecraft.gameDirectory, minecraft.gameRenderer.mainRenderTarget(), c -> {
					if (minecraft.player != null) minecraft.player.sendSystemMessage(c);
				});
				shown = System.currentTimeMillis();
			}
			return;
		}
		int w = width, h = height, c = 0x70FFFFFF;
		if (guide == 1) for (int i = 1; i < 3; i++) {
			g.fill(w * i / 3, 0, w * i / 3 + 1, h, c);
			g.fill(0, h * i / 3, w, h * i / 3 + 1, c);
		}
		else if (guide == 2) {
			int bar = Math.max(0, (int) (h - w / 2.39f) / 2);
			g.fill(0, 0, w, bar, 0xFF000000);
			g.fill(0, h - bar, w, h, 0xFF000000);
		} else if (guide == 3) {
			int pw = h * 9 / 16;
			g.fill(0, 0, (w - pw) / 2, h, 0xB0000000);
			g.fill((w + pw) / 2, 0, w, h, 0xB0000000);
		}
		if (System.currentTimeMillis() - shown > 6000) return;
		String t = Component.translatable("look.realitycraft." + look).getString() + "   " + (exposure > 0 ? "+" : "") + exposure + " EV   " + (int) fov + "\u00b0";
		g.fill(w / 2 - 150, h - 40, w / 2 + 150, h - 6, 0xB0101216);
		g.centeredText(font, t, w / 2, h - 35, RcScreen.GOLD);
		g.centeredText(font, Component.translatable("ui.realitycraft.photo_keys"), w / 2, h - 23, RcScreen.TEXT);
		g.centeredText(font, Component.translatable("ui.realitycraft.photo_keys2"), w / 2, h - 13, RcScreen.DIM);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
