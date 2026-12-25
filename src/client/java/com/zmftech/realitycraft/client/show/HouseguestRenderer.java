package com.zmftech.realitycraft.client.show;

import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;

import com.zmftech.realitycraft.client.RealityCraftClient;
import com.zmftech.realitycraft.client.avatar.AvatarFrame;
import com.zmftech.realitycraft.client.avatar.AvatarLayer;
import com.zmftech.realitycraft.client.avatar.AvatarManager;
import com.zmftech.realitycraft.core.AvatarSpec;
import com.zmftech.realitycraft.show.HouseguestEntity;

/** Draws houseguests with the same human mesh and animation as players. */
public class HouseguestRenderer extends LivingEntityRenderer<HouseguestEntity, AvatarRenderState, PlayerModel> {
	public HouseguestRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new PlayerModel(ctx.bakeLayer(ModelLayers.PLAYER), false), .45f);
		addLayer(new AvatarLayer(this));
	}

	@Override
	public AvatarRenderState createRenderState() {
		return new AvatarRenderState();
	}

	@Override
	public Identifier getTextureLocation(AvatarRenderState s) {
		return s.skin.body().texturePath();
	}

	@Override
	public void extractRenderState(HouseguestEntity e, AvatarRenderState s, float partial) {
		super.extractRenderState(e, s, partial);
		HumanoidMobRenderer.extractHumanoidRenderState(e, s, partial, itemModelResolver);
		s.skin = DefaultPlayerSkin.getDefaultSkin();
		s.id = e.getId();
		s.isPassenger = e.sitting();
		s.setData(AvatarFrame.KEY, null);
		AvatarSpec spec = AvatarSpec.decode(e.avatar());
		if (spec == null || s.isInvisible) return;
		int lod = Math.min(2, RealityCraftClient.CONFIG.profile.lodFor(Math.sqrt(s.distanceToCameraSq)));
		AvatarManager.Avatar a = AvatarManager.get(s.skin, spec);
		if (a == null) return;
		int cycle = Math.floorMod(e.tickCount + e.getId() * 31, 83);
		s.setData(AvatarFrame.KEY, new AvatarFrame(a, lod, RealityCraftClient.CONFIG.blinking && (cycle < 3 || cycle == 41), false));
	}
}
