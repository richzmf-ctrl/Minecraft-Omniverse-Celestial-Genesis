package com.zmftech.realitycraft.client.avatar;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.core.AvatarBaker;
import com.zmftech.realitycraft.core.AvatarSpec;
import com.zmftech.realitycraft.core.HumanMesh;
import com.zmftech.realitycraft.core.Portrait;
import com.zmftech.realitycraft.core.SkinAnalyzer;

/** Small pictures of the cast for menus and the memory wall. */
public final class Portraits {
	private static final int SIZE = 96;
	private static final Map<String, Identifier> DONE = new HashMap<>();
	private static final java.util.Set<String> BUSY = new java.util.HashSet<>();
	private static int serial;

	private Portraits() {
	}

	/** Null while the picture is still being drawn. self = use the player's own skin and avatar. */
	public static Identifier get(String avatar, boolean self, boolean grey) {
		Minecraft mc = Minecraft.getInstance();
		AvatarSpec spec = self ? AvatarManager.localSpec() : AvatarSpec.decode(avatar);
		if (spec == null) return null;
		Identifier skin = self && mc.player != null ? mc.player.getSkin().body().texturePath() : null;
		String key = spec.encode() + (skin == null ? "" : skin) + grey;
		Identifier id = DONE.get(key);
		if (id != null || !BUSY.add(key)) return id;
		int[] px = skin == null ? null : AvatarManager.pixels(skin);
		CompletableFuture.supplyAsync(() -> {
			SkinAnalyzer.Result r = px == null ? null : SkinAnalyzer.analyze(px, 64, 64, false);
			AvatarSpec s = AvatarBaker.resolve(spec, r);
			int[] argb = Portrait.render(new HumanMesh(s, 0), AvatarBaker.bake(s, r, 512), 512, SIZE, grey);
			NativeImage img = new NativeImage(SIZE, SIZE, false);
			for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) img.setPixel(x, y, argb[y * SIZE + x]);
			return img;
		}, Util.backgroundExecutor()).whenCompleteAsync((img, err) -> {
			if (err != null) {
				RealityCraft.LOG.warn("A cast portrait could not be drawn", err);
				return;
			}
			Identifier t = RealityCraft.id("portrait/" + serial++);
			TextureResources gpu = TextureResources.from2dImage(() -> "RealityCraft portrait", img);
			img.close();
			mc.getTextureManager().registerProvider(t, new ExternalTextureProvider(gpu));
			DONE.put(key, t);
			BUSY.remove(key);
		}, mc);
		return null;
	}

	public static void clear() {
		for (Identifier id : DONE.values()) Minecraft.getInstance().getTextureManager().release(id);
		DONE.clear();
	}
}
