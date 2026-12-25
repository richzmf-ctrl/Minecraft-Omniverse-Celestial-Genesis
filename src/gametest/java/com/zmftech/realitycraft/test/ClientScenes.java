package com.zmftech.realitycraft.test;

import java.util.Locale;

import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import com.zmftech.realitycraft.block.TreeBlockEntity;
import com.zmftech.realitycraft.client.Performance;
import com.zmftech.realitycraft.client.RealityCraftClient;
import com.zmftech.realitycraft.client.avatar.AvatarManager;
import com.zmftech.realitycraft.client.screen.AboutScreen;
import com.zmftech.realitycraft.client.screen.CharacterScreen;
import com.zmftech.realitycraft.client.screen.ChristmasScreen;
import com.zmftech.realitycraft.client.screen.EnvironmentScreen;
import com.zmftech.realitycraft.client.screen.GiftWrapScreen;
import com.zmftech.realitycraft.client.screen.GraphicsScreen;
import com.zmftech.realitycraft.client.screen.HomeScreen;
import com.zmftech.realitycraft.client.screen.PerformanceScreen;
import com.zmftech.realitycraft.client.screen.PhotoScreen;
import com.zmftech.realitycraft.client.screen.TreeEditorScreen;
import com.zmftech.realitycraft.core.AvatarSpec;
import com.zmftech.realitycraft.core.QualityProfile;
import com.zmftech.realitycraft.core.TreeDecor;

/** Builds a small Christmas scene in a real client and photographs it. Also proves that every screen opens without errors. */
public class ClientScenes implements FabricClientGameTest {
	private ClientGameTestContext c;
	private TestSingleplayerContext w;
	private int gy;

	private void cmd(String s, Object... a) {
		w.getServer().runCommand(String.format(Locale.ROOT, s, a));
	}

	private void set(int x, int y, int z, String b) {
		cmd("setblock %d %d %d %s", x, gy + y, z, b);
	}

	private void rc(int x, int y, int z, String b, String facing) {
		set(x, y, z, "realitycraft:" + b + "[facing=" + facing + "]");
	}

	private void fill(int x0, int y0, int z0, int x1, int y1, int z1, String b) {
		cmd("fill %d %d %d %d %d %d %s", x0, gy + y0, z0, x1, gy + y1, z1, b);
	}

	private void stand(double x, double y, double z, float yaw, float pitch) {
		cmd("tp @p %.2f %.2f %.2f %.1f %.1f", x, gy + y, z, yaw, pitch);
		c.waitTicks(12);
		w.getConnection().waitForChunksRender();
	}

	private void shot(String name) {
		c.waitTicks(3);
		c.takeScreenshot(name);
		System.out.println("SCENE " + name + " " + System.currentTimeMillis() / 1000);
	}

	private void tree(int x, int y, int z, String variety, int size, TreeDecor.Preset p) {
		BlockPos pos = new BlockPos(x, gy + y, z);
		w.getServer().runOnServer(s -> {
			var level = w.getConnection().getServerLevel();
			var b = com.zmftech.realitycraft.content.RcContent.BLOCKS.get(variety + "_christmas_tree");
			var st = b.defaultBlockState().setValue(com.zmftech.realitycraft.block.TreeBlock.SIZE, size);
			level.setBlock(pos, st, 3);
			b.setPlacedBy(level, pos, st, w.getConnection().getServerPlayer(), new net.minecraft.world.item.ItemStack(b));
			if (p != null) ((TreeBlockEntity) level.getBlockEntity(pos)).applyDesign(TreeDecor.preset(p, com.zmftech.realitycraft.core.TreeShape.Size.values()[size]), w.getConnection().getServerPlayer());
		});
	}

	private void avatar(java.util.function.Consumer<AvatarSpec> e) {
		c.runOnClient(mc -> {
			AvatarSpec s = new AvatarSpec();
			e.accept(s);
			RealityCraftClient.CONFIG.avatar = s.encode();
			RealityCraftClient.sendAvatar();
		});
		c.waitTicks(30);
	}

