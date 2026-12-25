package com.zmftech.realitycraft.client.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;

import com.zmftech.realitycraft.client.RealityCraftClient;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@ModifyVariable(method = "preparePostEffects", at = @At("HEAD"), argsOnly = true)
	private List<Identifier> realitycraft$look(List<Identifier> requested) {
		return RealityCraftClient.withLook(requested);
	}
}
