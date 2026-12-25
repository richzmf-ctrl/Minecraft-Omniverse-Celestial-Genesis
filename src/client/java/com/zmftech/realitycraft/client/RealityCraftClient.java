package com.zmftech.realitycraft.client;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.block.TreeBlockEntity;
import com.zmftech.realitycraft.block.GiftBoxBlockEntity;
import com.zmftech.realitycraft.client.avatar.AvatarLayer;
import com.zmftech.realitycraft.client.avatar.AvatarManager;
import com.zmftech.realitycraft.client.render.PlateRenderer;
import com.zmftech.realitycraft.client.render.TreeRenderer;
import com.zmftech.realitycraft.client.screen.GiftWrapScreen;
import com.zmftech.realitycraft.client.screen.HomeScreen;
import com.zmftech.realitycraft.client.screen.PhotoScreen;
import com.zmftech.realitycraft.client.screen.TreeEditorScreen;
import com.zmftech.realitycraft.content.RcContent;
import com.zmftech.realitycraft.net.RcNetwork;

public class RealityCraftClient implements ClientModInitializer {
	public static final ClientConfig CONFIG = new ClientConfig();
	private static KeyMapping keyMenu, keyPhoto, keyDashboard, keyShow;
	/** Set while photo mode is open; overrides the everyday look. */
	public static PhotoScreen photo;

	private static Path file() {
		return RealityCraft.configDir().resolve("client.properties");
	}

	public static void saveConfig() {
		try {
			CONFIG.save(file());
		} catch (IOException e) {
			RealityCraft.LOG.warn("Could not save RealityCraft client settings", e);
		}
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	@Override
	public void onInitializeClient() {
		CONFIG.load(file());
		FabricLoader.getInstance().getModContainer(RealityCraft.MOD_ID).ifPresent(mod -> {
			ResourceLoader.registerBuiltinPack(RealityCraft.id("realitycraft_materials_64"), mod, Component.literal("RealityCraft Materials 64x (low-end)"), PackActivationType.DEFAULT_ENABLED);
			ResourceLoader.registerBuiltinPack(RealityCraft.id("realitycraft_materials_128"), mod, Component.literal("RealityCraft Materials 128x"), PackActivationType.NORMAL);
		});
		BlockEntityRenderers.register((WritableRegistry) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, RcContent.TREE_ENTITY, TreeRenderer::new);
		BlockEntityRenderers.register((WritableRegistry) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, RcContent.PLATE_ENTITY, PlateRenderer::new);
		EntityRenderers.register((Registry) BuiltInClientRegistries.ENTITY_RENDERER, RcContent.SEAT, NoopRenderer::new);
		EntityRenderers.register((Registry) BuiltInClientRegistries.ENTITY_RENDERER, RcContent.HOUSEGUEST, com.zmftech.realitycraft.client.show.HouseguestRenderer::new);
		BlockEntityRenderers.register((WritableRegistry) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, RcContent.PORTRAIT_ENTITY, com.zmftech.realitycraft.client.show.PortraitRenderer::new);
		com.zmftech.realitycraft.client.show.ClientShow.register();
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
			if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> a) helper.register(new AvatarLayer(a));
		});

		KeyMapping.Category cat = KeyMapping.Category.register(RealityCraft.id("main"));
		keyMenu = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.realitycraft.menu", InputConstants.KEY_K, cat));
		keyPhoto = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.realitycraft.photo", InputConstants.KEY_H, cat));
		keyDashboard = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.realitycraft.dashboard", InputConstants.KEY_F9, cat));
		keyShow = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.realitycraft.show", InputConstants.KEY_J, cat));

		RealityCraft.screens = new RealityCraft.ScreenOpener() {
			@Override
			public void treeEditor(BlockPos base) {
				Minecraft mc = Minecraft.getInstance();
				if (mc.level != null && mc.level.getBlockEntity(base) instanceof TreeBlockEntity) mc.gui.setScreen(new TreeEditorScreen(base));
			}

			@Override
			public void giftWrap(BlockPos box) {
				Minecraft mc = Minecraft.getInstance();
				if (mc.level != null && mc.level.getBlockEntity(box) instanceof GiftBoxBlockEntity) mc.gui.setScreen(new GiftWrapScreen(box));
			}
		};
		ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> sendAvatar());
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> {
			AvatarManager.clear();
			Performance.cancelWizard();
			com.zmftech.realitycraft.client.avatar.Portraits.clear();
			com.zmftech.realitycraft.client.show.ClientShow.view = null;
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (keyMenu.consumeClick()) mc.gui.setScreen(new HomeScreen());
			while (keyPhoto.consumeClick()) if (mc.level != null) mc.gui.setScreen(new PhotoScreen());
			while (keyShow.consumeClick()) openShow();
			while (keyDashboard.consumeClick()) {
				CONFIG.dashboard = !CONFIG.dashboard;
				saveConfig();
			}
			Atmosphere.tick(mc);
			Performance.tick(mc);
		});
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, RealityCraft.id("dashboard"), Performance::hud);
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, RealityCraft.id("show"), com.zmftech.realitycraft.client.show.ClientShow::hud);
	}

	/** Asks the server for the show; it answers by opening the screen. */
	public static void openShow() {
		Minecraft mc = Minecraft.getInstance();
		if (com.zmftech.realitycraft.client.show.ClientShow.available()) com.zmftech.realitycraft.client.show.ClientShow.send(com.zmftech.realitycraft.show.ShowNet.Action.OPEN);
		else if (mc.player != null) mc.player.sendOverlayMessage(Component.translatable("ui.realitycraft.show_unavailable"));
	}

	/** Shares the chosen avatar when the server has RealityCraft; otherwise it stays on this computer only. */
	public static void sendAvatar() {
		if (Minecraft.getInstance().getConnection() == null || !ClientPlayNetworking.canSend(RcNetwork.AvatarPayload.TYPE)) return;
		ClientPlayNetworking.send(new RcNetwork.AvatarPayload(AvatarManager.localSpec().encode()));
	}

	/** Adds the active colour look to the post effects the game wants to run this frame. */
	public static List<Identifier> withLook(List<Identifier> requested) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return requested;
		Identifier fx = photo != null ? photo.effect() : CONFIG.colorGrade ? Looks.effect(CONFIG.look, 0) : null;
		if (fx == null) return requested;
		List<Identifier> l = new java.util.ArrayList<>(requested);
		l.add(fx);
		return l;
	}
}
