package com.zmftech.omniverse.mc;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import com.zmftech.omniverse.core.plan.Mat;

/** Maps planner materials to Minecraft 26.4 block states. */
public final class BlockPalette {
	private static BlockState[] states;

	private BlockPalette() {
	}

	private static BlockState leaves(Block b) {
		BlockState s = b.defaultBlockState();
		return s.hasProperty(BlockStateProperties.PERSISTENT) ? s.setValue(BlockStateProperties.PERSISTENT, true) : s;
	}

	public static BlockState[] states() {
		if (states != null) return states;
		BlockState[] s = new BlockState[Mat.COUNT];
		s[Mat.AIR] = Blocks.AIR.defaultBlockState();
		s[Mat.STONE] = Blocks.STONE.defaultBlockState();
		s[Mat.DEEPSLATE] = Blocks.DEEPSLATE.defaultBlockState();
		s[Mat.BEDROCK] = Blocks.BEDROCK.defaultBlockState();
		s[Mat.DIRT] = Blocks.DIRT.defaultBlockState();
		s[Mat.GRASS] = Blocks.GRASS_BLOCK.defaultBlockState();
		s[Mat.SAND] = Blocks.SAND.defaultBlockState();
		s[Mat.GRAVEL] = Blocks.GRAVEL.defaultBlockState();
		s[Mat.CLAY] = Blocks.CLAY.defaultBlockState();
		s[Mat.SNOW_BLOCK] = Blocks.SNOW_BLOCK.defaultBlockState();
		s[Mat.PACKED_ICE] = Blocks.PACKED_ICE.defaultBlockState();
		s[Mat.PODZOL] = Blocks.PODZOL.defaultBlockState();
		s[Mat.COARSE_DIRT] = Blocks.COARSE_DIRT.defaultBlockState();
		s[Mat.MUD] = Blocks.MUD.defaultBlockState();
		s[Mat.SANDSTONE] = Blocks.SANDSTONE.defaultBlockState();
		s[Mat.WATER] = Blocks.WATER.defaultBlockState();
		s[Mat.ROAD] = Blocks.CONCRETE.pick(DyeColor.GRAY).defaultBlockState();
		s[Mat.ROAD_MAJOR] = Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState();
		s[Mat.SIDEWALK] = Blocks.SMOOTH_STONE.defaultBlockState();
		s[Mat.PATH] = Blocks.DIRT_PATH.defaultBlockState();
		s[Mat.RAIL_BED] = Blocks.GRAVEL.defaultBlockState();
		s[Mat.RUNWAY] = Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY).defaultBlockState();
		s[Mat.PAVED] = Blocks.CONCRETE.pick(DyeColor.GRAY).defaultBlockState();
		s[Mat.BRIDGE_DECK] = Blocks.STONE_BRICKS.defaultBlockState();
		s[Mat.BRICKS] = Blocks.BRICKS.defaultBlockState();
		s[Mat.WHITE_CONCRETE] = Blocks.CONCRETE.pick(DyeColor.WHITE).defaultBlockState();
		s[Mat.LIGHT_GRAY_CONCRETE] = Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY).defaultBlockState();
		s[Mat.GRAY_CONCRETE] = Blocks.CONCRETE.pick(DyeColor.GRAY).defaultBlockState();
		s[Mat.STONE_BRICKS] = Blocks.STONE_BRICKS.defaultBlockState();
		s[Mat.SMOOTH_SANDSTONE] = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
		s[Mat.TERRACOTTA] = Blocks.DYED_TERRACOTTA.pick(DyeColor.WHITE).defaultBlockState();
		s[Mat.OAK_PLANKS] = Blocks.OAK_PLANKS.defaultBlockState();
		s[Mat.SPRUCE_PLANKS] = Blocks.SPRUCE_PLANKS.defaultBlockState();
		s[Mat.QUARTZ] = Blocks.QUARTZ_BLOCK.defaultBlockState();
		s[Mat.GLASS] = Blocks.GLASS.defaultBlockState();
		s[Mat.BLUE_GLASS] = Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE).defaultBlockState();
		s[Mat.DEEPSLATE_TILES] = Blocks.DEEPSLATE_TILES.defaultBlockState();
		s[Mat.DARK_OAK_PLANKS] = Blocks.DARK_OAK_PLANKS.defaultBlockState();
		s[Mat.FLOOR] = Blocks.SMOOTH_STONE.defaultBlockState();
		s[Mat.LIGHT] = Blocks.SEA_LANTERN.defaultBlockState();
		s[Mat.COAL_ORE] = Blocks.COAL_ORE.defaultBlockState();
		s[Mat.IRON_ORE] = Blocks.IRON_ORE.defaultBlockState();
		s[Mat.COPPER_ORE] = Blocks.COPPER_ORE.defaultBlockState();
		s[Mat.GOLD_ORE] = Blocks.GOLD_ORE.defaultBlockState();
		s[Mat.REDSTONE_ORE] = Blocks.REDSTONE_ORE.defaultBlockState();
		s[Mat.LAPIS_ORE] = Blocks.LAPIS_ORE.defaultBlockState();
		s[Mat.DIAMOND_ORE] = Blocks.DIAMOND_ORE.defaultBlockState();
		s[Mat.DS_COAL_ORE] = Blocks.DEEPSLATE_COAL_ORE.defaultBlockState();
		s[Mat.DS_IRON_ORE] = Blocks.DEEPSLATE_IRON_ORE.defaultBlockState();
		s[Mat.DS_GOLD_ORE] = Blocks.DEEPSLATE_GOLD_ORE.defaultBlockState();
		s[Mat.DS_REDSTONE_ORE] = Blocks.DEEPSLATE_REDSTONE_ORE.defaultBlockState();
		s[Mat.DS_DIAMOND_ORE] = Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState();
		s[Mat.SHORT_GRASS] = Blocks.SHORT_GRASS.defaultBlockState();
		s[Mat.FERN] = Blocks.FERN.defaultBlockState();
		s[Mat.DANDELION] = Blocks.DANDELION.defaultBlockState();
		s[Mat.POPPY] = Blocks.POPPY.defaultBlockState();
		s[Mat.CORNFLOWER] = Blocks.CORNFLOWER.defaultBlockState();
		s[Mat.OXEYE] = Blocks.OXEYE_DAISY.defaultBlockState();
		s[Mat.OAK_LOG] = Blocks.OAK_LOG.defaultBlockState();
		s[Mat.OAK_LEAVES] = leaves(Blocks.OAK_LEAVES);
		s[Mat.SPRUCE_LOG] = Blocks.SPRUCE_LOG.defaultBlockState();
		s[Mat.SPRUCE_LEAVES] = leaves(Blocks.SPRUCE_LEAVES);
		s[Mat.BIRCH_LOG] = Blocks.BIRCH_LOG.defaultBlockState();
		s[Mat.BIRCH_LEAVES] = leaves(Blocks.BIRCH_LEAVES);
		s[Mat.JUNGLE_LOG] = Blocks.JUNGLE_LOG.defaultBlockState();
		s[Mat.JUNGLE_LEAVES] = leaves(Blocks.JUNGLE_LEAVES);
		s[Mat.ACACIA_LOG] = Blocks.ACACIA_LOG.defaultBlockState();
		s[Mat.ACACIA_LEAVES] = leaves(Blocks.ACACIA_LEAVES);
		s[Mat.FARMLAND_ROW] = Blocks.FARMLAND.defaultBlockState();
		s[Mat.RED_SAND] = Blocks.RED_SAND.defaultBlockState();
		s[Mat.CALCITE] = Blocks.CALCITE.defaultBlockState();
		s[Mat.TUFF] = Blocks.TUFF.defaultBlockState();
		s[Mat.ROAD_LINE] = Blocks.CONCRETE.pick(DyeColor.YELLOW).defaultBlockState();
		s[Mat.POLISHED_ANDESITE] = Blocks.POLISHED_ANDESITE.defaultBlockState();
		// ArchitectureDNA V2 interiors (single-block furniture; beds use a red/white wool mattress block)
		s[Mat.BOOKSHELF] = Blocks.BOOKSHELF.defaultBlockState();
		s[Mat.TABLE] = Blocks.CRAFTING_TABLE.defaultBlockState();
		s[Mat.CUPBOARD] = Blocks.BARREL.defaultBlockState();
		s[Mat.STOVE] = Blocks.SMOKER.defaultBlockState();
		s[Mat.WHITE_CARPET] = Blocks.CARPET.pick(DyeColor.WHITE).defaultBlockState();
		s[Mat.RED_CARPET] = Blocks.CARPET.pick(DyeColor.RED).defaultBlockState();
		s[Mat.FLOWER_POT] = Blocks.POTTED_FERN.defaultBlockState();
		s[Mat.BATHTUB] = Blocks.WATER_CAULDRON.defaultBlockState();
		s[Mat.CHAIR] = Blocks.OAK_STAIRS.defaultBlockState();
		s[Mat.COUNTER] = Blocks.SMOOTH_STONE_SLAB.defaultBlockState();
		s[Mat.SHELF] = Blocks.CHISELED_BOOKSHELF.defaultBlockState();
		s[Mat.RED_BED_BLOCK] = Blocks.WOOL.pick(DyeColor.RED).defaultBlockState();
		s[Mat.WHITE_BED_BLOCK] = Blocks.WOOL.pick(DyeColor.WHITE).defaultBlockState();
		s[Mat.HEDGE] = leaves(Blocks.OAK_LEAVES);
		s[Mat.FENCE] = Blocks.OAK_FENCE.defaultBlockState();
		s[Mat.GARDEN_SOIL] = Blocks.FARMLAND.defaultBlockState();
		for (int i = 0; i < s.length; i++) if (s[i] == null) s[i] = Blocks.STONE.defaultBlockState();
		states = s;
		return s;
	}
}
