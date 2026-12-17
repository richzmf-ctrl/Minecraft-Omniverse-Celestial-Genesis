package com.zmftech.omniverse.core.plan;

/**
 * Abstract materials produced by the planner. The Minecraft layer maps each id to a block state
 * (see mc/BlockPalette). Keeping this as plain ints lets the whole planner run and be tested
 * without Minecraft.
 */
public final class Mat {
	private Mat() {
	}

	public static final int AIR = 0, STONE = 1, DEEPSLATE = 2, BEDROCK = 3, DIRT = 4, GRASS = 5, SAND = 6, GRAVEL = 7,
			CLAY = 8, SNOW_BLOCK = 9, PACKED_ICE = 10, PODZOL = 11, COARSE_DIRT = 12, MUD = 13, SANDSTONE = 14, WATER = 15,
			ROAD = 16, ROAD_MAJOR = 17, SIDEWALK = 18, PATH = 19, RAIL_BED = 20, RUNWAY = 21, PAVED = 22, BRIDGE_DECK = 23,
			BRICKS = 24, WHITE_CONCRETE = 25, LIGHT_GRAY_CONCRETE = 26, GRAY_CONCRETE = 27, STONE_BRICKS = 28, SMOOTH_SANDSTONE = 29,
			TERRACOTTA = 30, OAK_PLANKS = 31, SPRUCE_PLANKS = 32, QUARTZ = 33, GLASS = 34, BLUE_GLASS = 35, DEEPSLATE_TILES = 36,
			DARK_OAK_PLANKS = 37, FLOOR = 38, LIGHT = 39, COAL_ORE = 40, IRON_ORE = 41, COPPER_ORE = 42, GOLD_ORE = 43,
			REDSTONE_ORE = 44, LAPIS_ORE = 45, DIAMOND_ORE = 46, DS_COAL_ORE = 47, DS_IRON_ORE = 48, DS_GOLD_ORE = 49,
			DS_REDSTONE_ORE = 50, DS_DIAMOND_ORE = 51, SHORT_GRASS = 52, FERN = 53, DANDELION = 54, POPPY = 55,
			OAK_LOG = 56, OAK_LEAVES = 57, SPRUCE_LOG = 58, SPRUCE_LEAVES = 59, BIRCH_LOG = 60, BIRCH_LEAVES = 61,
			JUNGLE_LOG = 62, JUNGLE_LEAVES = 63, ACACIA_LOG = 64, ACACIA_LEAVES = 65, CORNFLOWER = 66, OXEYE = 67,
			FARMLAND_ROW = 68, RED_SAND = 69, CALCITE = 70, TUFF = 71, ROAD_LINE = 72, POLISHED_ANDESITE = 73,
			BOOKSHELF = 74, TABLE = 75, CUPBOARD = 76, STOVE = 77, WHITE_CARPET = 78, RED_CARPET = 79, FLOWER_POT = 80, BATHTUB = 81,
			CHAIR = 82, COUNTER = 83, SHELF = 84, RED_BED_BLOCK = 85, WHITE_BED_BLOCK = 86, HEDGE = 87, FENCE = 88, GARDEN_SOIL = 89;

	public static final int COUNT = 90;

	public static boolean isLeaves(int m) {
		return m == OAK_LEAVES || m == SPRUCE_LEAVES || m == BIRCH_LEAVES || m == JUNGLE_LEAVES || m == ACACIA_LEAVES;
	}

	public static boolean isPlant(int m) {
		return m == SHORT_GRASS || m == FERN || m == DANDELION || m == POPPY || m == CORNFLOWER || m == OXEYE;
	}
}
