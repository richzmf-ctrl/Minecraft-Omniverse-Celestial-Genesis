package com.zmftech.realitycraft.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Camera;

import com.zmftech.realitycraft.client.RealityCraftClient;

/** Photo mode zoom. */
@Mixin(Camera.class)
abstract class CameraMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void realitycraft$zoom(float partial, CallbackInfoReturnable<Float> cir) {
		if (RealityCraftClient.photo != null) cir.setReturnValue(RealityCraftClient.photo.fov());
	}
}
