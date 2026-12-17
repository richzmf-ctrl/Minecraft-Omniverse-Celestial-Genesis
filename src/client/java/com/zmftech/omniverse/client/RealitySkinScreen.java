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
		String[] names = {"Classic (vanilla look)", "RealitySkin Potato", "RealitySkin Lite", "RealitySkin Balanced", "RealitySkin Ultra", "RealitySkin Cinematic"};
		for (int i = 0; i < names.length; i++) {
			int k = i;
			addRenderableWidget(Button.builder(Component.literal(names[i]), b -> apply(k)).pos(this.width / 2 - 100, 30 + i * 22).size(200, 20).build());
		}
		addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).pos(this.width / 2 - 40, this.height - 26).size(80, 20).build());
	}

	private void apply(int preset) {
		Minecraft mc = Minecraft.getInstance();
		PackRepository repo = mc.getResourcePackRepository();
		List<String> sel = new ArrayList<>(repo.getSelectedIds());
		sel.remove(LOW);
		sel.remove(HIGH);
		// 0 Classic, 1 Potato, 2 Lite, 3 Balanced, 4 Ultra, 5 Cinematic
		if (preset == 2 || preset == 3) sel.add(LOW);
		if (preset >= 4) sel.add(HIGH);
		repo.setSelected(sel);
		mc.options.updateResourcePacks(repo);
		int rd = new int[] {mc.options.renderDistance().get(), 6, 8, 10, 12, 16}[preset];
		mc.options.renderDistance().set(rd);
		com.zmftech.omniverse.mc.Omniverse.config().graphicsPreset = new String[] {"CLASSIC", "POTATO", "LITE", "BALANCED", "ULTRA", "CINEMATIC"}[preset];
		com.zmftech.omniverse.mc.Omniverse.saveConfig();
		status = "Applied (render distance " + rd + "). Textures reload in a moment. All gameplay systems stay on in every preset.";
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		this.extractBackground(g);
		super.extractRenderState(g);
		g.centeredText(this.font, "ZMF REALITYSKIN V1", this.width / 2, 12, 0xffa0ffa0);
		g.centeredText(this.font, "Original procedural textures: grass, soil, stone, sand, asphalt, concrete, brick, wood, leaves, snow, glass, furniture, bark.", this.width / 2, 170, 0xffc0c0c0);
		g.centeredText(this.font, "Not yet: shaders, shadows, reflections, human-like 3D models. Ultra/Cinematic = 128px textures + longer view.", this.width / 2, 182, 0xff909090);
		if (!status.isEmpty()) g.centeredText(this.font, status, this.width / 2, this.height - 40, 0xffffcc66);
	}
}
