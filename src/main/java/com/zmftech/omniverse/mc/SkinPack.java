package com.zmftech.omniverse.mc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import javax.imageio.ImageIO;

import net.fabricmc.loader.api.FabricLoader;

import com.zmftech.omniverse.core.human.Appearance;
import com.zmftech.omniverse.core.human.HumanRecord;

/**
 * Generated human skins live in a small local resource pack folder (resourcepacks/ZMF Omniverse Humans) that the
 * game enables automatically; nothing is downloaded. One 64x64 PNG (~2 KB) per customised human.
 */
public final class SkinPack {
	private SkinPack() {
	}

	public static final String PACK_DIR = "ZMF Omniverse Humans";
	public static volatile Runnable onChanged = () -> {
	};

	public static Path root() {
		return FabricLoader.getInstance().getGameDir().resolve("resourcepacks").resolve(PACK_DIR);
	}

	static Path file(UUID id) {
		return root().resolve("assets/zmf_omniverse/textures/entity/human/" + id + ".png");
	}

	public static boolean exists(UUID id) {
		return Files.exists(file(id));
	}

	public static Path write(HumanRecord h) throws Exception {
		Path f = file(h.id);
		Files.createDirectories(f.getParent());
		Path meta = root().resolve("pack.mcmeta");
		if (!Files.exists(meta)) Files.writeString(meta, "{\"pack\":{\"description\":\"ZMF Omniverse generated human skins (local, original)\",\"min_format\":104,\"max_format\":200}}", StandardCharsets.UTF_8);
		ImageIO.write(Appearance.composeSkin(h), "png", f.toFile());
		h.traits.put("customSkin", "composed");
		onChanged.run();
		return f;
	}
}
