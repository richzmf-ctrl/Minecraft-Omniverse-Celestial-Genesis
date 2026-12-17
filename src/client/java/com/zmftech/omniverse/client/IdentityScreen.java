package com.zmftech.omniverse.client;

import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;

import com.zmftech.omniverse.core.human.HumanRecord;
import com.zmftech.omniverse.mc.HumanService;

/** Human Identity Viewer: inspect, edit (biography from clipboard), mute, reset memories, delete. */
public class IdentityScreen extends Screen {
	private final UUID id;

	public IdentityScreen(UUID id) {
		super(Component.literal("Identity"));
		this.id = id;
	}

	HumanRecord rec() {
		return HumanService.store() == null ? null : HumanService.store().get(id);
	}

	@Override
	protected void init() {
		int y = this.height - 50;
		btn("Biography: paste", 10, y, () -> {
			String c = this.minecraft.keyboardHandler.getClipboard();
			HumanRecord h = rec();
			if (h != null && c != null && !c.isBlank()) h.biography = c.trim();
		});
		btn("Mute / unmute", 134, y, () -> {
			HumanRecord h = rec();
			if (h != null) h.muted = !h.muted;
		});
		btn("Reset memories", 258, y, () -> {
			HumanRecord h = rec();
			if (h != null) {
				h.memories.clear();
				h.history.clear();
			}
		});
		btn("Delete human", 382, y, () -> {
			IntegratedServer s = Minecraft.getInstance().getSingleplayerServer();
			if (s != null) s.execute(() -> HumanService.delete(s.overworld(), id));
			onClose();
		});
		btn("VoiceDNA", 10, y - 24, () -> Minecraft.getInstance().gui.setScreen(new VoiceEditorScreen(id)));
		btn("Duplicate", 134, y - 24, () -> Srv.run(p -> {
			HumanRecord h = rec();
			if (h != null) HumanService.create(p, h.duplicate());
		}));
		btn("Add to my household", 258, y - 24, () -> Srv.run(p -> {
			HumanRecord h = rec();
			if (h != null) com.zmftech.omniverse.mc.HomeService.addToHousehold(p, h);
		}));
		addRenderableWidget(Button.builder(Component.literal("Close"), b -> {
			if (HumanService.store() != null) HumanService.store().save();
			onClose();
		}).pos(this.width / 2 - 40, this.height - 26).size(80, 20).build());
	}

	private void btn(String l, int x, int y, Runnable r) {
		addRenderableWidget(Button.builder(Component.literal(l), b -> r.run()).pos(x, y).size(120, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		this.extractBackground(g);
		super.extractRenderState(g);
		HumanRecord h = rec();
		if (h == null) {
			g.centeredText(this.font, "No record (singleplayer only in v0.1.1).", this.width / 2, 40, 0xffff8080);
			return;
		}
		int y = 10;
		String[] head = {h.name() + "  (fictional AI simulation, " + h.origin + ")", "Age " + h.age + " | " + h.gender + " | " + h.occupation + " | " + h.personality + " | now: " + h.activityAt(java.time.LocalTime.now().getHour()),
				"Looks: " + com.zmftech.omniverse.core.human.Appearance.describe(h) + " | voice: " + h.voice.voice + ", " + h.voice.tone,
				"Interests: " + h.interests, "Relationship: " + h.relationship + " (score " + h.friendship + ")" + (h.muted ? " | MUTED" : ""),
				String.format(java.util.Locale.ROOT, "Home: %.0f, %.0f, %.0f  (%.4f, %.4f)  universe: %s", h.homeX, h.homeY, h.homeZ, h.homeLat, h.homeLon, h.universe),
				"Biography: " + h.biography, "", "Memories (" + h.memories.size() + "):"};
		for (String l : head) {
			g.text(this.font, l.length() > 110 ? l.substring(0, 110) + "..." : l, 10, y, 0xffe0e0e0);
			y += 11;
		}
		for (int i = Math.max(0, h.memories.size() - 6); i < h.memories.size(); i++) {
			g.text(this.font, "- " + h.memories.get(i), 14, y, 0xffb0c8ff);
			y += 11;
		}
		g.text(this.font, "Recent conversation:", 10, y + 4, 0xffe0e0e0);
		y += 15;
		for (int i = Math.max(0, h.history.size() - 6); i < h.history.size(); i++) {
			String l = h.history.get(i);
			g.text(this.font, l.length() > 110 ? l.substring(0, 110) + "..." : l, 14, y, 0xffc0c0c0);
			y += 11;
		}
	}
}
