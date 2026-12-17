package com.zmftech.omniverse.client;

import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import com.zmftech.omniverse.core.human.HumanRecord;
import com.zmftech.omniverse.core.human.NameBank;
import com.zmftech.omniverse.mc.HumanService;

/**
 * ZMF HumanCreator V1. Text fields (name, biography, interests, occupation) are filled from the clipboard:
 * type anywhere, copy, press "Paste". Everything else is chosen with buttons. Characters are fictional AI
 * simulations; a likeness of a real private person must only be created with their permission.
 */
public class HumanCreatorScreen extends Screen {
	private final HumanRecord h = NameBank.stranger(new Random(), 43.2, -77.2);
	private String status = "";
	private static final String[] GENDERS = {"woman", "man", "non-binary", "unspecified"};
	private static final String[] RELS = {"stranger", "acquaintance", "friend", "close friend", "family"};

	public HumanCreatorScreen() {
		super(Component.literal("HumanCreator"));
		h.origin = "created";
		h.biography = "";
	}

	private String clip() {
		String s = this.minecraft.keyboardHandler.getClipboard();
		return s == null ? "" : s.trim();
	}

	@Override
	protected void init() {
		int x = 10, y = 30, w = 150;
		add("Name: paste", x, y, w, () -> {
			String c = clip();
			if (c.isEmpty() || c.length() > 40) {
				status = "Copy a name (max 40 chars) first.";
				return;
			}
			String[] parts = c.split("\\s+", 2);
			h.first = parts[0];
			h.last = parts.length > 1 ? parts[1] : "";
		});
		add("Random name", x + w + 4, y, w, () -> {
			HumanRecord r = NameBank.stranger(new Random(), 43.2, -77.2);
			h.first = r.first;
			h.last = r.last;
		});
		y += 22;
		add("Age -", x, y, 73, () -> h.age = Math.max(1, h.age - 1));
		add("Age +", x + 77, y, 73, () -> h.age = Math.min(110, h.age + 1));
		add("Gender presentation", x + w + 4, y, w, () -> h.gender = GENDERS[(idx(GENDERS, h.gender) + 1) % GENDERS.length]);
		y += 22;
		add("Appearance (skin)", x, y, w, () -> h.skin = NameBank.SKINS[(idx(NameBank.SKINS, h.skin) + 1) % NameBank.SKINS.length]);
		add("Personality", x + w + 4, y, w, () -> h.personality = NameBank.PERSONALITIES[(idx(NameBank.PERSONALITIES, h.personality) + 1) % NameBank.PERSONALITIES.length]);
		y += 22;
		add("Occupation: next", x, y, w, () -> h.occupation = NameBank.JOBS[(idx(NameBank.JOBS, h.occupation) + 1) % NameBank.JOBS.length]);
		add("Occupation: paste", x + w + 4, y, w, () -> h.occupation = cut(clip(), 60));
		y += 22;
		add("Interests: paste", x, y, w, () -> h.interests = cut(clip(), 120));
		add("Biography: paste", x + w + 4, y, w, () -> h.biography = cut(clip(), 1200));
		y += 22;
		add("Relationship to you", x, y, w, () -> h.relationship = RELS[(idx(RELS, h.relationship) + 1) % RELS.length]);
		add("Voice pitch", x + w + 4, y, w, () -> h.voicePitch = h.voicePitch >= 1.3 ? 0.7 : Math.round((h.voicePitch + 0.1) * 10) / 10.0);
		y += 30;
		add("CREATE HUMAN", x, y, w * 2 + 4, this::create);
		addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).pos(this.width / 2 - 40, this.height - 26).size(80, 20).build());
	}

	private void add(String label, int x, int y, int w, Runnable r) {
		addRenderableWidget(Button.builder(Component.literal(label), b -> r.run()).pos(x, y).size(w, 20).build());
	}

	static int idx(String[] a, String v) {
		for (int i = 0; i < a.length; i++) if (a[i].equals(v)) return i;
		return -1;
	}

	static String cut(String s, int n) {
		return s.length() > n ? s.substring(0, n) : s;
	}

	private void create() {
		Minecraft mc = Minecraft.getInstance();
		IntegratedServer s = mc.getSingleplayerServer();
		if (s == null || mc.player == null) {
			status = "HumanCreator needs a singleplayer world in v0.1.1.";
			return;
		}
		if (h.relationship.equals("family")) h.friendship = 50;
		if (h.biography.isBlank()) h.biography = "A fictional " + h.age + "-year-old " + h.occupation + ".";
		java.util.UUID id = mc.player.getUUID();
		s.execute(() -> {
			ServerPlayer p = s.getPlayerList().getPlayer(id);
			if (p != null) HumanService.create(p, h);
		});
		onClose();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		this.extractBackground(g);
		super.extractRenderState(g);
		g.centeredText(this.font, "ZMF HUMANCREATOR V1  -  fictional AI simulation", this.width / 2, 10, 0xffa0e0ff);
		int x = 330, y = 32;
		String[] lines = {"Name: " + h.name(), "Age: " + h.age + "   Gender: " + h.gender, "Skin: " + h.skin + "   Voice pitch: " + h.voicePitch,
				"Personality: " + h.personality, "Occupation: " + h.occupation, "Interests: " + h.interests, "Relationship: " + h.relationship,
				"Biography: " + (h.biography.isBlank() ? "(paste one)" : h.biography)};
		for (String l : lines) {
			g.text(this.font, l.length() > 70 ? l.substring(0, 70) + "..." : l, x, y, 0xffe0e0e0);
			y += 12;
		}
		g.text(this.font, "Real people: only with permission. Characters are labelled as fictional simulations.", 10, this.height - 54, 0xff909090);
		if (!status.isEmpty()) g.centeredText(this.font, status, this.width / 2, this.height - 40, 0xffffcc66);
	}
}
