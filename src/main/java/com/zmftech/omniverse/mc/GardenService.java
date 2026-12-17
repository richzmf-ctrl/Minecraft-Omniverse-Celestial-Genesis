package com.zmftech.omniverse.mc;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.LevelResource;

import com.zmftech.omniverse.core.data.OmniConfig;
import com.zmftech.omniverse.core.garden.BotanyCatalog;
import com.zmftech.omniverse.core.garden.GardenStore;
import com.zmftech.omniverse.core.garden.GrowthModel;
import com.zmftech.omniverse.core.garden.Planting;

/**
 * BotanicalDNA V1 in the world. Every crop planted from ZMF seeds gets a compact planting record; its
 * visible stage is computed from elapsed time (so unloaded gardens keep growing in REAL_TIME mode and
 * catch up when visited). Vanilla random-tick growth is overridden by the record.
 */
public final class GardenService {
	private GardenService() {
	}

	private static GardenStore store;
	private static int ticks;

	public static GardenStore store() {
		return store;
	}

	public static void start(MinecraftServer server) {
		store = new GardenStore(server.getWorldPath(LevelResource.ROOT).resolve("zmf_omniverse").resolve("gardens.json"));
	}

	public static void stop(MinecraftServer server) {
		if (store != null) store.save();
	}

