package com.zmftech.realitycraft;

import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;

import com.zmftech.realitycraft.content.RcContent;
import com.zmftech.realitycraft.net.RcNetwork;

public class RealityCraft implements ModInitializer {
	public static final String MOD_ID = "realitycraft";
	public static final Logger LOG = LoggerFactory.getLogger("RealityCraft");
	public static final ServerConfig SERVER = new ServerConfig();

	public static SoundEvent SOUND_BELLS, SOUND_UNWRAP, SOUND_ORNAMENT, SOUND_FIREPLACE, SOUND_MUSIC_BOX, SOUND_SNOW, SOUND_WIND, SOUND_WRAP;

	/** Opens client screens for blocks. The client replaces this; on a dedicated server it does nothing. */
	public interface ScreenOpener {
		void treeEditor(BlockPos base);

		void giftWrap(BlockPos box);
	}

	public static ScreenOpener screens = new ScreenOpener() {
		@Override
		public void treeEditor(BlockPos base) {
		}

		@Override
		public void giftWrap(BlockPos box) {
		}
	};

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	public static Path configDir() {
		return FabricLoader.getInstance().getConfigDir().resolve("realitycraft");
	}

	private static SoundEvent sound(String name) {
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id(name), SoundEvent.createVariableRangeEvent(id(name)));
	}

	@Override
	public void onInitialize() {
		Path cfg = configDir().resolve("server.properties");
		SERVER.load(cfg);
		try {
			SERVER.save(cfg);
		} catch (java.io.IOException e) {
			LOG.warn("Could not write {}; using the settings in memory", cfg, e);
		}
		SOUND_BELLS = sound("bells");
		SOUND_UNWRAP = sound("unwrap");
		SOUND_WRAP = sound("wrap");
		SOUND_ORNAMENT = sound("ornament");
		SOUND_FIREPLACE = sound("fireplace");
		SOUND_MUSIC_BOX = sound("music_box");
		SOUND_SNOW = sound("snow_step");
		SOUND_WIND = sound("winter_wind");
		RcContent.register();
		RcNetwork.register();
		com.zmftech.realitycraft.show.ShowNet.register();
		com.zmftech.realitycraft.show.ShowManager.register();
		for (RealityModule m : RealityModule.values()) LOG.info("{}: {}", m.title, m.status);
	}

	public static boolean isOperator(Player p) {
		return p.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
	}
}
