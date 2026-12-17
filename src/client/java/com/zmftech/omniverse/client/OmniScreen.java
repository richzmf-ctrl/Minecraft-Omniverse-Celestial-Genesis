package com.zmftech.omniverse.client;

import java.util.function.Consumer;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Small shared base for ZMF menus: buttons, clipboard paste, status line, text helpers. */
abstract class OmniScreen extends Screen {
	protected String status = "";
	protected final String heading;

	OmniScreen(String heading) {
		super(Component.literal(heading));
		this.heading = heading;
	}

	protected Button btn(String label, int x, int y, int w, Runnable r) {
		return addRenderableWidget(Button.builder(Component.literal(label), b -> r.run()).pos(x, y).size(w, 20).build());
	}

	protected void closeButton() {
		btn("Close", this.width / 2 - 40, this.height - 24, 80, this::onClose);
	}

	protected String clip() {
		String s = this.minecraft.keyboardHandler.getClipboard();
		return s == null ? "" : s.trim();
	}

	protected void paste(int max, Consumer<String> into) {
		String c = clip();
		if (c.isEmpty()) {
			status = "Copy some text first (Ctrl+C), then press the Paste button.";
			return;
		}
		into.accept(c.length() > max ? c.substring(0, max) : c);
	}

	protected void refresh() {
		rebuildWidgets();
	}

	protected void line(GuiGraphicsExtractor g, String s, int x, int y, int color) {
		int max = Math.max(20, (this.width - x - 6) / 6);
		g.text(this.font, s.length() > max ? s.substring(0, max - 3) + "..." : s, x, y, color);
	}

	protected abstract void body(GuiGraphicsExtractor g);

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		this.extractBackground(g);
		super.extractRenderState(g);
		g.centeredText(this.font, heading, this.width / 2, 8, 0xffa0e0ff);
		body(g);
		if (!status.isEmpty()) g.centeredText(this.font, status.length() > 150 ? status.substring(0, 150) : status, this.width / 2, this.height - 36, 0xffffcc66);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	static <E extends Enum<E>> E next(E e) {
		E[] v = e.getDeclaringClass().getEnumConstants();
		return v[(e.ordinal() + 1) % v.length];
	}
}
