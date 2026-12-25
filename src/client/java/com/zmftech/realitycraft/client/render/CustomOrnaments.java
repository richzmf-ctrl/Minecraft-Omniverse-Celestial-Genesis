package com.zmftech.realitycraft.client.render;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.core.TreeDecor;

/**
 * Pictures the player put into config/realitycraft/ornaments. Only PNG files are read, with strict size limits, and they never leave
 * this computer: other players see the standard custom ornament.
 */
public final class CustomOrnaments {
	public static final int MAX_BYTES = 1 << 20, MAX_SIDE = 512;
	private static final Map<String, Identifier> LOADED = new HashMap<>();
	private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};
	private static int serial;

	private CustomOrnaments() {
	}

	public static Path folder() {
		return RealityCraft.configDir().resolve("ornaments");
	}

	/** Names of valid files, without the extension. */
	public static TreeSet<String> list() {
		TreeSet<String> out = new TreeSet<>();
		try {
			Files.createDirectories(folder());
			try (DirectoryStream<Path> d = Files.newDirectoryStream(folder(), "*.png")) {
				for (Path p : d) {
					String n = p.getFileName().toString();
					n = n.substring(0, n.length() - 4);
					if (n.equals(TreeDecor.cleanName(n)) && problem(p) == null) out.add(n);
				}
			}
		} catch (IOException e) {
			RealityCraft.LOG.warn("Could not read the custom ornament folder", e);
		}
		return out;
	}

	/** Checks type, file size and picture size before anything is decoded. Returns null when the file is fine. */
	static String problem(Path p) throws IOException {
		if (!Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) return "not a regular file";
		if (Files.size(p) > MAX_BYTES) return "larger than 1 MB";
		byte[] h;
		try (InputStream in = Files.newInputStream(p)) {
			h = in.readNBytes(24);
		}
		if (h.length < 24) return "not a PNG";
		for (int i = 0; i < 8; i++) if (h[i] != PNG[i]) return "not a PNG";
		int w = java.nio.ByteBuffer.wrap(h, 16, 4).getInt(), t = java.nio.ByteBuffer.wrap(h, 20, 4).getInt();
		return w < 1 || t < 1 || w > MAX_SIDE || t > MAX_SIDE ? "larger than 512x512" : null;
	}

	static Identifier texture(String name) {
		Identifier fallback = TreeMeshes.tex("item/ornament_custom");
		if (name.isEmpty()) return fallback;
		return LOADED.computeIfAbsent(name, n -> {
			Path p = folder().resolve(n + ".png");
			try {
				// the name can come from another player: only clean names without separators may become a file name
				if (!n.equals(TreeDecor.cleanName(n)) || !Files.exists(p) || problem(p) != null) return fallback;
				try (InputStream in = Files.newInputStream(p); NativeImage img = NativeImage.read(in)) {
					Identifier id = RealityCraft.id("custom_ornament/" + serial++);
					Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(TextureResources.from2dImage(() -> "RealityCraft custom ornament", img)));
					return id;
				}
			} catch (IOException | RuntimeException e) {
				RealityCraft.LOG.warn("Custom ornament {} could not be loaded: {}", n.toLowerCase(Locale.ROOT), e.toString());
				return fallback;
			}
		});
	}

	public static void reload() {
		Identifier fallback = TreeMeshes.tex("item/ornament_custom");
		for (Identifier id : LOADED.values()) if (!id.equals(fallback)) Minecraft.getInstance().getTextureManager().release(id);
		LOADED.clear();
		TreeRenderer.clear();
	}
}
