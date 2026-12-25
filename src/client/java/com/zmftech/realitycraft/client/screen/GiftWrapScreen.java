package com.zmftech.realitycraft.client.screen;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.content.GiftInfo;
import com.zmftech.realitycraft.net.RcNetwork;

public class GiftWrapScreen extends RcScreen {
	private final BlockPos pos;
	private int paper, ribbon = 1, lock;
	private EditBox to, message;
	private String toText = "", messageText = "";

	public GiftWrapScreen(BlockPos pos) {
		super("gift_wrap");
		this.pos = pos.immutable();
	}

	@Override
	protected String page() {
		return "";
	}

	@Override
	protected void init() {
		panelW = Math.min(width - 12, 330);
		panelH = 196;
		left = (width - panelW) / 2;
		top = (height - panelH) / 2;
		cx = left + 112;
		cw = panelW - 120;
		y = top + 30;
		build();
	}

	@Override
	protected void build() {
		List<Integer> six = List.of(0, 1, 2, 3, 4, 5);
		cycle("paper", cx, cw, six, paper, i -> tr("paper." + i), i -> paper = i);
		row();
		cycle("ribbon_color", cx, cw, six, ribbon, i -> tr("ribbon." + i), i -> ribbon = i);
		row();
		cycle("gift_lock", cx, cw, List.of(0, 1, 2), lock, i -> tr("lock." + i), i -> lock = i);
		row();
		to = addRenderableWidget(new EditBox(font, cx, y, cw, 18, tr("gift_to")));
		to.setMaxLength(GiftInfo.MAX_NAME);
		to.setHint(tr("gift_to"));
		to.setValue(toText);
		to.setResponder(s -> toText = s);
		row();
		message = addRenderableWidget(new EditBox(font, cx, y, cw, 18, tr("gift_message")));
		message.setMaxLength(GiftInfo.MAX_MESSAGE);
		message.setHint(tr("gift_message"));
		message.setValue(messageText);
		message.setResponder(s -> messageText = s);
		row();
		y += 4;
		button(tr("wrap"), cx, half(), () -> {
			if (ClientPlayNetworking.canSend(RcNetwork.WrapPayload.TYPE)) ClientPlayNetworking.send(new RcNetwork.WrapPayload(pos, paper, ribbon, lock, GiftInfo.cleanName(toText), GiftInfo.cleanMessage(messageText)));
			onClose();
		});
		button(tr("cancel"), second(), half(), this::onClose);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		g.fill(0, 0, width, height, 0x70080A0E);
		g.fill(left, top, left + panelW, top + panelH, 0xF014161B);
		g.fill(left, top, left + panelW, top + 2, RED);
		g.text(font, title, left + 10, top + 10, GOLD);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		int x = left + 12, w = 88, t = top + 56;
		var p = RealityCraft.id("textures/block/wrap_" + paper + ".png");
		var r = RealityCraft.id("textures/block/ribbon_" + ribbon + ".png");
		g.blit(GuiPipeline.TEXTURED, p, x, t, 0, 0, w, 70, 64, 64);
		g.blit(GuiPipeline.TEXTURED, r, x + w / 2 - 6, t, 0, 0, 12, 70, 64, 64);
		g.blit(GuiPipeline.TEXTURED, r, x, t + 28, 0, 0, w, 12, 64, 64);
		for (int s = -1; s <= 1; s += 2) g.blit(GuiPipeline.TEXTURED, r, x + w / 2 + (s < 0 ? -20 : 2), t - 9, 0, 0, 18, 11, 64, 64);
		g.outline(x, t, w, 70, 0x60000000);
		if (!toText.isEmpty()) {
			g.fill(x + 6, t + 48, x + 12 + font.width(toText), t + 61, 0xFFE9DDC6);
			g.text(font, toText, x + 9, t + 51, 0xFF4A1A1E, false);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
