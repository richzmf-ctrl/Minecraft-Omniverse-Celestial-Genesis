package com.zmftech.realitycraft.show;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.block.DecorBlock;
import com.zmftech.realitycraft.block.PortraitBlockEntity;
import com.zmftech.realitycraft.block.TreeBlock;
import com.zmftech.realitycraft.block.TreeBlockEntity;
import com.zmftech.realitycraft.content.RcContent;
import com.zmftech.realitycraft.core.TreeDecor;
import com.zmftech.realitycraft.core.TreeShape;

/** Builds the television house and its competition yard in the show's own dimension, and knows every place in it. */
public final class HouseBuilder {
	/** A place to stand or sit. sit is the seat height, 0 for standing. Yaw: 0 south, 90 west, 180 north, -90 east. */
	public record Spot(double x, double floor, double z, float yaw, double sit) {
		double stepX() {
			return sit > 0 ? -Math.sin(Math.toRadians(yaw)) * .9 : 0;
		}

		double stepZ() {
			return sit > 0 ? Math.cos(Math.toRadians(yaw)) * .9 : 0;
		}
	}

	/** Height people walk at. */
	public static final int F = -60;
	public static final int W = 34, HOUSE_D = 24, YARD_END = 59;
	/** Changes whenever the layout changes, so an older set is rebuilt. */
	public static final int VERSION = 1;

	public static final Spot ENTRANCE = spot(12.5, 3.5, 0), HOST = spot(17.5, 4.5, 0), PLAYER_YARD = spot(17.5, 27.5, 0), DIARY = seat(2, 10, Direction.EAST, .55);
	static final List<Spot> SOFA = new ArrayList<>(), CHAIRS = new ArrayList<>(), ROAM = new ArrayList<>(), LINE_UP = new ArrayList<>(), LEDGES = new ArrayList<>(), TOKENS = new ArrayList<>();
	/** The race: x, height above the floor, z. */
	static final double[][] COURSE = {{12.5, 0, 42.5}, {14.4, 0, 42.5}, {15.5, 1.1, 42.5}, {16.6, 0, 42.5}, {18.4, 0, 42.5}, {19.5, 1.1, 42.5}, {20.6, 0, 42.5}, {22, 0, 42.5}, {27.5, 0, 42.5}, {31.5, 0, 43.5}, {31.5, 0, 46.5}, {28, 0, 47.5}, {26.8, .9, 47.5}, {25.6, 0, 47.5}, {22.8, 0, 47.5}, {21.5, 1, 47.5}, {20.2, 0, 47.5}, {13, 0, 47.5}};
	static final double CHECK_X = 30, FINISH_X = 13.6;

	static {
		for (int row = 0; row < 2; row++) for (int x = 0; x < 9; x++) if (row == 1 || x != 4) SOFA.add(seat(13 + x, 7 + row * 3, Direction.NORTH, .52));
		CHAIRS.add(seat(15, 3, Direction.SOUTH, .62));
		CHAIRS.add(seat(20, 3, Direction.SOUTH, .62));
		CHAIRS.add(seat(22, 3, Direction.SOUTH, .62));
		// everyday places
		for (int i : new int[]{0, 2, 5, 7, 9, 11, 13, 15}) ROAM.add(SOFA.get(i));
		ROAM.addAll(List.of(spot(28.5, 3.5, 180), spot(30.5, 3.5, 180), spot(26.8, 5.5, 90), seat(28, 8, Direction.SOUTH, .6), seat(29, 8, Direction.SOUTH, .6), seat(28, 11, Direction.NORTH, .6), seat(30, 11, Direction.NORTH, .6), spot(23.5, 11.5, 90), spot(7.5, 9.5, -90),
				spot(4.5, 18.5, 0), spot(9.5, 19.5, 90), spot(6.5, 15.8, 180), spot(25.5, 17.5, 0), spot(24.5, 15.8, 180), spot(17.5, 16.5, 0), spot(16.5, 21.5, 180), spot(11.5, 27.5, 0), seat(13, 27, Direction.SOUTH, .45), seat(14, 27, Direction.SOUTH, .45),
				seat(21, 27, Direction.SOUTH, .6), seat(24, 27, Direction.SOUTH, .6), spot(22.8, 31.5, 180), spot(16.5, 33.5, 90), spot(11.5, 34.5, 90), spot(28.5, 33.5, 180)));
		for (int i = 0; i < 16; i++) LINE_UP.add(spot(12.5 + i % 8 * 2, 36.5 + i / 8 * 1.6, 180));
		for (int i = 0; i < 16; i++) LEDGES.add(new Spot(2.5 + i * 2, F + 4, 57.5, 180, 0));
		double[][] t = {{1.5, 26.5}, {32.5, 26.5}, {10.5, 29.5}, {10.5, 36.5}, {1.5, 37.5}, {32.5, 36.5}, {25.5, 30.5}, {29.5, 34.5}, {16.5, 45}, {24.5, 45}, {1.5, 44.5}, {6.5, 41.5}, {4.5, 48.5}, {32.5, 41.5}, {32.5, 50.5}, {9.5, 51.5}, {18.5, 51.5}, {26.5, 51.5}, {2.5, 53.5}, {31.5, 53.5}};
		for (double[] p : t) TOKENS.add(new Spot(p[0], F + (p[1] == 45 ? 2 : 0), p[1], 0, 0));
	}

