package com.zmftech.realitycraft.client.mixin;

import java.util.concurrent.CompletableFuture;

import com.mojang.blaze3d.platform.NativeImage;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.core.ClientAsset;

import com.zmftech.realitycraft.client.avatar.AvatarManager;

/** Reads the pixels of skins the game has already downloaded through its own channels. No extra requests are made. */
@Mixin(SkinTextureDownloader.class)
abstract class SkinTextureDownloaderMixin {
	@Inject(method = "registerTextureInManager", at = @At("HEAD"))
	private void realitycraft$capture(ClientAsset.Texture texture, NativeImage image, CallbackInfoReturnable<CompletableFuture<ClientAsset.Texture>> cir) {
		AvatarManager.capture(texture.texturePath(), image);
	}
}
