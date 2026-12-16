package com.zmftech.omniverse.client;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import com.zmftech.omniverse.core.food.KitchenCatalog;
import com.zmftech.omniverse.mc.KitchenService;

/** Recipe menu of one appliance. Green = you have everything; click to cook. */
public class ApplianceScreen extends Screen {
	private final String appliance;
	private final List<KitchenCatalog.Recipe> recipes;
	private int page;
	private String status = "";
	private static final int PER_PAGE = 10;

	public ApplianceScreen(String appliance) {
		super(Component.literal("Appliance"));
		this.appliance = appliance;
		this.recipes = KitchenService.recipesFor(appliance);
	}

	@Override
	protected void init() {
		Minecraft mc = Minecraft.getInstance();
		for (int i = 0; i < PER_PAGE; i++) {
			int k = page * PER_PAGE + i;
			if (k >= recipes.size()) break;
			KitchenCatalog.Recipe r = recipes.get(k);
			String miss = mc.player == null ? "?" : KitchenService.missing(mc.player, r);
			String label = (miss.isEmpty() ? "\u00a7a" : "\u00a77") + r.name() + (r.country().isEmpty() ? "" : " - " + r.country());
			Button b = addRenderableWidget(Button.builder(Component.literal(label), btn -> cook(r)).pos(this.width / 2 - 150, 34 + i * 22).size(300, 20).build());
			b.active = miss.isEmpty();
		}
		addRenderableWidget(Button.builder(Component.literal("< Prev"), b -> {
			page = Math.max(0, page - 1);
			rebuildWidgets();
		}).pos(this.width / 2 - 150, this.height - 28).size(70, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).pos(this.width / 2 - 35, this.height - 28).size(70, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Next >"), b -> {
			page = Math.min(Math.max(0, (recipes.size() - 1) / PER_PAGE), page + 1);
			rebuildWidgets();
		}).pos(this.width / 2 + 80, this.height - 28).size(70, 20).build());
	}

	private void cook(KitchenCatalog.Recipe r) {
		Minecraft mc = Minecraft.getInstance();
		IntegratedServer s = mc.getSingleplayerServer();
		if (s == null || mc.player == null) {
			status = "On servers: sneak + right-click the appliance to cook.";
			return;
		}
		java.util.UUID id = mc.player.getUUID();
		s.execute(() -> {
			ServerPlayer sp = s.getPlayerList().getPlayer(id);
			if (sp != null) KitchenService.cook(sp, r);
		});
		status = "Cooking " + r.name() + "...";
		mc.execute(this::rebuildWidgets);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		this.extractBackground(g);
		super.extractRenderState(g);
		g.centeredText(this.font, appliance.replace('_', ' ').toUpperCase() + "  -  " + recipes.size() + " recipes  (page " + (page + 1) + ")", this.width / 2, 12, 0xffffd890);
		Minecraft mc = Minecraft.getInstance();
		int y = 34;
		for (int i = 0; i < PER_PAGE; i++) {
			int k = page * PER_PAGE + i;
			if (k >= recipes.size() || mc.player == null) break;
			String miss = KitchenService.missing(mc.player, recipes.get(k));
			if (!miss.isEmpty() && this.width > 520) g.text(this.font, "needs " + (miss.length() > 40 ? miss.substring(0, 40) + "..." : miss), this.width / 2 + 156, y + 6, 0xffb0b0b0);
			y += 22;
		}
		if (!status.isEmpty()) g.centeredText(this.font, status, this.width / 2, this.height - 42, 0xffffcc66);
	}
}
