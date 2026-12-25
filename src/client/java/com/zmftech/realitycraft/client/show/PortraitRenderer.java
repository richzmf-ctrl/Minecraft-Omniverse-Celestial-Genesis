package com.zmftech.realitycraft.client.show;

import com.mojang.blaze3d.vertex.PoseStack;

import org.joml.Quaternionf;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import com.zmftech.realitycraft.block.DecorBlock;
import com.zmftech.realitycraft.block.PortraitBlockEntity;
import com.zmftech.realitycraft.client.avatar.Portraits;
import com.zmftech.realitycraft.core.show.Guest;
import com.zmftech.realitycraft.core.show.View;

/** The memory wall: each frame shows a houseguest, in grey once they have been evicted. */
public class PortraitRenderer implements BlockEntityRenderer<PortraitBlockEntity, PortraitRenderer.State> {
	public static final class State extends BlockEntityRenderState {
		Identifier picture;
		float yaw;
	}

	public PortraitRenderer(BlockEntityRendererProvider.Context ctx) {
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(PortraitBlockEntity p, State s, float partial, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay c) {
		BlockEntityRenderState.extractBase(p, s, c);
		s.picture = null;
		s.yaw = (float) Math.toRadians(180 - p.getBlockState().getValue(DecorBlock.FACING).toYRot());
		View v = ClientShow.view;
		if (v == null || p.slot() >= v.cast.size()) return;
		View.Card g = v.cast.get(p.slot());
		s.picture = Portraits.get(g.avatar, g.human, g.status == Guest.Status.OUT || g.status == Guest.Status.JURY);
	}

	@Override
	public void submit(State s, PoseStack ps, SubmitNodeCollector out, CameraRenderState cam) {
		if (s.picture == null) return;
		ps.pushPose();
		ps.translate(.5, .5, .5);
		ps.rotate(new Quaternionf().rotationY(s.yaw));
		int light = s.lightCoords;
		out.submitCustomGeometry(ps, RenderTypes.entityCutout(s.picture), (pose, vc) -> {
			float r = .40f, z = .41f;
			float[][] q = {{r, r, 0, 0}, {r, -r, 0, 1}, {-r, -r, 1, 1}, {-r, r, 1, 0}};
			for (float[] p : q) vc.addVertex(pose, p[0], p[1], z).setColor(0xFFFFFFFF).setUv(p[2], p[3]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, .6f, -.8f);
		});
		ps.popPose();
	}
}
