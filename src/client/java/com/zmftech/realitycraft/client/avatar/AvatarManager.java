package com.zmftech.realitycraft.client.avatar;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.client.RealityCraftClient;
import com.zmftech.realitycraft.core.AvatarBaker;
import com.zmftech.realitycraft.core.AvatarSpec;
import com.zmftech.realitycraft.core.HumanMesh;
import com.zmftech.realitycraft.core.SkinAnalyzer;

/** Turns skins into avatars on worker threads and keeps the finished ones. */
public final class AvatarManager {
	/** A finished avatar: one texture and three meshes. */
	public static final class Avatar {
		public final HumanMesh[] lods = new HumanMesh[3];
		public final AvatarSpec spec;
		public Identifier texture;
		int size;

		Avatar(AvatarSpec s) {
			spec = s;
		}
	}

	private static final class Entry {
		Avatar ready;
		boolean failed;
		long lastUse;
	}

	private static final int MAX = 48;
	private static final Map<String, Entry> CACHE = new HashMap<>();
	/** ARGB pixels of downloaded skins, captured when the game registers them. */
	private static final Map<Identifier, int[]> SKINS = new LinkedHashMap<>();
	private static int serial, drawn;
	public static int drawnLastFrame;
	/** Avatar being edited in the character creator. */
	public static AvatarSpec preview;

	private AvatarManager() {
	}

	public static void capture(Identifier id, NativeImage img) {
		if (img == null || img.getWidth() != 64 || img.getHeight() != 64) return;
		int[] px = img.getPixels();
		synchronized (SKINS) {
			SKINS.put(id, px);
			while (SKINS.size() > 256) SKINS.remove(SKINS.keySet().iterator().next());
		}
	}

	private static int[] pixels(Identifier id) {
		synchronized (SKINS) {
			int[] p = SKINS.get(id);
			if (p != null) return p;
		}
		// built-in default skins are ordinary resources
		var res = Minecraft.getInstance().getResourceManager().getResource(id);
		if (res.isEmpty()) return null;
		try (InputStream in = res.get().open(); NativeImage img = NativeImage.read(in)) {
			capture(id, img);
		} catch (java.io.IOException e) {
			return null;
		}
		synchronized (SKINS) {
			return SKINS.get(id);
		}
	}

	private static final AvatarSpec.Hair[] AUTO_HAIR = {AvatarSpec.Hair.MESSY, AvatarSpec.Hair.SHORT, AvatarSpec.Hair.WAVY, AvatarSpec.Hair.SIDE_PART, AvatarSpec.Hair.MIDDLE_PART, AvatarSpec.Hair.CURLY};

	/** Default for players who never opened the creator: colours from the skin, a hairstyle picked by player id for variety. */
	public static AvatarSpec automatic(UUID id) {
		AvatarSpec s = new AvatarSpec();
		s.hairStyle = AUTO_HAIR[Math.floorMod(id.hashCode(), AUTO_HAIR.length)];
		return s;
	}

	public static AvatarSpec localSpec() {
		AvatarSpec s = AvatarSpec.decode(RealityCraftClient.CONFIG.avatar);
		return s != null ? s : automatic(Minecraft.getInstance().getUser().getProfileId());
	}

	/** Returns null while the avatar is still being made; the vanilla model is shown meanwhile. */
	public static Avatar get(PlayerSkin skin, AvatarSpec spec) {
		int size = RealityCraftClient.CONFIG.profile.texture >= 128 ? 512 : 256;
		Identifier tex = skin.body().texturePath();
		String key = tex + "|" + spec.encode() + "|" + size;
		Entry e = CACHE.get(key);
		if (e == null) {
			e = new Entry();
			CACHE.put(key, e);
			make(e, tex, skin.model() == PlayerModelType.SLIM, spec, size);
			trim();
		}
		e.lastUse = System.nanoTime();
		return e.ready;
	}

	private static void make(Entry e, Identifier tex, boolean slim, AvatarSpec spec, int size) {
		int[] px = pixels(tex);
		CompletableFuture.supplyAsync(() -> {
			SkinAnalyzer.Result r = px == null ? null : SkinAnalyzer.analyze(px, 64, 64, slim);
			AvatarSpec s = AvatarBaker.resolve(spec, r);
			Avatar a = new Avatar(s);
			for (int i = 0; i < 3; i++) a.lods[i] = new HumanMesh(s, i);
			int[] argb = AvatarBaker.bake(s, r, size);
			NativeImage img = new NativeImage(size, size, false);
			for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) img.setPixel(x, y, argb[y * size + x]);
			a.size = size;
			return Map.entry(a, img);
		}, Util.backgroundExecutor()).whenCompleteAsync((r, err) -> {
			if (err != null) {
				e.failed = true;
				RealityCraft.LOG.warn("Avatar for {} could not be made; keeping the vanilla model", tex, err);
				return;
			}
			Avatar a = r.getKey();
			a.texture = RealityCraft.id("avatar/" + serial++);
			TextureResources gpu = TextureResources.from2dImage(() -> "RealityCraft avatar", r.getValue());
			r.getValue().close();
			Minecraft.getInstance().getTextureManager().registerProvider(a.texture, new ExternalTextureProvider(gpu));
			e.ready = a;
		}, Minecraft.getInstance());
	}

	private static void trim() {
		while (CACHE.size() > MAX) {
			String oldest = null;
			long t = Long.MAX_VALUE;
			for (var x : CACHE.entrySet()) if (x.getValue().lastUse < t && x.getValue().ready != null) {
				t = x.getValue().lastUse;
				oldest = x.getKey();
			}
			if (oldest == null) return;
			release(CACHE.remove(oldest));
		}
	}

	private static void release(Entry e) {
		if (e.ready != null) Minecraft.getInstance().getTextureManager().release(e.ready.texture);
	}

	public static void clear() {
		Iterator<Entry> it = CACHE.values().iterator();
		while (it.hasNext()) {
			Entry e = it.next();
			if (e.ready == null && !e.failed) continue; // still being made
			release(e);
			it.remove();
		}
	}

	public static long textureBytes() {
		long n = 0;
		for (Entry e : CACHE.values()) if (e.ready != null) n += 4L * e.ready.size * e.ready.size;
		return n;
	}

	static void countDrawn() {
		drawn++;
	}

	public static void endFrame() {
		drawnLastFrame = drawn;
		drawn = 0;
	}
}
