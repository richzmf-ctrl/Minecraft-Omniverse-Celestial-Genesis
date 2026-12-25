package com.zmftech.realitycraft.client.show;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import com.zmftech.realitycraft.core.show.Guest;
import com.zmftech.realitycraft.core.show.Season;
import com.zmftech.realitycraft.core.show.View;
import com.zmftech.realitycraft.show.ShowNet;

/** A private conversation with one houseguest. */
public class TalkScreen extends Screen {
	private final int guest;
	private int about = -1;
	private String line = "";
	private int left, top;
	private static final int W = 330, H = 196;

	public TalkScreen(int guest) {
		super(Component.translatable("screen.realitycraft.show_talk"));
		this.guest = guest;
	}

	void refresh(String reply) {
		if (reply != null) line = reply;
		if (guest >= ClientShow.view.cast.size()) onClose();
		else rebuildWidgets();
	}

	@Override
	protected void init() {
		left = (width - W) / 2;
		top = (height - H) / 2;
		View v = ClientShow.view;
		boolean can = v.me >= 0 && v.cast.get(v.me).status == Guest.Status.IN && v.cast.get(guest).status == Guest.Status.IN && v.step != Season.Phase.FINISHED;
		List<Integer> others = new ArrayList<>();
		for (int i = 0; i < v.cast.size(); i++) if (i != guest && i != v.me && v.cast.get(i).status == Guest.Status.IN) others.add(i);
		if (!others.contains(about)) about = v.nominees.stream().filter(others::contains).findFirst().orElse(others.isEmpty() ? -1 : others.get(0));
		int y = top + 88;
		if (can && about >= 0) {
			String who = v.cast.get(about).name;
			for (int i = 0; i < 8; i++) {
				int k = i;
				Component c = i == 5 || i == 6 ? ShowScreen.tr("talk_" + i, who) : ShowScreen.tr("talk_" + i);
				Button b = addRenderableWidget(Button.builder(c, q -> ClientShow.send(ShowNet.Action.TALK, k, guest, about, "")).bounds(left + 8 + i % 2 * 158, y + i / 2 * 21, 156, 20).build());
				b.active = v.energy > 0 && (i != 5 || v.nominees.contains(about)) && (i != 4 || !v.nominees.isEmpty());
			}
			addRenderableWidget(CycleButton.<Integer>builder(q -> Component.literal(v.cast.get(q).name), about).withValues(others).create(left + 8, top + H - 23, 156, 20, ShowScreen.tr("about"), (b, q) -> {
				about = q;
				rebuildWidgets();
			}));
		}
		addRenderableWidget(Button.builder(ShowScreen.tr("done"), b -> onClose()).bounds(left + 166, top + H - 23, 156, 20).build());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		g.fill(left, top, left + W, top + H, 0xF014161B);
		g.fill(left, top, left + W, top + 2, ShowScreen.RED);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		View v = ClientShow.view;
		View.Card c = v.cast.get(guest);
		ShowScreen.picture(g, c, left + 8, top + 10, 70);
		g.text(font, c.name, left + 86, top + 11, ShowScreen.GOLD);
		g.text(font, c.job + (c.type.isEmpty() ? "" : ", " + c.type), left + 86, top + 22, ShowScreen.DIM);
		if (v.me >= 0) g.text(font, ShowScreen.tr("energy", v.energy), left + 86, top + 33, v.energy > 0 ? ShowScreen.GREEN : ShowScreen.DIM);
		g.textWithWordWrap(font, Component.literal(line.isEmpty() ? "..." : "\u201c" + line + "\u201d"), left + 86, top + 48, W - 96, ShowScreen.TEXT);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
