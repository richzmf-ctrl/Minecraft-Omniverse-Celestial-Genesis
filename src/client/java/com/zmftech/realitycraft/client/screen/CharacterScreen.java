package com.zmftech.realitycraft.client.screen;

import java.util.List;
import java.util.function.IntConsumer;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;

import com.zmftech.realitycraft.client.RealityCraftClient;
import com.zmftech.realitycraft.client.avatar.AvatarManager;
import com.zmftech.realitycraft.core.AvatarSpec;

/** Character creator and wardrobe with a live preview. Every choice is about looks; nothing is guessed about the person. */
public class CharacterScreen extends RcScreen {
	private static final int[] SKINS = {0xF3D3BC, 0xE6B796, 0xD9A27E, 0xC68863, 0xA66B48, 0x8A5A3C, 0x68402B, 0x4A2D20};
	private static final int[] HAIRS = {0x15100E, 0x2A1C14, 0x4A2F1E, 0x6B3F22, 0x8C5A32, 0xB9894F, 0xE0C184, 0x8E3B1C, 0xB8B8BC, 0xF0EEE8, 0xB3202C, 0x2A5FB8, 0xC65FA6, 0x3E8E5A};
	private static final int[] EYES = {0x5A3A20, 0x7A5A30, 0x5B7C8D, 0x3F6FA8, 0x4F7F5A, 0x7D8A8F, 0x8A6A2E, 0x6A4A8E};
	private static final int[] CLOTH = {0xA5232A, 0x1F5A38, 0x23406E, 0xE8E4DA, 0x1E1F22, 0x6B6F75, 0xB88A35, 0x7A3B5E, 0x2F7F86, 0xC96A3A, 0x55614F, 0xD58DA0};
	private AvatarSpec a = AvatarManager.localSpec();
	private int tab;
	private float turn = .45f;

	public CharacterScreen() {
		super("character");
	}

	@Override
	protected String page() {
		return "character";
	}

	private int col() {
		return cx + 112;
	}

	private int colW() {
		return cw - 112;
	}

	private void change(Runnable r) {
		r.run();
		AvatarManager.preview = a.copy();
	}

	private Component colour(int c) {
		return Component.literal("\u2588\u2588\u2588").withColor(c);
	}

	/** Colour picker button. Choosing any colour stops following the Minecraft skin, starting from the colours it had. */
	private void colour(String key, int[] all, int now, IntConsumer set, int x, int w) {
		List<Integer> l = new java.util.ArrayList<>();
		for (int c : all) l.add(c);
		if (!l.contains(now)) l.add(0, now);
		cycle(key, x, w, l, now, this::colour, c -> change(() -> {
			detach();
			set.accept(c);
		}));
	}

	private void detach() {
		if (!a.fromSkin) return;
		AvatarManager.Avatar v = minecraft.player == null ? null : AvatarManager.get(minecraft.player.getSkin(), a);
		if (v != null) {
			a.skin = v.spec.skin;
			a.hair = v.spec.hair;
			a.eyes = v.spec.eyes;
			a.top = v.spec.top;
			a.bottom = v.spec.bottom;
			a.shoes = v.spec.shoes;
		}
		a.fromSkin = false;
	}

