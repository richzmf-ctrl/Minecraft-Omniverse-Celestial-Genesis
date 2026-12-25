package com.zmftech.realitycraft.client.avatar;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Pose;

import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;

import com.zmftech.realitycraft.client.RealityCraftClient;
import com.zmftech.realitycraft.core.AvatarSpec;
import com.zmftech.realitycraft.net.RcNetwork;

/** Per-frame avatar data that travels with the vanilla render state. */
public record AvatarFrame(AvatarManager.Avatar avatar, int lod, boolean eyesClosed, boolean busy) {
	public static final RenderStateDataKey<AvatarFrame> KEY = RenderStateDataKey.create(() -> "realitycraft avatar");

	/** Decides during extraction whether this player gets a RealityCraft avatar this frame. */
	public static void extract(Avatar entity, AvatarRenderState state) {
		state.setData(KEY, null);
		if (!RealityCraftClient.CONFIG.humanAvatars || !(entity instanceof AbstractClientPlayer p) || state.isSpectator || state.isInvisible) return;
		Minecraft mc = Minecraft.getInstance();
		boolean self = p == mc.player;
		AvatarSpec spec;
		if (self) spec = AvatarManager.preview != null ? AvatarManager.preview : AvatarManager.localSpec();
		else {
			spec = AvatarSpec.decode(p.getAttached(RcNetwork.AVATAR));
			if (spec == null) spec = AvatarManager.automatic(p.getUUID());
		}
		boolean editing = self && AvatarManager.preview != null;
		int lod = editing ? 0 : RealityCraftClient.CONFIG.profile.lodFor(Math.sqrt(state.distanceToCameraSq));
		if (lod > 2) return;
		AvatarManager.Avatar a = AvatarManager.get(state.skin, spec);
		if (a == null) return;
		// a blink every few seconds, at a different moment for every player
		int cycle = Math.floorMod(p.tickCount + p.getId() * 31, 83);
		boolean closed = state.hasPose(Pose.SLEEPING) || RealityCraftClient.CONFIG.blinking && (cycle < 3 || cycle == 41 || cycle == 42);
		state.setData(KEY, new AvatarFrame(a, lod, closed, p.isUsingItem() || p.isSwinging()));
	}
}