	private final ServerLevel level;
	private final net.minecraft.core.HolderLookup<Block> blocks;
	private final java.util.Map<String, BlockState> parsed = new java.util.HashMap<>();

	private HouseBuilder(ServerLevel level) {
		this.level = level;
		this.blocks = level.registryAccess().lookupOrThrow(Registries.BLOCK);
	}

	static Spot spot(double x, double z, float yaw) {
		return new Spot(x, F, z, yaw, 0);
	}

	private static Spot seat(int x, int z, Direction d, double h) {
		return new Spot(x + .5 + d.getStepX() * .08, F, z + .5 + d.getStepZ() * .08, d.toYRot(), h);
	}

	private BlockState state(String s) {
		return parsed.computeIfAbsent(s, k -> {
			try {
				return BlockStateParser.parseForBlock(blocks, k.contains(":") ? k : "minecraft:" + k, false).blockState();
			} catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
				throw new IllegalStateException("Set block " + k, e);
			}
		});
	}

	private void put(int x, int y, int z, BlockState s) {
		level.setBlock(new BlockPos(x, F + y, z), s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
	}

	private void put(int x, int y, int z, String s) {
		put(x, y, z, state(s));
	}

	private void fill(int x0, int y0, int z0, int x1, int y1, int z1, String s) {
		BlockState b = state(s);
		for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) put(x, y, z, b);
	}

	private void deco(int x, int y, int z, String id, Direction d) {
		BlockState s = RcContent.BLOCKS.get(id).defaultBlockState();
		if (s.hasProperty(DecorBlock.FACING)) s = s.setValue(DecorBlock.FACING, d);
		if (s.hasProperty(DecorBlock.LIT)) s = s.setValue(DecorBlock.LIT, true);
		put(x, y, z, s);
	}

	private void tree(int x, int z, String variety, TreeShape.Size size, TreeDecor.Preset design) {
		BlockPos p = new BlockPos(x, F, z);
		Block b = RcContent.BLOCKS.get(variety);
		BlockState s = b.defaultBlockState().setValue(TreeBlock.SIZE, size.ordinal());
		level.setBlock(p, s, 3);
		b.setPlacedBy(level, p, s, null, new net.minecraft.world.item.ItemStack(b));
		if (level.getBlockEntity(p) instanceof TreeBlockEntity t) t.stage(TreeDecor.preset(design, size));
	}

	/** Builds everything. Only ever called for the show's own dimension. */
	public static void build(ServerLevel level) {
		long t = System.nanoTime();
		HouseBuilder h = new HouseBuilder(level);
		// trees keep their branches in neighbouring cells, so take them down first
		for (BlockPos p : BlockPos.betweenClosed(-3, F, -3, W + 3, F, YARD_END + 3)) if (level.getBlockEntity(p) instanceof TreeBlockEntity) level.removeBlock(p.immutable(), false);
		h.fill(-3, 0, -3, W + 3, 12, YARD_END + 3, "air");
		h.fill(-3, -1, -3, W + 3, -1, YARD_END + 3, "grass_block");
		h.house();
		h.living();
		h.kitchen();
		h.privateRooms();
		h.bedrooms();
		h.yard();
		RealityCraft.LOG.info("Built the show set in {} ms", (System.nanoTime() - t) / 1_000_000);
	}

	private void house() {
		int d = HOUSE_D;
		fill(0, -1, 0, W, -1, d, "spruce_planks");
		for (int[] w : new int[][]{{0, 0, W, 0}, {0, d, W, d}, {0, 0, 0, d}, {W, 0, W, d}}) {
			fill(w[0], 0, w[1], w[2], 4, w[3], "white_concrete");
			fill(w[0], 0, w[1], w[2], 0, w[3], "blue_concrete");
		}
		fill(0, 5, 0, W, 5, d, "smooth_quartz");
		// inner walls
		fill(10, 0, 1, 10, 4, 12, "light_blue_terracotta");
		fill(25, 0, 1, 25, 4, 12, "light_blue_terracotta");
		fill(1, 0, 13, W - 1, 4, 13, "light_blue_terracotta");
		fill(1, 0, 7, 9, 4, 7, "purple_terracotta");
		fill(14, 0, 14, 14, 4, d - 1, "light_blue_terracotta");
		fill(21, 0, 14, 21, 4, d - 1, "light_blue_terracotta");
		// doorways
		fill(10, 0, 11, 10, 2, 12, "air");
		fill(25, 0, 5, 25, 2, 8, "air");
		fill(17, 0, 13, 18, 2, 13, "air");
		fill(7, 0, 7, 7, 1, 7, "air");
		fill(14, 0, 17, 14, 2, 18, "air");
		fill(21, 0, 17, 21, 2, 18, "air");
		fill(17, 0, d, 18, 2, d, "air");
		// windows and skylights
		for (int x : new int[]{3, 27}) fill(x, 1, 0, x + 3, 2, 0, "light_blue_stained_glass");
		for (int x : new int[]{4, 26}) fill(x, 1, d, x + 4, 2, d, "glass");
		fill(14, 5, 5, 21, 5, 9, "glass");
		// soft studio light everywhere without visible lamps
		for (int x = 2; x < W; x += 5) for (int z = 2; z < d; z += 5) if (level.getBlockState(new BlockPos(x, F + 4, z)).isAir()) put(x, 4, z, "light[level=15]");
	}

	private void living() {
		fill(12, -1, 2, 23, -1, 11, "polished_deepslate");
		for (int x = 14; x <= 21; x++) for (int z = 4; z <= 5; z++) deco(x, 0, z, "persian_rug", Direction.NORTH);
		for (Spot s : SOFA) deco((int) s.x(), 0, (int) s.z(), s.z() < 9 ? "leather_sofa" : "red_velvet_sofa", Direction.NORTH);
		for (Spot s : CHAIRS) deco((int) s.x(), 0, (int) s.z(), "nomination_chair", Direction.SOUTH);
		for (int x : new int[]{17, 18}) {
			deco(x, 0, 1, "dresser", Direction.SOUTH);
			deco(x, 1, 1, "television", Direction.SOUTH);
		}
		deco(16, 2, 1, "show_neon", Direction.SOUTH);
		deco(19, 2, 1, "show_neon", Direction.SOUTH);
		for (int i = 0; i < 16; i++) {
			// two rows of eight along the west wall
			BlockPos p = new BlockPos(11, F + 2 - i / 8, 2 + i % 8);
			deco(11, 2 - i / 8, 2 + i % 8, "cast_portrait", Direction.EAST);
			if (level.getBlockEntity(p) instanceof PortraitBlockEntity b) b.setSlot(i);
		}
		deco(24, 0, 1, "studio_camera", Direction.SOUTH);
		deco(12, 0, 9, "studio_camera", Direction.EAST);
		tree(23, 6, "norway_spruce_christmas_tree", TreeShape.Size.SMALL, TreeDecor.Preset.VELVET_BOWS);
		for (int x = 12; x <= 23; x++) deco(x, 3, 1, "lit_garland", Direction.SOUTH);
		// front door
		put(12, 0, 0, "spruce_door[facing=south,half=lower]");
		put(12, 1, 0, "spruce_door[facing=south,half=upper]");
	}

	private void kitchen() {
		fill(26, -1, 1, W - 1, -1, 12, "white_terracotta");
		String[] row = {"refrigerator", "kitchen_counter", "stove", "kitchen_sink", "kitchen_counter", "oven", "kitchen_counter"};
		for (int i = 0; i < row.length; i++) deco(27 + i, 0, 1, row[i], Direction.SOUTH);
		for (int i = 1; i < row.length; i++) deco(27 + i, 2, 1, "kitchen_cabinet", Direction.SOUTH);
		deco(28, 1, 1, "hot_cocoa_stand", Direction.SOUTH);
		for (int x = 28; x <= 31; x++) {
			deco(x, 0, 9, "dining_table", Direction.NORTH);
			deco(x, 0, 10, "dining_table", Direction.NORTH);
			deco(x, 0, 8, "dining_chair", Direction.SOUTH);
			deco(x, 0, 11, "dining_chair", Direction.NORTH);
		}
		deco(29, 1, 9, "serving_plate", Direction.NORTH);
		deco(30, 1, 10, "candle_trio", Direction.NORTH);
	}

	private void privateRooms() {
		// Head of House suite
		fill(1, -1, 1, 9, -1, 6, "purple_wool");
		bed("purple", 4, 2, Direction.NORTH);
		bed("purple", 5, 2, Direction.NORTH);
		deco(3, 0, 1, "nightstand", Direction.SOUTH);
		deco(6, 0, 1, "nightstand", Direction.SOUTH);
		deco(6, 1, 1, "table_lamp", Direction.SOUTH);
		deco(1, 0, 4, "armchair", Direction.EAST);
		deco(1, 0, 6, "refrigerator", Direction.EAST);
		deco(9, 0, 3, "dresser", Direction.WEST);
		deco(9, 1, 3, "winner_trophy", Direction.WEST);
		deco(4, 2, 1, "show_neon", Direction.SOUTH);
		// diary room
		fill(1, -1, 8, 4, -1, 12, "red_wool");
		fill(5, 0, 8, 5, 4, 12, "red_concrete");
		fill(5, 0, 11, 5, 2, 11, "air");
		deco(2, 0, 10, "diary_chair", Direction.EAST);
		deco(4, 0, 9, "studio_camera", Direction.WEST);
		deco(1, 2, 10, "show_neon", Direction.EAST);
	}

	private void bed(String colour, int x, int z, Direction head) {
		BlockPos p = new BlockPos(x, F, z);
		put(x, 0, z, colour + "_bed[part=foot,facing=" + head.getSerializedName() + "]");
		put(p.getX() + head.getStepX(), 0, p.getZ() + head.getStepZ(), colour + "_bed[part=head,facing=" + head.getSerializedName() + "]");
	}

	private void bedrooms() {
		fill(1, -1, 14, 13, -1, 23, "birch_planks");
		fill(22, -1, 14, W - 1, -1, 23, "birch_planks");
		String[] c = {"red", "white", "green", "blue"};
		for (int i = 0; i < 4; i++) {
			bed(c[i], 2 + i * 3, 22, Direction.SOUTH);
			deco(3 + i * 3, 0, 23, "nightstand", Direction.NORTH);
			if (i < 3) bed(c[3 - i], 23 + i * 2, 22, Direction.SOUTH);
		}
		deco(1, 0, 14, "wardrobe", Direction.SOUTH);
		deco(2, 0, 14, "dresser", Direction.SOUTH);
		deco(12, 0, 14, "standing_mirror", Direction.SOUTH);
		deco(1, 0, 17, "floor_lamp", Direction.EAST);
		deco(33, 0, 14, "wardrobe", Direction.SOUTH);
		deco(22, 0, 14, "floor_lamp", Direction.SOUTH);
		// bathroom corner
		fill(29, 0, 18, 29, 4, 23, "white_terracotta");
		fill(29, 0, 18, 33, 4, 18, "white_terracotta");
		fill(31, 0, 18, 31, 1, 18, "air");
		fill(30, -1, 19, 33, -1, 23, "quartz_block");
		deco(30, 0, 23, "toilet", Direction.NORTH);
		deco(33, 0, 21, "bathtub", Direction.WEST);
		deco(33, 0, 19, "bathroom_sink", Direction.WEST);
		deco(30, 0, 20, "shower", Direction.EAST);
		// hall
		deco(15, 0, 14, "planter_box", Direction.SOUTH);
		deco(20, 0, 14, "planter_box", Direction.SOUTH);
		deco(15, 2, 21, "berry_wreath", Direction.EAST);
	}

	private void yard() {
		int z0 = HOUSE_D + 1, z1 = YARD_END;
		fill(0, 0, z0, 0, 5, z1, "dark_oak_planks");
		fill(W, 0, z0, W, 5, z1, "dark_oak_planks");
		fill(0, 0, z1, W, 8, z1, "blue_concrete");
		fill(11, -1, z0, 24, -1, 38, "smooth_stone");
		// pool
		fill(2, -3, 28, 9, -1, 36, "light_blue_concrete");
		fill(3, -2, 29, 8, -1, 35, "water");
		deco(13, 0, 27, "garden_bench", Direction.SOUTH);
		deco(14, 0, 27, "garden_bench", Direction.SOUTH);
		deco(21, 0, 27, "patio_chair", Direction.SOUTH);
		deco(22, 0, 27, "patio_table", Direction.SOUTH);
		deco(24, 0, 27, "patio_chair", Direction.SOUTH);
		for (int[] p : new int[][]{{1, 28}, {33, 28}, {1, 40}, {33, 39}, {11, 39}, {24, 39}}) deco(p[0], 0, p[1], "globe_street_lamp", Direction.NORTH);
		for (int[] p : new int[][]{{12, 25}, {23, 25}, {30, 30}, {26, 34}}) deco(p[0], 0, p[1], "snowy_shrub", Direction.NORTH);
		tree(29, 32, "snowy_christmas_tree", TreeShape.Size.MEDIUM, TreeDecor.Preset.HOME);
		for (int x = 1; x < W; x++) if (x < 16 || x > 19) deco(x, 3, z0, "storefront_garland", Direction.SOUTH);
		for (int x = 2; x < W; x += 6) for (int z = 27; z < 58; z += 6) if (level.getBlockState(new BlockPos(x, F + 5, z)).isAir()) put(x, 5, z, "light[level=12]");
		race();
		// the wall
		fill(1, 0, 58, W - 1, 7, 58, "cyan_concrete");
		for (int i = 0; i < 16; i++) {
			put(2 + i * 2, 3, 57, i % 2 == 0 ? "gold_block" : "red_concrete");
			fill(2 + i * 2, 4, 58, 2 + i * 2, 7, 58, i % 2 == 0 ? "yellow_concrete" : "white_concrete");
		}
		fill(1, -1, 53, W - 1, -1, 57, "hay_block");
	}

	private void race() {
		fill(11, -1, 40, 33, -1, 49, "red_sand");
		fill(11, -1, 41, 11, -1, 43, "white_concrete");
		fill(11, 0, 40, 33, 0, 40, "spruce_fence");
		fill(11, 0, 50, 33, 0, 50, "spruce_fence");
		fill(12, 0, 44, 29, 1, 45, "spruce_leaves[persistent=true]");
		// way out: two hurdles and a beam over water
		for (int x : new int[]{15, 19}) fill(x, 0, 41, x, 0, 43, "hay_block");
		fill(22, -2, 41, 27, -2, 43, "light_blue_concrete");
		fill(22, -1, 41, 27, -1, 43, "water");
		fill(22, -1, 42, 27, -1, 42, "gold_block");
		// way back: gaps to jump
		for (int x : new int[]{26, 21}) {
			fill(x, -2, 46, x + 1, -2, 49, "light_blue_concrete");
			fill(x, -1, 46, x + 1, -1, 49, "water");
		}
		deco(12, 0, 47, "big_buzzer", Direction.EAST);
		deco(12, 0, 46, "candy_cane_post", Direction.EAST);
		deco(12, 0, 48, "candy_cane_post", Direction.EAST);
	}

	/** Every hiding place in the yard. */
	public static List<Spot> tokenSpots() {
		return List.copyOf(TOKENS);
	}

	/** Picks where the golden tokens hide this time. */
	static List<Spot> hide(Random r, int n) {
		List<Spot> l = new ArrayList<>(TOKENS);
		java.util.Collections.shuffle(l, r);
		return l.subList(0, n);
	}
}
