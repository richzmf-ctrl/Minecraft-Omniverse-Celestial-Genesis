package com.zmftech.realitycraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;

import org.joml.Quaternionf;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

import com.zmftech.realitycraft.block.DecorBlock;
import com.zmftech.realitycraft.block.PlateBlockEntity;

/** Food lying on a serving plate. */
public class PlateRenderer implements BlockEntityRenderer<PlateBlockEntity, PlateRenderer.State> {
	public static final class State extends BlockEntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float yaw;
	}

	private final ItemModelResolver items;

	public PlateRenderer(BlockEntityRendererProvider.Context ctx) {
		items = ctx.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(PlateBlockEntity p, State s, float partial, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay c) {
		BlockEntityRenderState.extractBase(p, s, c);
		s.yaw = -p.getBlockState().getValue(DecorBlock.FACING).toYRot() * (float) (Math.PI / 180);
		items.updateForTopItem(s.item, p.food(), ItemDisplayContext.FIXED, p.getLevel(), null, (int) p.getBlockPos().asLong());
	}

	@Override
	public void submit(State s, PoseStack ps, SubmitNodeCollector out, CameraRenderState cam) {
		if (s.item.isEmpty()) return;
		ps.pushPose();
		ps.translate(.5, .065, .5);
		ps.rotate(new Quaternionf().rotationY(s.yaw).rotateX((float) (Math.PI / 2)));
		ps.scale(.5f, .5f, .5f);
		s.item.submit(ps, out, s.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		ps.popPose();
	}
}