	@Override
	protected void build() {
		AvatarManager.preview = a.copy();
		int x = col(), w = colW(), h = (w - 4) / 2, x2 = x + h + 4;
		String[] tabs = {"tab_face", "tab_hair", "tab_clothes"};
		for (int i = 0; i < 3; i++) {
			int t = i;
			button(tr(tabs[i]), x + i * ((w - 8) / 3 + 4), (w - 8) / 3, () -> {
				tab = t;
				rebuildWidgets();
			}).active = tab != i;
		}
		row();
		switch (tab) {
		case 0 -> {
			toggle("from_skin", x, w, () -> a.fromSkin, v -> {
				change(() -> a.fromSkin = v);
				rebuildWidgets();
			});
			row();
			cycle("face", x, h, AvatarSpec.Face.values(), a.face, v -> change(() -> a.face = v));
			cycle("body", x2, h, AvatarSpec.Body.values(), a.body, v -> change(() -> a.body = v));
			row();
			colour("skin", SKINS, a.skin, c -> a.skin = c, x, h);
			colour("eyes", EYES, a.eyes, c -> a.eyes = c, x2, h);
			row();
			cycle("facial_hair", x, h, AvatarSpec.FacialHair.values(), a.facialHair, v -> change(() -> a.facialHair = v));
			toggle("freckles", x2, h, () -> a.freckles, v -> change(() -> a.freckles = v));
			row();
			slider("height", x, w, 94, 104, a.height, true, v -> change(() -> a.height = (int) v));
		}
		case 1 -> {
			cycle("hair_style", x, w, AvatarSpec.Hair.values(), a.hairStyle, v -> change(() -> a.hairStyle = v));
			row();
			colour("hair_color", HAIRS, a.hair, c -> a.hair = c, x, w);
			row();
			cycle("streaks", x, w, AvatarSpec.Streaks.values(), a.streaks, v -> change(() -> a.streaks = v));
			row();
			cycle("hat", x, w, AvatarSpec.Hat.values(), a.hat, v -> change(() -> a.hat = v));
		}
		default -> {
			cycle("top", x, h, AvatarSpec.Top.values(), a.topStyle, v -> change(() -> a.topStyle = v));
			colour("top_color", CLOTH, a.top, c -> a.top = c, x2, h);
			row();
			cycle("bottom", x, h, AvatarSpec.Bottom.values(), a.bottomStyle, v -> change(() -> a.bottomStyle = v));
			colour("bottom_color", CLOTH, a.bottom, c -> a.bottom = c, x2, h);
			row();
			cycle("shoes", x, h, AvatarSpec.Shoes.values(), a.shoeStyle, v -> change(() -> a.shoeStyle = v));
			colour("shoe_color", CLOTH, a.shoes, c -> a.shoes = c, x2, h);
			row();
			cycle("neck", x, h, AvatarSpec.Neck.values(), a.neck, v -> change(() -> a.neck = v));
			toggle("gloves", x2, h, () -> a.gloves, v -> change(() -> a.gloves = v));
		}
		}
		y = top + panelH - 26;
		button(tr("save_avatar"), x, h, () -> {
			RealityCraftClient.CONFIG.avatar = a.encode();
			RealityCraftClient.saveConfig();
			AvatarManager.preview = null;
			RealityCraftClient.sendAvatar();
			onClose();
		});
		button(tr("reset_avatar"), x2, h, () -> {
			a = AvatarManager.automatic(minecraft.getUser().getProfileId());
			rebuildWidgets();
		});
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		int x0 = cx, x1 = cx + 106, y0 = top + 30, y1 = top + panelH - 8;
		g.fillGradient(x0, y0, x1, y1, 0xFF2A2F38, 0xFF171A20);
		if (minecraft.player == null) {
			g.textWithWordWrap(font, tr("need_world"), x0 + 6, y0 + 10, 94, DIM);
			return;
		}
		boolean face = tab < 2;
		EntityRenderState s = minecraft.getEntityRenderDispatcher().extractEntity(minecraft.player, 1f);
		s.lightCoords = LightCoordsUtil.FULL_BRIGHT;
		if (s instanceof LivingEntityRenderState l) {
			l.bodyRot = 180;
			l.yRot = 0;
			l.xRot = 0;
			l.walkAnimationSpeed = 0;
		}
		float scale = face ? (y1 - y0) * 1.25f : (y1 - y0) * .46f;
		// look at the face for face and hair, at the whole body for clothes
		g.entity(s, scale, new Vector3f(0, face ? 1.71f : .93f, 0), new Quaternionf().rotationZ((float) Math.PI).rotateY(turn), null, x0, y0, x1, y1);
		g.centeredText(font, tr("drag_to_turn"), (x0 + x1) / 2, y1 - 11, 0xFF8A8780);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (e.x() > cx && e.x() < cx + 106) {
			turn += (float) dx * .02f;
			return true;
		}
		return super.mouseDragged(e, dx, dy);
	}

	@Override
	public void removed() {
		super.removed();
		AvatarManager.preview = null;
	}
}
