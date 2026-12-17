package com.zmftech.omniverse.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.PackRepository;

/**
 * RealitySkin Controller: live-switches the built-in RealitySkin texture packs (no new world needed).
 * OFF = vanilla, LOW = 64px textures, HIGH/CINEMATIC = 128px textures (+ longer render distance for Cinematic).
 */
public class RealitySkinScreen extends Screen {
	static final String LOW = "zmf_omniverse:realityskin_low", HIGH = "zmf_omniverse:realityskin_high";
	private String status = "";

	public RealitySkinScreen() {
		super(Component.literal("RealitySkin"));
	}

	@Override
	protected void init() {
		String[] names = {"RealitySkin OFF", "RealitySkin Low", "RealitySkin Balanced", "RealitySkin High", "RealitySkin Cinematic"};
		for (int i = 0; i < names.length; i++) {
			int k = i;
			addRenderableWidget(Button.builder(Component.literal(names[i]), b -> apply(k)).pos(this.width / 2 - 100, 40 + i * 24).size(200, 20).build());
		}
		addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).pos(this.width / 2 - 40, this.height - 26).size(80, 20).build());
	}

	private void apply(int preset) {
		Minecraft mc = Minecraft.getInstance();
		PackRepository repo = mc.getResourcePackRepository();
		List<String> sel = new ArrayList<>(repo.getSelectedIds());
		sel.remove(LOW);
		sel.remove(HIGH);
		if (preset == 1 || preset == 2) sel.add(LOW);
		if (preset >= 3) sel.add(HIGH);
		repo.setSelected(sel);
		mc.options.updateResourcePacks(repo);
		if (preset == 4) mc.options.renderDistance().set(Math.max(12, mc.options.renderDistance().get()));
		status = "Applied. Textures reload in a moment" + (preset == 2 ? " (Balanced = Low textures + vehicles/humans at full detail)" : "") + ".";
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		this.extractBackground(g);
		super.extractRenderState(g);
		g.centeredText(this.font, "ZMF REALITYSKIN V1", this.width / 2, 12, 0xffa0ffa0);
		g.centeredText(this.font, "Original procedural textures for grass, soil, stone, sand, gravel, asphalt, concrete, brick, wood, leaves, snow, glass.", this.width / 2, 170, 0xffc0c0c0);
		g.centeredText(this.font, "Not yet: shaders, shadows, reflections, realistic tree/human models. No RTX/CUDA/paid shaders needed.", this.width / 2, 182, 0xff909090);
		if (!status.isEmpty()) g.centeredText(this.font, status, this.width / 2, this.height - 40, 0xffffcc66);
	}
}
