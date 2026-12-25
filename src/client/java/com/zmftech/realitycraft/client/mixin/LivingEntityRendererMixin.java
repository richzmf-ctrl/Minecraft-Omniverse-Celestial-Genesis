package com.zmftech.realitycraft.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;

import com.zmftech.realitycraft.client.avatar.AvatarFrame;

/** Skips the block-shaped body when a RealityCraft avatar is drawn instead. Armour, items and capes are separate layers and stay. */
@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
	@Inject(method = "getRenderType", at = @At("HEAD"), cancellable = true)
	private void realitycraft$hideBody(LivingEntityRenderState s, boolean visible, boolean translucent, boolean outline, CallbackInfoReturnable<RenderType> cir) {
		if (visible && s instanceof AvatarRenderState a && a.getData(AvatarFrame.KEY) != null) cir.setReturnValue(null);
	}
}
