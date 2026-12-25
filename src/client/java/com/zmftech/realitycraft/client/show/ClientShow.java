package com.zmftech.realitycraft.client.show;

import com.google.gson.Gson;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import com.zmftech.realitycraft.core.show.View;
import com.zmftech.realitycraft.show.ShowManager;
import com.zmftech.realitycraft.show.ShowNet;

/** The newest state of the show on this computer. */
public final class ClientShow {
	static final Gson GSON = new Gson();
	public static View view;

	private ClientShow() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(ShowNet.StatePayload.TYPE, (m, c) -> receive(c.client(), m));
	}

	static void receive(Minecraft mc, ShowNet.StatePayload m) {
		if (m.open() < 0 || m.open() >= ShowNet.Open.values().length) return;
		view = GSON.fromJson(m.view(), View.class);
		switch (ShowNet.Open.values()[m.open()]) {
		case UPDATE -> {
			if (mc.gui.screen() instanceof ShowScreen s) s.refresh();
			else if (mc.gui.screen() instanceof TalkScreen t) t.refresh(null);
		}
		case MAIN -> {
			if (mc.gui.screen() instanceof ShowScreen s) s.step();
			else mc.gui.setScreen(new ShowScreen());
		}
		case TALK -> {
			if (m.id() >= 0 && m.id() < view.cast.size()) mc.gui.setScreen(new TalkScreen(m.id()));
		}
		case REPLY -> {
			if (mc.gui.screen() instanceof TalkScreen t) t.refresh(m.extra());
		}
		case GAME -> mc.gui.setScreen(new GameScreen(GSON.fromJson(m.extra(), ShowNet.Game.class)));
		case CLOSE -> {
			if (mc.gui.screen() instanceof ShowScreen || mc.gui.screen() instanceof TalkScreen) mc.gui.setScreen(null);
		}
		}
	}

	public static boolean available() {
		return Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(ShowNet.ActionPayload.TYPE);
	}

	public static void send(ShowNet.Action a, int x, int y, int z, String text) {
		if (available()) ClientPlayNetworking.send(new ShowNet.ActionPayload(a, x, y, z, text));
	}

	public static void send(ShowNet.Action a) {
		send(a, 0, 0, 0, "");
	}

	/** One line about the season while the player walks around the set. */
	public static void hud(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (view == null || !view.active || mc.level == null || mc.level.dimension() != ShowManager.SET || mc.gui.screen() != null) return;
		String a = view.title, b = "Week " + view.week + "  \u00b7  " + view.phase + (view.hoh >= 0 ? "  \u00b7  HoH: " + view.cast.get(view.hoh).name : "");
		int w = Math.max(mc.font.width(a), mc.font.width(b)) + 12;
		g.fill(4, 4, 4 + w, 31, 0xB0101218);
		g.fill(4, 4, 6, 31, 0xFFB5202A);
		g.text(mc.font, a, 11, 8, 0xFFE6C264);
		g.text(mc.font, b, 11, 19, 0xFFE9E5DC);
		if (!view.live) g.text(mc.font, Component.translatable("ui.realitycraft.show_hud"), 11, 35, 0xFFA9A69E);
	}
}
