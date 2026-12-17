package com.zmftech.omniverse.mc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;

import com.zmftech.omniverse.core.data.OmniStats;
import com.zmftech.omniverse.core.plan.ChunkPlanner;
import com.zmftech.omniverse.core.vehicle.VehicleCatalog;

public class OmniverseMod implements ModInitializer {
	public static final Logger LOG = LoggerFactory.getLogger("ZMF Omniverse");

	public static Item EARTH_ATLAS;
	public static Item CELESTIAL_CONTROLLER;
	public static Item DATA_MANAGER;
	public static Holder<SoundEvent> GENESIS_SCORE;

	/** Measured server tick time (ms), averaged per second. Real measurement, not an estimate. */
	public static volatile double measuredMspt = 0;
	private static long tickStart;
	private static long tickAccum;
	private static int tickCount;

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(Omniverse.MOD_ID, path);
	}

	private static Item item(String name) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
		Item item = new Item(new Item.Properties().setId(key).stacksTo(1));
		return Registry.register(BuiltInRegistries.ITEM, key, item);
	}

	@Override
	public void onInitialize() {
		Omniverse.init(FabricLoader.getInstance().getConfigDir(), FabricLoader.getInstance().getGameDir());

		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id("earth"), EarthChunkGenerator.CODEC);
		Registry.register(BuiltInRegistries.BIOME_SOURCE, id("earth_latitude"), EarthBiomeSource.CODEC);

		EARTH_ATLAS = item("earth_atlas");
		CELESTIAL_CONTROLLER = item("celestial_controller");
		DATA_MANAGER = item("geographic_data_manager");

		Identifier scoreId = id("celestial_genesis_score");
		GENESIS_SCORE = Registry.registerForHolder(BuiltInRegistries.SOUND_EVENT, scoreId, SoundEvent.createVariableRangeEvent(scoreId));

		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, ResourceKey.create(Registries.CREATIVE_MODE_TAB, id("omniverse")), FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.zmf_omniverse"))
				.icon(() -> new ItemStack(EARTH_ATLAS))
				.displayItems((context, entries) -> {
					entries.accept(EARTH_ATLAS);
					entries.accept(CELESTIAL_CONTROLLER);
					entries.accept(DATA_MANAGER);
					entries.accept(OmniContent.ITEMS.get("celestial_beacon"));
					entries.accept(OmniContent.ITEMS.get("observatory_lens"));
				})
				.build());

		OmniContent.register();
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
			ItemStack stack = player.getItemInHand(hand);
			VehicleCatalog.Vehicle v = OmniContent.VEHICLE_KEYS.get(stack.getItem());
			if (v != null) {
				VehicleService.toggle(sp, v);
				return InteractionResult.SUCCESS;
			}
			if (stack.is(OmniContent.ITEMS.get("gardening_journal"))) {
				GardenService.report(sp);
				return InteractionResult.SUCCESS;
			}
			if (stack.is(OmniContent.ITEMS.get("tarot_deck")) || stack.is(OmniContent.ITEMS.get("oracle_deck")) || stack.is(OmniContent.ITEMS.get("pendulum"))) {
				String kind = stack.is(OmniContent.ITEMS.get("tarot_deck")) ? "tarot" : stack.is(OmniContent.ITEMS.get("oracle_deck")) ? "oracle" : "pendulum";
				sp.sendSystemMessage(Component.literal("\u00a75[" + kind + "]\u00a7r " + WitchcraftService.draw(kind)));
				return InteractionResult.SUCCESS;
			}
			if (stack.is(OmniContent.ITEMS.get("crystal_collection"))) {
				for (String[] c : com.zmftech.omniverse.core.witch.Divination.CRYSTALS) sp.sendSystemMessage(Component.literal(" " + c[0] + ": " + c[1] + " (folklore, not a physical property)"));
				return InteractionResult.SUCCESS;
			}
			if (stack.is(OmniContent.ITEMS.get("population_controller"))) {
				HumanService.populate(sp, sp.isShiftKeyDown() ? 1 : 6);
				return InteractionResult.SUCCESS;
			}
			if (stack.is(OmniContent.ITEMS.get("celestial_beacon"))) {
				CelestialService.toggle(sp);
				return InteractionResult.SUCCESS;
			}
			if (stack.is(OmniContent.SEED_POUCH)) {
				java.util.List<Item> seeds = new java.util.ArrayList<>(OmniContent.SEEDS.values());
				Item seed = seeds.get(sp.getRandom().nextInt(seeds.size()));
				stack.shrink(1);
				ItemStack got = new ItemStack(seed, 3);
				KitchenService.give(sp, got);
				sp.sendSystemMessage(Component.literal("[Kitchen] The pouch held 3x ").append(seed.getName(new ItemStack(seed))));
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() || !(entity instanceof Player)) return InteractionResult.PASS;
			if (player instanceof ServerPlayer sp && entity instanceof ServerPlayer driver && VehicleService.board(sp, driver)) return InteractionResult.SUCCESS;
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || !(player instanceof ServerPlayer sp) || GardenService.store() == null) return InteractionResult.PASS;
			ItemStack held = player.getItemInHand(hand);
			InteractionResult r = GardenService.useSeeds(sp, held, hit.getBlockPos());
			if (r != InteractionResult.PASS) return r;
			return GardenService.useTool(sp, held, hit.getBlockPos());
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() || !(player instanceof ServerPlayer sp) || !player.isShiftKeyDown()) return InteractionResult.PASS;
			String appliance = OmniContent.APPLIANCES.get(level.getBlockState(hit.getBlockPos()).getBlock());
			if (appliance == null) return InteractionResult.PASS;
			KitchenService.quickCook(sp, appliance);
			return InteractionResult.SUCCESS;
		});
		ServerTickEvents.END_SERVER_TICK.register(VehicleService::tick);
		ServerTickEvents.END_SERVER_TICK.register(RealismService::tick);

		ServerTickEvents.START_SERVER_TICK.register(server -> tickStart = System.nanoTime());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			tickAccum += System.nanoTime() - tickStart;
			if (++tickCount >= 20) {
				measuredMspt = tickAccum / 1e6 / tickCount;
				tickAccum = 0;
				tickCount = 0;
				Omniverse.governor().reportMspt(measuredMspt);
			}
		});
		ServerLifecycleEvents.SERVER_STARTED.register(HumanService::start);
		ServerLifecycleEvents.SERVER_STOPPING.register(HumanService::stop);
		ServerTickEvents.END_SERVER_TICK.register(HumanService::tick);
		ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
			if (!WitchcraftService.onChat(sender, message.signedContent())) HumanService.onChat(sender, message.signedContent());
		});
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			GardenService.start(server);
			WitchcraftService.start(server);
			HomeService.start(server);
			StoreService.start(server);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			GardenService.stop(server);
			WitchcraftService.stop(server);
			HomeService.stop(server);
			StoreService.stop(server);
		});
		ServerTickEvents.END_SERVER_TICK.register(GardenService::tick);
		ServerTickEvents.END_SERVER_TICK.register(WitchcraftService::tick);
		FabricLoader.getInstance().getModContainer(Omniverse.MOD_ID).ifPresent(c -> {
			ResourceLoader.registerBuiltinPack(id("realityskin_low"), c, Component.literal("ZMF RealitySkin V1 - Low (64px)"), PackActivationType.NORMAL);
			ResourceLoader.registerBuiltinPack(id("realityskin_high"), c, Component.literal("ZMF RealitySkin V1 - High (128px)"), PackActivationType.NORMAL);
		});
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			if (Boolean.getBoolean("zmf.smoketest")) server.execute(() -> SmokeTest.run(server));
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(OmniverseMod::writeWorldReport);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> Omniverse.releaseRam());

		LOG.info("ZMF Omniverse: Celestial Genesis {} loaded. Source cache: {}", Omniverse.VERSION, Omniverse.disk().root());
	}

	/** Writes zmf_omniverse/generation_report.txt into the world folder (approximate chunks, counters). */
	private static void writeWorldReport(MinecraftServer server) {
		try {
			Path dir = server.getWorldPath(LevelResource.ROOT).resolve("zmf_omniverse");
			Files.createDirectories(dir);
			StringBuilder b = new StringBuilder("ZMF Omniverse generation report\n");
			b.append("chunks planned this session: ").append(OmniStats.chunksPlanned.get()).append('\n');
			b.append("approximate chunks this session: ").append(OmniStats.chunksApproximate.get()).append('\n');
			b.append("bytes downloaded this session: ").append(OmniStats.bytesDownloaded.get()).append('\n');
			for (ChunkPlanner p : Omniverse.planners()) {
				for (long k : p.approximateChunks()) b.append("APPROXIMATE chunk ").append((int) (k >> 32)).append(',').append((int) k).append('\n');
			}
			Files.writeString(dir.resolve("generation_report.txt"), b.toString(), StandardCharsets.UTF_8,
					java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
		} catch (Exception e) {
			LOG.warn("Could not write Omniverse world report", e);
		}
	}
}
