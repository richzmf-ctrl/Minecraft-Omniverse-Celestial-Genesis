package com.zmftech.realitycraft.client.screen;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import com.zmftech.realitycraft.client.RealityCraftClient;

/** Shared look of all RealityCraft pages: dark panel, page list on the left, red and gold accents. Works with Tab, arrows and Enter. */
public abstract class RcScreen extends Screen {
	static final int GOLD = 0xFFE6C264, RED = 0xFFB5202A, TEXT = 0xFFE9E5DC, DIM = 0xFFA9A69E;
	protected int left, top, panelW, panelH, cx, cw, y;

	protected RcScreen(String key) {
		super(Component.translatable("screen.realitycraft." + key));
	}

	private record Page(String key, Supplier<Screen> open) {
	}

	private static final List<Page> PAGES = List.of(new Page("home", HomeScreen::new), new Page("character", CharacterScreen::new), new Page("graphics", GraphicsScreen::new), new Page("performance", PerformanceScreen::new),
			new Page("environment", EnvironmentScreen::new), new Page("christmas", ChristmasScreen::new), new Page("photo", PhotoScreen::new), new Page("accessibility", AccessibilityScreen::new), new Page("about", AboutScreen::new));

	protected abstract String page();

	@Override
	protected void init() {
		panelW = Math.min(width - 12, 460);
		panelH = Math.min(height - 12, 270);
		left = (width - panelW) / 2;
		top = (height - panelH) / 2;
		cx = left + 104;
		cw = panelW - 112;
		y = top + 30;
		int ny = top + 28;
		for (Page p : PAGES) {
			Button b = addRenderableWidget(Button.builder(Component.translatable("screen.realitycraft." + p.key), q -> minecraft.gui.setScreen(p.open.get())).bounds(left + 6, ny, 90, 20).build());
			b.active = !p.key.equals(page()) && (!p.key.equals("photo") || minecraft.level != null);
			ny += Math.min(22, (panelH - 40) / PAGES.size());
		}
		build();
	}

	protected abstract void build();

	@Override
	public void extractBackground(GuiGraphicsExtractor g) {
		if (minecraft.level == null) super.extractBackground(g);
		g.fill(0, 0, width, height, 0x90080A0E);
		g.fill(left, top, left + panelW, top + panelH, 0xF014161B);
		g.fill(left, top, left + panelW, top + 22, 0xFF1C1F26);
		g.fill(left, top, left + panelW, top + 2, RED);
		g.fill(left, top + 21, left + panelW, top + 22, 0x80E6C264);
		g.fill(left + 100, top + 26, left + 101, top + panelH - 6, 0x30E6C264);
		g.text(font, "REALITYCRAFT", left + 8, top + 7, GOLD);
		g.text(font, title, cx, top + 7, TEXT);
	}

	@Override
	public boolean isPauseScreen() {
		return true;
	}

	@Override
	public void onClose() {
		RealityCraftClient.saveConfig();
		super.onClose();
	}

	// ---- small widget helpers; each places itself on the next row ----

	protected static Component tr(String key, Object... a) {
		return Component.translatable("ui.realitycraft." + key, a);
	}

	protected Button button(Component label, int x, int w, Runnable r) {
		return addRenderableWidget(Button.builder(label, b -> r.run()).bounds(x, y, w, 20).build());
	}

	protected CycleButton<Boolean> toggle(String key, int x, int w, BooleanSupplier get, Consumer<Boolean> set) {
		CycleButton<Boolean> b = CycleButton.onOffBuilder(get.getAsBoolean()).create(x, y, w, 20, tr(key), (q, v) -> set.accept(v));
		b.setTooltip(Tooltip.create(tr(key + ".tip")));
		return addRenderableWidget(b);
	}

	protected static String pretty(Enum<?> e) {
		String s = e.name().toLowerCase(Locale.ROOT).replace('_', ' ');
		return Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	protected <T extends Enum<T>> CycleButton<T> cycle(String key, int x, int w, T[] all, T now, Consumer<T> set) {
		return cycle(key, x, w, Arrays.asList(all), now, v -> Component.literal(pretty(v)), set);
	}

	protected <T> CycleButton<T> cycle(String key, int x, int w, List<T> all, T now, Function<T, Component> name, Consumer<T> set) {
		CycleButton<T> b = CycleButton.<T>builder(name, now).withValues(all).create(x, y, w, 20, tr(key), (q, v) -> set.accept(v));
		return addRenderableWidget(b);
	}

	protected void slider(String key, int x, int w, double min, double max, double now, boolean whole, DoubleConsumer set) {
		addRenderableWidget(new AbstractSliderButton(x, y, w, 20, Component.empty(), (now - min) / (max - min)) {
			{
				updateMessage();
			}

			private double v() {
				double q = min + (max - min) * value;
				return whole ? Math.round(q) : q;
			}

			@Override
			protected void updateMessage() {
				setMessage(tr(key).copy().append(": " + (whole ? String.valueOf((int) v()) : String.format(Locale.ROOT, "%.1f", v()))));
			}

			@Override
			protected void applyValue() {
				set.accept(v());
			}
		});
	}

	protected void row() {
		y += 23;
	}

	/** Two columns inside the content area. */
	protected int half() {
		return (cw - 4) / 2;
	}

	protected int second() {
		return cx + half() + 4;
	}
}