	static String cropIdOf(Block b) {
		String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).toString();
		if (!id.startsWith(Omniverse.MOD_ID + ":") || !id.endsWith("_crop")) return null;
		return id.substring(Omniverse.MOD_ID.length() + 1, id.length() - 5);
	}

	static Block cropBlock(String plant) {
		return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(OmniverseMod.id(plant + "_crop"));
	}

	/** Seeds: plant on farmland and create the record. Returns PASS if the stack is not ZMF seeds. */
	public static InteractionResult useSeeds(ServerPlayer p, ItemStack stack, BlockPos clicked) {
		String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
		if (!id.startsWith(Omniverse.MOD_ID + ":") || !id.endsWith("_seeds")) return InteractionResult.PASS;
		String plant = id.substring(Omniverse.MOD_ID.length() + 1, id.length() - 6);
		Block crop = cropBlock(plant);
		if (crop == null || crop == Blocks.AIR) return InteractionResult.PASS;
		ServerLevel level = (ServerLevel) p.level();
		BlockState soil = level.getBlockState(clicked);
		BlockPos at = clicked.above();
		if (!soil.is(Blocks.FARMLAND) || !level.getBlockState(at).isAir()) {
			p.sendSystemMessage(Component.literal("Plant seeds on farmland (use a hoe or Garden Soil on dirt/grass first)."));
			return InteractionResult.FAIL;
		}
		Planting pl = plantAt(level, at, plant, p.getUUID().toString());
		if (!p.getAbilities().instabuild) stack.shrink(1);
		BotanyCatalog.Herb h = BotanyCatalog.herb(plant);
		p.sendSystemMessage(Component.literal("Planted " + (h != null ? h.name() : plant) + ". " + GrowthModel.remaining(pl, h, Omniverse.config().growthMode, Omniverse.config().growthMultiplier, 15)
				+ " (" + Omniverse.config().growthMode.name().toLowerCase(Locale.ROOT).replace('_', ' ') + " growth)."));
		WitchcraftService.discoverHerb(p, plant);
		return InteractionResult.SUCCESS;
	}

	/** Places the crop block and creates its persistent planting record. */
	public static Planting plantAt(ServerLevel level, BlockPos at, String plant, String owner) {
		BlockState soil = level.getBlockState(at.below());
		level.setBlock(at, cropBlock(plant).defaultBlockState(), 3);
		Planting pl = new Planting();
		pl.dim = level.dimension().identifier().toString();
		pl.x = at.getX();
		pl.y = at.getY();
		pl.z = at.getZ();
		pl.plant = plant;
		pl.owner = owner;
		pl.plantedMillis = System.currentTimeMillis();
		pl.lastRealMillis = pl.plantedMillis;
		pl.lastGameTime = level.getGameTime();
		pl.moisture = soil.hasProperty(BlockStateProperties.MOISTURE) && soil.getValue(BlockStateProperties.MOISTURE) > 0 ? 0.8 : 0.5;
		store.put(pl);
		return pl;
	}

	/** Garden tools used on a block. Returns PASS if not a garden tool. */
	public static InteractionResult useTool(ServerPlayer p, ItemStack stack, BlockPos pos) {
		Item it = stack.getItem();
		ServerLevel level = (ServerLevel) p.level();
		if (it == OmniContent.ITEMS.get("watering_can")) {
			int n = 0;
			for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = -1; dy <= 1; dy++) {
				BlockPos q = pos.offset(dx, dy, dz);
				Planting pl = store.get(q.getX(), q.getY(), q.getZ());
				if (pl != null) {
					pl.moisture = 1;
					n++;
				}
				BlockState s = level.getBlockState(q);
				if (s.is(Blocks.FARMLAND)) level.setBlock(q, s.setValue(BlockStateProperties.MOISTURE, 7), 3);
			}
			level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 30, 1, 0.2, 1, 0.1);
			p.sendSystemMessage(Component.literal("Watered " + n + " plant" + (n == 1 ? "" : "s") + "."));
			return InteractionResult.SUCCESS;
		}
		if (it == OmniContent.ITEMS.get("compost") || it == OmniContent.ITEMS.get("garden_fertilizer")) {
			Planting pl = store.get(pos.getX(), pos.getY(), pos.getZ());
			if (pl == null) {
				p.sendSystemMessage(Component.literal("Use compost or fertilizer on a planted crop."));
				return InteractionResult.FAIL;
			}
			pl.fertilized = true;
			pl.health = Math.min(1, pl.health + 0.3);
			if (!p.getAbilities().instabuild) stack.shrink(1);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0);
			p.sendSystemMessage(Component.literal("Fertilized: growth rate x1.25 for this plant."));
			return InteractionResult.SUCCESS;
		}
		if (it == OmniContent.ITEMS.get("garden_soil") || it == OmniContent.ITEMS.get("gardening_trowel")) {
			BlockState s = level.getBlockState(pos);
			if ((s.is(Blocks.DIRT) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.PODZOL)) && level.getBlockState(pos.above()).isAir()) {
				level.setBlock(pos, Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, it == OmniContent.ITEMS.get("garden_soil") ? 7 : 0), 3);
				if (it == OmniContent.ITEMS.get("garden_soil") && !p.getAbilities().instabuild) stack.shrink(1);
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		}
		if (it == OmniContent.ITEMS.get("gardening_journal")) {
			report(p);
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}

	public static void report(ServerPlayer p) {
		List<Planting> near = new ArrayList<>();
		for (Planting pl : store.all()) if (Math.abs(pl.x - p.getX()) < 48 && Math.abs(pl.z - p.getZ()) < 48) near.add(pl);
		OmniConfig c = Omniverse.config();
		p.sendSystemMessage(Component.literal("Gardening Journal - " + near.size() + " plants nearby, " + store.size() + " in this world (" + c.growthMode.name().toLowerCase(Locale.ROOT) + " growth)"));
		near.sort((a, b) -> Double.compare(b.progress, a.progress));
		for (int i = 0; i < Math.min(12, near.size()); i++) {
			Planting pl = near.get(i);
			BotanyCatalog.Herb h = BotanyCatalog.herb(pl.plant);
			p.sendSystemMessage(Component.literal(String.format(Locale.ROOT, " %s at %d %d %d: %.0f%% grown, water %.0f%%, health %.0f%% - %s", h != null ? h.name() : pl.plant,
					pl.x, pl.y, pl.z, pl.progress * 100, pl.moisture * 100, pl.health * 100, GrowthModel.remaining(pl, h, c.growthMode, c.growthMultiplier, 15))));
		}
	}

	/** Advances every planting whose block is loaded; removes records whose crop was broken. */
	public static void tick(MinecraftServer server) {
		if (store == null || ++ticks % 40 != 0) return;
		update(server);
		if (ticks % 6000 == 0) store.save();
	}

	public static void update(MinecraftServer server) {
		OmniConfig c = Omniverse.config();
		long now = System.currentTimeMillis();
		List<long[]> gone = new ArrayList<>();
		for (ServerLevel level : server.getAllLevels()) {
			String dim = level.dimension().identifier().toString();
			for (Planting pl : store.all()) {
				if (!pl.dim.equals(dim)) continue;
				BlockPos pos = new BlockPos(pl.x, pl.y, pl.z);
				if (!level.isLoaded(pos)) continue;
				BlockState s = level.getBlockState(pos);
				if (!s.hasProperty(BlockStateProperties.AGE_7) || cropIdOf(s.getBlock()) == null) {
					gone.add(new long[] {pl.x, pl.y, pl.z});
					continue;
				}
				int sky = level.getBrightness(LightLayer.SKY, pos);
				boolean rain = level.isRainingAt(pos.above());
				GrowthModel.advance(pl, BotanyCatalog.herb(pl.plant), c.growthMode, c.growthMultiplier, now, level.getGameTime(), sky, rain);
				int want = pl.age();
				if (s.getValue(BlockStateProperties.AGE_7) != want) level.setBlock(pos, s.setValue(BlockStateProperties.AGE_7, want), 2);
			}
		}
		for (long[] g : gone) store.remove((int) g[0], (int) g[1], (int) g[2]);
	}

	/** Fictional spell effect: pushes gardens within {@code r} blocks of the player toward harvest. */
	public static int boost(ServerPlayer p, int r, double amount) {
		int n = 0;
		for (Planting pl : store.all()) {
			if (Math.abs(pl.x - p.getX()) <= r && Math.abs(pl.z - p.getZ()) <= r && Math.abs(pl.y - p.getY()) <= 8) {
				pl.progress = Math.min(1, pl.progress + amount);
				n++;
			}
		}
		return n;
	}

	public static boolean nearGarden(ServerPlayer p, int r) {
		for (Planting pl : store.all()) if (Math.abs(pl.x - p.getX()) <= r && Math.abs(pl.z - p.getZ()) <= r) return true;
		return false;
	}
}
