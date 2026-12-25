package com.zmftech.realitycraft.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;

import com.zmftech.realitycraft.client.avatar.AvatarFrame;
import com.zmftech.realitycraft.client.avatar.AvatarLayer;

@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void realitycraft$extract(Avatar entity, AvatarRenderState state, float partial, CallbackInfo ci) {
		AvatarFrame.extract(entity, state);
	}

	@Inject(method = "submitHand", at = @At("HEAD"), cancellable = true)
	private void realitycraft$hand(PoseStack ps, SubmitNodeCollector out, int light, Identifier skin, ModelPart arm, boolean sleeve, CallbackInfo ci) {
		PlayerModel m = ((AvatarRenderer<?>) (Object) this).getModel();
		if (AvatarLayer.submitHand(ps, out, light, arm, arm == m.rightArm)) ci.cancel();
	}
}