	private void camera(CameraType t) {
		c.runOnClient(mc -> mc.options.setCameraType(t));
	}

	private void photo(String look, float fov, String name) {
		c.runOnClient(mc -> {
			CameraType t = mc.options.getCameraType();
			PhotoScreen p = new PhotoScreen();
			mc.gui.setScreen(p);
			p.set(look, fov, 0);
			mc.options.setCameraType(t);
		});
		c.waitTicks(4);
		c.takeScreenshot(name);
		c.setScreen(() -> null);
		c.waitTicks(2);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		c.getInput().resizeWindow(1120, 630);
		c.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.options.hideSplashTexts().set(true);
			Performance.apply(QualityProfile.HIGH);
			mc.options.renderDistance().set(6);
			RealityCraftClient.CONFIG.colorGrade = false;
		});
		c.waitTicks(20);
		c.waitFor(mc -> mc.gui.overlay() == null, 2400);
		c.setScreen(HomeScreen::new);
		c.waitTicks(3);
		shot("menu_title");
		c.setScreen(() -> null);
		c.waitTicks(2);
		try (TestSingleplayerContext world = c.worldBuilder().adjustSettings(s -> s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE)).create()) {
			w = world;
			world.getConnection().waitForChunksRender();
			gy = c.computeOnClient(mc -> mc.player.blockPosition().getY());
			cmd("gamerule advance_time false");
			cmd("gamerule advance_weather false");
			cmd("gamerule spawn_mobs false");
			cmd("gamerule send_command_feedback false");
			cmd("time set 6000");
			materials();
			outdoor();
			room();
			references();
			people();
			screens();
		}
	}

	private void materials() {
		fill(-20, -1, 20, 0, -1, 40, "minecraft:grass_block");
		String[] row = {"oak_planks", "spruce_planks", "birch_planks", "dark_oak_planks", "oak_log", "birch_log", "stone", "cobblestone", "stone_bricks", "bricks", "deepslate", "sandstone", "gravel", "sand", "snow_block", "coal_ore", "gold_ore", "diamond_ore", "crafting_table", "bookshelf", "furnace[lit=true,facing=north]", "barrel", "iron_block", "gold_block", "red_wool", "green_concrete", "glass", "ice", "oak_leaves[persistent=true]", "spruce_leaves[persistent=true]"};
		for (int i = 0; i < row.length; i++) set(-6 - i % 10, 2 - i / 10, 34, "minecraft:" + row[i]);
		String[] plants = {"short_grass", "poppy", "fern", "dandelion", "oxeye_daisy", "short_grass", "cornflower", "red_tulip", "short_grass", "allium"};
		for (int i = 0; i < plants.length; i++) set(-6 - i, 0, 32, "minecraft:" + plants[i]);
		fill(-14, -1, 28, -12, -1, 30, "minecraft:water");
		stand(-10.5, 0, 27, 0, 6);
		c.runOnClient(mc -> mc.gui.hud.toggle());
		shot("materials");
		for (int x : new int[]{-17, -4}) {
			fill(x, 0, 37, x, 4, 37, "minecraft:oak_log");
			fill(x - 2, 4, 35, x + 2, 5, 39, "minecraft:oak_leaves[persistent=true] replace air");
			fill(x - 1, 6, 36, x + 1, 6, 38, "minecraft:oak_leaves[persistent=true] replace air");
		}
		stand(-10.5, 1, 22, 0, 4);
		shot("landscape");
	}

	private void outdoor() {
		fill(-14, -1, -14, 14, -1, 14, "minecraft:snow_block");
		String[] v = {"fraser_fir", "balsam_fir", "blue_spruce", "artificial_white", "snowy", "norway_spruce"};
		TreeDecor.Preset[] p = {TreeDecor.Preset.TRADITIONAL, TreeDecor.Preset.GOLDEN, TreeDecor.Preset.WINTER_WONDERLAND, TreeDecor.Preset.PRIDE, null, TreeDecor.Preset.NOSTALGIC};
		for (int i = 0; i < v.length; i++) tree(-10 + i * 4, 0, -10, v[i], i == 5 ? 3 : 2, p[i]);
		stand(0, 0, -3.2, 180, 4);
		shot("trees_day");
		cmd("time set 18000");
		c.waitTicks(10);
		shot("trees_night");
		tree(-9, 0, 9, "public", 4, TreeDecor.Preset.TRADITIONAL);
		String[] d = {"festive_streetlight", "snowy_bench", "snowman", "reindeer", "christmas_sleigh", "bakery_stall", "toy_stall", "candy_cane_post", "mailbox"};
		for (int i = 0; i < d.length; i++) rc(-4 + i * 2, 0, 9, d[i], "north");
		cmd("time set 13000");
		stand(-1, 0, 1.5, 0, -4);
		shot("market_dusk");
		photo("nostalgic_christmas", 70, "market_photo");
	}

	private void room() {
		int x = 30, z = 0;
		fill(x, -1, z, x + 10, 5, z + 9, "minecraft:spruce_planks");
		fill(x + 1, 0, z + 1, x + 9, 4, z + 8, "minecraft:air");
		fill(x + 1, 0, z + 1, x + 9, 0, z + 1, "minecraft:air");
		fill(x, 0, z, x + 10, 4, z, "minecraft:white_terracotta");
		fill(x, 0, z + 1, x, 4, z + 8, "minecraft:white_terracotta");
		fill(x + 10, 0, z + 1, x + 10, 4, z + 8, "minecraft:white_terracotta");
		fill(x + 7, 1, z, x + 8, 2, z, "minecraft:glass");
		fill(x + 3, 0, z, x + 5, 4, z, "minecraft:bricks");
		for (int i = 3; i <= 5; i++) rc(x + i, 0, z + 1, "brick_fireplace", "south");
		set(x + 3, 0, z + 1, "realitycraft:brick_fireplace[facing=south,lit=false]");
		set(x + 5, 0, z + 1, "realitycraft:brick_fireplace[facing=south,lit=false]");
		for (int i = 3; i <= 5; i++) rc(x + i, 1, z + 1, "mantel_garland", "south");
		rc(x + 4, 2, z + 1, "christmas_wreath", "south");
		rc(x + 3, 2, z + 1, "red_stocking", "south");
		rc(x + 5, 2, z + 1, "green_stocking", "south");
		for (int i = 1; i <= 9; i++) if (i < 3 || i > 5) rc(x + i, 3, z + 1, "lit_garland", "south");
		tree(x + 2, 0, z + 3, "norway_spruce", 2, TreeDecor.Preset.NOSTALGIC);
		set(x + 1, 0, z + 5, "realitycraft:gift_box[facing=east,wrapped=true,paper=0,ribbon=1]");
		set(x + 3, 0, z + 5, "realitycraft:gift_box[facing=north,wrapped=true,paper=1,ribbon=1]");
		set(x + 2, 0, z + 5, "realitycraft:gift_box[facing=north,wrapped=true,paper=3,ribbon=0]");
		rc(x + 9, 0, z + 3, "red_velvet_sofa", "west");
		rc(x + 9, 0, z + 4, "red_velvet_sofa", "west");
		rc(x + 9, 0, z + 2, "floor_lamp", "west");
		rc(x + 7, 0, z + 2, "armchair", "south");
		rc(x + 7, 0, z + 4, "coffee_table", "west");
		rc(x + 7, 1, z + 4, "cookie_plate", "west");
		fill(x + 5, 0, z + 5, x + 6, 0, z + 6, "realitycraft:christmas_rug");
		rc(x + 9, 0, z + 5, "nightstand", "west");
		rc(x + 9, 1, z + 5, "candle_trio", "west");
		rc(x + 6, 0, z + 1, "red_nutcracker", "south");
		rc(x + 8, 0, z + 1, "toy_train", "south");
		cmd("time set 18000");
		stand(x + 5.2, 0, z + 7.9, 172, 6);
		shot("living_room");
		photo("nostalgic_christmas", 74, "living_room_photo");
		int kx = 50;
		fill(kx, -1, 0, kx + 10, 4, 7, "minecraft:birch_planks");
		fill(kx + 1, 0, 1, kx + 9, 3, 7, "minecraft:air");
		fill(kx, 0, 0, kx + 10, 3, 0, "minecraft:smooth_quartz");
		String[] k = {"refrigerator", "kitchen_counter", "kitchen_sink", "oven", "stove", "kitchen_cabinet", "wardrobe", "dresser", "standing_mirror"};
		for (int i = 0; i < k.length; i++) rc(kx + 1 + i, 0, 1, k[i], "south");
		String[] f = {"dining_chair", "dining_table", "dining_chair", "television", "bathtub", "toilet", "bathroom_sink", "single_bed", "recliner"};
		for (int i = 0; i < f.length; i++) rc(kx + 1 + i, 0, 4, f[i], i == 0 ? "east" : i == 2 ? "west" : "south");
		rc(kx + 2, 1, 4, "roast_turkey", "south");
		set(kx + 4, 0, 4, "realitycraft:television[facing=south,lit=true]");
		set(kx + 5, 3, 3, "minecraft:lantern[hanging=true]");
		set(kx + 9, 3, 3, "minecraft:lantern[hanging=true]");
		set(kx + 2, 3, 2, "minecraft:lantern[hanging=true]");
		stand(kx + 5.5, 1.2, 9.4, 180, 16);
		shot("furniture");
	}

	/** Scenes laid out after the art direction photos: decorated rooms, a snowy city park, a shop front and a lagoon. */
	private void references() {
		int x = 60, z = 0;
		cmd("time set 18000");
		fill(x, -1, z, x + 16, 6, z + 10, "minecraft:dark_oak_planks");
		fill(x + 1, 0, z + 1, x + 15, 5, z + 9, "minecraft:air");
		fill(x + 1, 0, z, x + 15, 5, z, "minecraft:white_terracotta");
		fill(x + 1, 5, z + 1, x + 15, 5, z + 9, "minecraft:birch_planks");
		for (int i = 0; i < 3; i++) fill(x + 2 + i * 5, 1, z, x + 4 + i * 5, 3, z, "minecraft:glass");
		TreeDecor.Preset[] p = {TreeDecor.Preset.HOME, TreeDecor.Preset.TINSEL, TreeDecor.Preset.VELVET_BOWS};
		String[] v = {"balsam_fir", "fraser_fir", "norway_spruce"};
		for (int i = 0; i < 3; i++) tree(x + 3 + i * 5, 0, z + 3, v[i], 2, p[i]);
		set(x + 2, 0, z + 5, "realitycraft:gift_box[facing=north,wrapped=true,paper=0,ribbon=0]");
		set(x + 4, 0, z + 5, "realitycraft:gift_box[facing=north,wrapped=true,paper=1,ribbon=1]");
		stand(x + 8.5, 0, z + 9.3, 180, -2);
		c.waitTicks(20);
		photo("natural_realism", 74, "ref_three_trees");
		for (int i = 0; i < 3; i++) {
			stand(x + 3.5 + i * 5, 0, z + 7.6, 180, 0);
			photo(i == 0 ? "nostalgic_christmas" : "natural_realism", 52, "ref_tree_" + p[i].id());
		}
		// snowy city park at night
		x = 60;
		z = 40;
		fill(x - 14, -1, z - 4, x + 14, -1, z + 24, "minecraft:snow_block");
		fill(x + 3, -1, z - 4, x + 6, -1, z + 24, "minecraft:stone_bricks");
		for (int i = 0; i < 7; i++) {
			int h = 10 + (i * 7 % 5) * 3, bx = x - 14 + i * 4;
			fill(bx, 0, z + 22, bx + 3, h, z + 24, i % 2 == 0 ? "minecraft:bricks" : "minecraft:brown_terracotta");
			for (int f = 1; f < h - 1; f += 3) for (int k = 1; k < 3; k++) if ((i * 3 + f + k * 5) % 4 != 0) set(bx + k, f, z + 22, "minecraft:shroomlight");
		}
		int[][] t = {{-8, 12}, {-3, 16}, {9, 13}, {11, 5}, {-11, 5}};
		for (int[] q : t) {
			fill(x + q[0], 0, z + q[1], x + q[0], 5, z + q[1], "minecraft:dark_oak_log");
			fill(x + q[0] - 2, 5, z + q[1] - 2, x + q[0] + 2, 6, z + q[1] + 2, "realitycraft:frosted_branches keep");
			fill(x + q[0] - 1, 7, z + q[1] - 2, x + q[0] + 1, 8, z + q[1] + 1, "realitycraft:frosted_branches keep");
			set(x + q[0] + 3, 6, z + q[1], "realitycraft:frosted_branches");
			set(x + q[0] - 1, 4, z + q[1], "realitycraft:frosted_branches");
		}
		for (int i = 0; i < 12; i++) rc(x + 2, 0, z + i, "snowy_iron_fence", "east");
		for (int[] q : new int[][]{{0, 1}, {-1, 3}, {-3, 2}, {0, 5}, {-2, 6}, {-5, 4}, {0, 8}, {-4, 8}}) rc(x + q[0], 0, z + q[1], "snowy_shrub", "north");
		rc(x - 5, 0, z + 10, "snowy_stone_urn", "north");
		for (int i = 0; i < 3; i++) rc(x + 7, 0, z + 4 + i * 6, "globe_street_lamp", "north");
		tree(x - 1, 0, z + 11, "snowy", 2, null);
		for (int i = 0; i < 3; i++) rc(x + 7, 0, z + 6 + i * 6, "snowy_bench", "west");
		stand(x + 1.5, 1, z - 3.5, 0, -4);
		c.waitTicks(25);
		photo("snowfall_night", 66, "ref_city_park");
		// shop front at dusk
		cmd("time set 12600");
		x = 60;
		z = 80;
		fill(x - 8, -1, z - 10, x + 8, -1, z, "minecraft:stone_bricks");
		fill(x - 8, 0, z + 1, x + 8, 8, z + 1, "minecraft:red_terracotta");
		for (int i = -1; i <= 1; i++) {
			fill(x + i * 5 - 1, 1, z + 1, x + i * 5 + 1, 3, z + 1, "minecraft:glass");
			fill(x + i * 5 - 1, 1, z + 3, x + i * 5 + 1, 3, z + 3, "minecraft:birch_planks");
			fill(x + i * 5 - 1, 0, z + 2, x + i * 5 + 1, 0, z + 2, "minecraft:birch_planks");
			set(x + i * 5, 3, z + 2, "minecraft:lantern[hanging=true]");
			rc(x + i * 5, 1, z + 2, i == 0 ? "toy_train" : "nutcracker", "north");
			for (int k = -2; k <= 2; k++) rc(x + i * 5 + k, 4, z, "storefront_garland", "north");
			for (int k = 0; k < 4; k++) rc(x + i * 5 + 2, k, z, "storefront_garland", "north");
			rc(x + i * 5, 6, z, "velvet_wall_bow", "north");
		}
		for (int k = 0; k < 6; k++) rc(x - 8, k, z, "storefront_garland", "north");
		rc(x - 5, 0, z - 4, "globe_street_lamp", "north");
		stand(x + 5.5, 0, z - 7, 30, -8);
		c.waitTicks(20);
		photo("natural_realism", 72, "ref_storefront");
		avatar(s -> {
			s.fromSkin = false;
			s.hairStyle = AvatarSpec.Hair.LONG;
			s.hair = 0xC9A468;
			s.skin = 0xDDA17C;
			s.eyes = 0x5C8FB0;
			s.hat = AvatarSpec.Hat.CAP;
			s.topStyle = AvatarSpec.Top.LEATHER_JACKET;
			s.top = 0x4A2A22;
			s.neck = AvatarSpec.Neck.LONG_RED_SCARF;
		});
		stand(x + 1.5, 0, z - 3.2, 165, 0);
		camera(CameraType.THIRD_PERSON_FRONT);
		c.waitTicks(20);
		photo("natural_realism", 19, "ref_storefront_portrait");
		// lagoon at noon
		cmd("time set 5000");
		x = 60;
		z = 120;
		fill(x - 12, -4, z - 12, x + 12, -4, z + 12, "minecraft:sand");
		fill(x - 12, -3, z - 12, x + 12, -1, z + 12, "minecraft:water");
		fill(x - 1, -3, z - 1, x + 1, -2, z + 1, "minecraft:smooth_sandstone");
		c.runOnClient(mc -> RealityCraftClient.CONFIG.driftingSnow = false);
		fill(x - 5, 0, z + 9, x + 5, 9, z + 11, "minecraft:mossy_cobblestone");
		fill(x - 12, 0, z + 11, x + 12, 9, z + 12, "minecraft:mossy_cobblestone");
		set(x - 4, 9, z + 8, "minecraft:water");
		set(x - 3, 9, z + 8, "minecraft:water");
		fill(x + 6, -1, z - 12, x + 12, -1, z + 6, "minecraft:spruce_planks");
		c.waitTicks(60);
		avatar(s -> {
			s.fromSkin = false;
			s.hairStyle = AvatarSpec.Hair.TOUSLED;
			s.hair = 0x4B3221;
			s.streaks = AvatarSpec.Streaks.HIGHLIGHTS;
			s.skin = 0xD79C74;
			s.eyes = 0x6B7F8A;
			s.topStyle = AvatarSpec.Top.BARE;
			s.bottomStyle = AvatarSpec.Bottom.SWIM_SHORTS;
			s.bottom = 0xE9DFA8;
			s.shoeStyle = AvatarSpec.Shoes.BAREFOOT;
			s.neck = AvatarSpec.Neck.SILVER_CHAIN;
		});
		stand(x + .5, -1, z + .5, 170, 0);
		System.out.println("LAGOON player y " + c.computeOnClient(mc -> mc.player.getY()) + " ground " + gy + " below " + w.getServer().computeOnServer(s -> w.getConnection().getServerLevel().getBlockState(new BlockPos(60, gy - 2, 120)).toString()));
		c.waitTicks(40);
		photo("summer_vacation", 46, "ref_lagoon");
		photo("summer_vacation", 15, "ref_lagoon_portrait");
		camera(CameraType.FIRST_PERSON);
		stand(x + 7.5, 0, z - 2, 110, 38);
		c.waitTicks(60);
		photo("summer_vacation", 70, "ref_water_from_deck");
		c.runOnClient(mc -> RealityCraftClient.CONFIG.driftingSnow = true);
	}

	private void people() {
		cmd("time set 6000");
		fill(-34, -1, -8, -24, -1, 4, "minecraft:snow_block");
		avatar(s -> {
			s.hairStyle = AvatarSpec.Hair.MESSY;
			s.fromSkin = true;
		});
		stand(-29, 0, 0, 20, 0);
		camera(CameraType.THIRD_PERSON_FRONT);
		c.waitFor(mc -> AvatarManager.textureBytes() > 0, 400);
		c.waitTicks(5);
		photo("natural_realism", 34, "avatar_from_skin");
		photo("natural_realism", 13, "portrait_from_skin");
		avatar(s -> {
			s.fromSkin = false;
			s.hairStyle = AvatarSpec.Hair.LONG;
			s.hair = 0x6B3F22;
			s.skin = 0xE6B796;
			s.eyes = 0x4F7F5A;
			s.topStyle = AvatarSpec.Top.CHRISTMAS_SWEATER;
			s.top = 0xA5232A;
			s.shoeStyle = AvatarSpec.Shoes.WINTER_BOOTS;
			s.neck = AvatarSpec.Neck.RED_SCARF;
			s.freckles = true;
		});
		photo("cozy_winter", 34, "avatar_sweater");
		photo("cozy_winter", 13, "portrait_sweater");
		cmd("item replace entity @p weapon.mainhand with realitycraft:hot_chocolate");
		c.waitTicks(10);
		photo("cozy_winter", 40, "avatar_holding");
		camera(CameraType.FIRST_PERSON);
		cmd("item replace entity @p weapon.mainhand with minecraft:air");
		c.waitTicks(15);
		// walking, seen from behind
		camera(CameraType.THIRD_PERSON_BACK);
		c.getInput().holdKeyFor(o -> o.keyUp, 14);
		c.takeScreenshot("avatar_walking");
		c.waitTicks(10);
		// sitting on a bench
		rc(-29, 0, 2, "garden_bench", "north");
		stand(-28.5, 0, .4, 0, 0);
		w.getServer().runOnServer(s -> {
			var lv = w.getConnection().getServerLevel();
			var pos = new BlockPos(-29, gy, 2);
			lv.getBlockState(pos).useWithoutItem(lv, w.getConnection().getServerPlayer(), new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false));
		});
		c.waitTicks(15);
		c.runOnClient(mc -> mc.player.setYRot(200));
		camera(CameraType.THIRD_PERSON_FRONT);
		c.waitTicks(10);
		c.takeScreenshot("avatar_sitting");
		w.getServer().runOnServer(s -> w.getConnection().getServerPlayer().stopRiding());
		camera(CameraType.FIRST_PERSON);
		c.waitTicks(5);
	}

	private void screens() {
		c.runOnClient(mc -> mc.gui.hud.toggle());
		c.setScreen(CharacterScreen::new);
		c.waitTicks(40);
		shot("screen_character");
		c.setScreen(GraphicsScreen::new);
		shot("screen_graphics");
		c.setScreen(PerformanceScreen::new);
		shot("screen_performance");
		c.setScreen(EnvironmentScreen::new);
		shot("screen_environment");
		c.setScreen(ChristmasScreen::new);
		shot("screen_workshop");
		c.setScreen(AboutScreen::new);
		shot("screen_about");
		c.setScreen(() -> null);
		stand(-2, 0, -4.6, 160, 2);
		c.setScreen(() -> new TreeEditorScreen(new BlockPos(-2, gy, -10)));
		c.waitTicks(3);
		shot("screen_tree_editor");
		set(0, 0, -5, "realitycraft:gift_box");
		c.waitTicks(5);
		c.setScreen(() -> new GiftWrapScreen(new BlockPos(0, gy, -5)));
		shot("screen_gift");
		c.setScreen(() -> null);
		// switching profiles while playing must not break anything
		for (QualityProfile p : new QualityProfile[]{QualityProfile.POTATO, QualityProfile.LOW, QualityProfile.CINEMATIC}) {
			c.runOnClient(mc -> {
				Performance.apply(p);
				mc.options.renderDistance().set(5);
				RealityCraftClient.CONFIG.dashboard = true;
			});
			c.waitTicks(20);
			c.waitFor(mc -> mc.gui.overlay() == null, 2400);
			c.waitTicks(20);
			w.getConnection().waitForChunksRender();
			c.takeScreenshot("profile_" + p.name().toLowerCase(Locale.ROOT));
		}
	}
}
