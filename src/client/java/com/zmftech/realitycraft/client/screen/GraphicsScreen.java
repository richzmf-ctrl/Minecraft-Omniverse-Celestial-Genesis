package com.zmftech.realitycraft.client.screen;

import java.util.List;

import net.minecraft.network.chat.Component;

import com.zmftech.realitycraft.client.ClientConfig;
import com.zmftech.realitycraft.client.Looks;
import com.zmftech.realitycraft.client.Performance;
import com.zmftech.realitycraft.client.RealityCraftClient;
import com.zmftech.realitycraft.core.QualityProfile;

public class GraphicsScreen extends RcScreen {
	public GraphicsScreen() {
		super("graphics");
	}

	@Override
	protected String page() {
		return "graphics";
	}

	@Override
	protected void build() {
		ClientConfig c = RealityCraftClient.CONFIG;
		cycle("profile", cx, cw, QualityProfile.values(), c.profile, p -> c.profile = p).setTooltip(net.minecraft.client.gui.components.Tooltip.create(tr("profile.tip")));
		row();
		button(tr("apply_profile"), cx, cw, () -> Performance.apply(c.profile));
		row();
		toggle("materials", cx, half(), () -> c.materials, v -> {
			c.materials = v;
			Performance.syncMaterials();
		});
		toggle("human_avatars", second(), half(), () -> c.humanAvatars, v -> c.humanAvatars = v);
		row();
		toggle("color_grade", cx, half(), () -> c.colorGrade, v -> c.colorGrade = v);
		cycle("look", second(), half(), List.of(Looks.IDS), c.look, s -> Component.translatable("look.realitycraft." + s), s -> c.look = s);
		row();
		toggle("realistic_hands", cx, half(), () -> c.realisticHands, v -> c.realisticHands = v);
		toggle("tree_glow", second(), half(), () -> c.treeGlow, v -> c.treeGlow = v);
		row();
		toggle("animate_joints", cx, half(), () -> c.animateJoints, v -> c.animateJoints = v);
		toggle("hair_motion", second(), half(), () -> c.hairMotion, v -> c.hairMotion = v);
	}
}
