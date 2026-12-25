package com.zmftech.realitycraft.test;

import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.block.DecorBlock;
import com.zmftech.realitycraft.block.DecorStorageBlockEntity;
import com.zmftech.realitycraft.block.GiftBoxBlock;
import com.zmftech.realitycraft.block.GiftBoxBlockEntity;
import com.zmftech.realitycraft.block.SeatEntity;
import com.zmftech.realitycraft.block.TreeBlock;
import com.zmftech.realitycraft.block.TreeBlockEntity;
import com.zmftech.realitycraft.block.TreePartBlock;
import com.zmftech.realitycraft.content.RcContent;
import com.zmftech.realitycraft.core.OrnamentKind;
import com.zmftech.realitycraft.core.TreeDecor;
import com.zmftech.realitycraft.core.TreeShape;
import com.zmftech.realitycraft.net.RcNetwork;

public class ServerTests {
	private static final BlockPos C = new BlockPos(4, 1, 4);

	private static ServerPlayer player(GameTestHelper h, GameType mode) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(mode);
		p.getInventory().clearContent();
		Vec3 v = h.absoluteVec(new Vec3(4.5, 1, 1.5));
		p.snapTo(v.x, v.y, v.z);
		return p;
	}

	private static void done(GameTestHelper h, ServerPlayer... players) {
		for (ServerPlayer p : players) h.getLevel().getServer().getPlayerList().remove(p);
		h.succeed();
	}

	private static int count(ServerPlayer p, Item it) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(it)) n += p.getInventory().getItem(i).getCount();
		return n;
	}

	private static int dropped(GameTestHelper h, Item it) {
		int n = 0;
		for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(C)).inflate(6))) if (e.getItem().is(it)) n += e.getItem().getCount();
		return n;
	}

	private static TreeBlockEntity tree(GameTestHelper h, ServerPlayer p, String id) {
		Block b = RcContent.BLOCKS.get(id);
		BlockPos pos = h.absolutePos(C);
		BlockState s = b.defaultBlockState().setValue(TreeBlock.SIZE, TreeShape.Size.MEDIUM.ordinal());
		h.getLevel().setBlock(pos, s, 3);
		b.setPlacedBy(h.getLevel(), pos, s, p, new ItemStack(b));
		return (TreeBlockEntity) h.getLevel().getBlockEntity(pos);
	}

	@GameTest
	public void everyBlockCanBePlacedAndDropsSomething(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos pos = h.absolutePos(C);
		for (Map.Entry<String, Block> e : RcContent.BLOCKS.entrySet()) {
			if (e.getValue() instanceof TreePartBlock) continue;
			level.setBlock(pos, e.getValue().defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			BlockState s = level.getBlockState(pos);
			h.assertTrue(s.is(e.getValue()), "placed " + e.getKey());
			h.assertTrue(!s.getShape(level, pos).isEmpty(), "has a shape " + e.getKey());
			h.assertTrue(!Block.getDrops(s, level, pos, level.getBlockEntity(pos), null, ItemStack.EMPTY).isEmpty(), "drops something: " + e.getKey());
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL_IMMEDIATE);
		}
		h.succeed();
	}

	@GameTest
	public void everyItemHasARecipe(GameTestHelper h) {
		java.util.Set<String> made = new java.util.HashSet<>();
		for (var r : h.getLevel().getServer().getRecipeManager().getRecipes()) if (r.id().identifier().getNamespace().equals(RealityCraft.MOD_ID)) made.add(r.id().identifier().getPath());
		for (String id : RcContent.ITEMS.keySet()) h.assertTrue(made.contains(id), "recipe for " + id);
		h.succeed();
	}

	@GameTest
	public void seventyFiveChristmasEntries(GameTestHelper h) {
		long furniture = RcContent.BLOCKS.values().stream().filter(b -> b instanceof DecorBlock d && d.spec().group().equals("furniture")).count();
		long all = RcContent.ITEMS.keySet().stream().map(RealityCraft::id).filter(BuiltInRegistries.ITEM::containsKey).count();
		h.assertTrue(all - furniture >= 75, "Christmas entries: " + (all - furniture));
		h.succeed();
	}

	@GameTest
	public void treeFillsItsCellsAndComesDownWhole(GameTestHelper h) {
		ServerPlayer p = player(h, GameType.SURVIVAL);
		tree(h, p, "norway_spruce_christmas_tree");
		BlockPos base = h.absolutePos(C);
		for (int[] c : TreeShape.cells(TreeShape.Size.MEDIUM)) h.assertTrue(h.getLevel().getBlockState(base.offset(c[0], c[1], c[2])).is(RcContent.TREE_PART), "cell filled");
		h.getLevel().destroyBlock(base.above(), true, p, 512);
		h.assertTrue(h.getLevel().getBlockState(base).isAir(), "trunk gone");
		for (int[] c : TreeShape.cells(TreeShape.Size.MEDIUM)) h.assertTrue(h.getLevel().getBlockState(base.offset(c[0], c[1], c[2])).isAir(), "cell cleared");
		h.assertValueEqual(dropped(h, RcContent.ITEMS.get("norway_spruce_christmas_tree")), 1, "exactly one tree dropped");
		done(h, p);
	}

	@GameTest
	public void decorationsSurviveSaveAndLoad(GameTestHelper h) {
		ServerPlayer p = player(h, GameType.CREATIVE);
		TreeBlockEntity t = tree(h, p, "fraser_fir_christmas_tree");
		t.applyDesign(TreeDecor.preset(TreeDecor.Preset.NOSTALGIC, TreeShape.Size.MEDIUM), p);
		String before = t.decor().encode();
		h.assertTrue(t.decor().ornaments.size() > 30, "decorated");
		BlockEntity copy = BlockEntity.loadStatic(t.getBlockPos(), t.getBlockState(), t.saveWithFullMetadata(h.getLevel().registryAccess()), h.getLevel().registryAccess());
		h.assertTrue(copy instanceof TreeBlockEntity c && c.decor().encode().equals(before), "identical after reload");
		h.assertTrue(t.getBlockState().getValue(TreeBlock.GLOW) == t.decor().blockLight(), "emits light");
		// the item keeps the decorations too
		ItemStack drop = Block.getDrops(t.getBlockState(), h.getLevel(), t.getBlockPos(), t, null, ItemStack.EMPTY).get(0);
		h.assertTrue(before.equals(drop.get(RcContent.TREE_DECOR)), "drop keeps the decorations");
		done(h, p);
	}

	@GameTest
	public void ornamentsAreNeitherCreatedNorLost(GameTestHelper h) {
		ServerPlayer p = player(h, GameType.SURVIVAL);
		TreeBlockEntity t = tree(h, p, "balsam_fir_christmas_tree");
		Item red = RcContent.ORNAMENTS.get(OrnamentKind.RED_BAUBLE);
		p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(red, 5));
		BlockPos base = t.getBlockPos();
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(base).add(0, .6, -.6), Direction.NORTH, base, false);
		for (int i = 0; i < 3; i++) t.getBlockState().useItemOn(p.getMainHandItem(), h.getLevel(), p, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
		h.assertValueEqual(t.decor().ornaments.size(), 3, "three on the tree");
		h.assertValueEqual(count(p, red), 2, "two left in hand");
		int slot = t.decor().ornaments.firstKey();
		RcNetwork.tree(p, new RcNetwork.TreePayload(base, RcNetwork.TreeAction.REMOVE, slot, 0, 0, 0));
		RcNetwork.tree(p, new RcNetwork.TreePayload(base, RcNetwork.TreeAction.REMOVE, slot, 0, 0, 0));
		h.assertValueEqual(t.decor().ornaments.size() + count(p, red), 5, "still five in total");
		// a survival design only uses what the player owns
		RcNetwork.tree(p, new RcNetwork.TreePayload(base, RcNetwork.TreeAction.PRESET, TreeDecor.Preset.TRADITIONAL.ordinal(), 0, 0, 0));
		h.assertValueEqual(t.decor().ornaments.size() + count(p, red), 5, "five after the design");
		for (TreeDecor.Ornament o : t.decor().ornaments.values()) h.assertTrue(o.kind() == OrnamentKind.RED_BAUBLE, "only owned ornaments");
		done(h, p);
	}

	@GameTest
	public void badTreeRequestsAreIgnored(GameTestHelper h) {
		ServerPlayer p = player(h, GameType.CREATIVE), far = player(h, GameType.CREATIVE), look = player(h, GameType.ADVENTURE);
		TreeBlockEntity t = tree(h, p, "blue_spruce_christmas_tree");
		BlockPos base = t.getBlockPos();
		String before = t.decor().encode();
		RcNetwork.tree(p, new RcNetwork.TreePayload(base, 99, 0, 0, 0, 0, ""));
		RcNetwork.tree(p, new RcNetwork.TreePayload(base, RcNetwork.TreeAction.STYLE, "RCT1;9,9,9,9,9,9,9"));
		RcNetwork.tree(p, new RcNetwork.TreePayload(base, RcNetwork.TreeAction.PRESET, -1, 0, 0, 0));
		RcNetwork.tree(p, new RcNetwork.TreePayload(base, RcNetwork.TreeAction.RESIZE, 0, 0, 0, 0));
		RcNetwork.tree(p, new RcNetwork.TreePayload(base, RcNetwork.TreeAction.ADJUST, 3, 99, 0, 0));
		far.snapTo(base.getX() + 60, base.getY(), base.getZ());
		RcNetwork.tree(far, new RcNetwork.TreePayload(base, RcNetwork.TreeAction.PRESET, 0, 0, 0, 0));
		RcNetwork.tree(look, new RcNetwork.TreePayload(base, RcNetwork.TreeAction.PRESET, 0, 0, 0, 0));
		h.assertTrue(t.decor().encode().equals(before) && TreeBlock.size(t.getBlockState()) == TreeShape.Size.MEDIUM, "nothing changed");
		// flood: only the configured number of requests per second gets through
		ServerPlayer flood = player(h, GameType.CREATIVE);
		int start = t.revision;
		for (int i = 0; i < 200; i++) RcNetwork.tree(flood, new RcNetwork.TreePayload(base, RcNetwork.TreeAction.PRESET, i % 8, 0, 0, 0));
		h.assertTrue(t.revision - start <= RealityCraft.SERVER.editsPerSecond * 2 + 2, "rate limited: " + (t.revision - start));
		done(h, p, far, look, flood);
	}

	@GameTest
	public void treeCanBeResized(GameTestHelper h) {
		ServerPlayer p = player(h, GameType.CREATIVE);
		TreeBlockEntity t = tree(h, p, "douglas_fir_christmas_tree");
		RcNetwork.tree(p, new RcNetwork.TreePayload(t.getBlockPos(), RcNetwork.TreeAction.RESIZE, TreeShape.Size.SMALL.ordinal(), 0, 0, 0));
		h.assertTrue(t.size() == TreeShape.Size.SMALL, "small");
		h.assertTrue(h.getLevel().getBlockState(t.getBlockPos().above(2)).isAir(), "upper cell released");
		h.getLevel().setBlock(t.getBlockPos().above(2), Blocks.STONE.defaultBlockState(), 3);
		RcNetwork.tree(p, new RcNetwork.TreePayload(t.getBlockPos(), RcNetwork.TreeAction.RESIZE, TreeShape.Size.MEDIUM.ordinal(), 0, 0, 0));
		h.assertTrue(t.size() == TreeShape.Size.SMALL && h.getLevel().getBlockState(t.getBlockPos().above(2)).is(Blocks.STONE), "blocked by stone");
		done(h, p);
	}

	private static GiftBoxBlockEntity box(GameTestHelper h) {
		h.setBlock(C, RcContent.GIFT_BOX);
		GiftBoxBlockEntity g = h.getBlockEntity(C, GiftBoxBlockEntity.class);
		g.setItem(0, new ItemStack(Items.DIAMOND, 3));
		g.setItem(4, new ItemStack(Items.COOKIE, 8));
		return g;
	}

	private static void use(GameTestHelper h, ServerPlayer p) {
		BlockPos pos = h.absolutePos(C);
		h.getLevel().getBlockState(pos).useWithoutItem(h.getLevel(), p, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
	}

	@GameTest
	public void presentOpensOnceForItsRecipient(GameTestHelper h) {
		ServerPlayer giver = player(h, GameType.SURVIVAL), other = player(h, GameType.SURVIVAL);
		GiftBoxBlockEntity g = box(h);
		BlockPos pos = h.absolutePos(C);
		RcNetwork.wrap(giver, new RcNetwork.WrapPayload(pos, 2, 3, 0, "SomebodyElse", "Merry Christmas"));
		h.assertTrue(g.wrapped() && g.info().recipient().equals("SomebodyElse"), "wrapped");
		h.assertTrue(!g.getUpdateTag(h.getLevel().registryAccess()).contains("Items"), "contents are not sent to clients");
		if (!g.info().ownerId().equals(other.getUUID().toString())) {
			use(h, other);
			h.assertTrue(g.wrapped() && count(other, Items.DIAMOND) == 0, "a stranger cannot open it");
		}
		use(h, giver);
		use(h, giver);
		h.assertTrue(h.getLevel().getBlockState(pos).isAir(), "box is gone");
		h.assertValueEqual(count(giver, Items.DIAMOND) + dropped(h, Items.DIAMOND), 3, "three diamonds, not six");
		h.assertValueEqual(count(giver, Items.COOKIE) + dropped(h, Items.COOKIE), 8, "eight cookies");
		done(h, giver, other);
	}

	@GameTest
	public void brokenPresentKeepsItsContentsExactlyOnce(GameTestHelper h) {
		ServerPlayer p = player(h, GameType.SURVIVAL);
		GiftBoxBlockEntity g = box(h);
		BlockPos pos = h.absolutePos(C);
		RcNetwork.wrap(p, new RcNetwork.WrapPayload(pos, 0, 1, 0, "", ""));
		h.getLevel().destroyBlock(pos, true, p, 512);
		h.assertValueEqual(dropped(h, Items.DIAMOND), 0, "nothing spills");
		h.assertValueEqual(dropped(h, RcContent.ITEMS.get("gift_box")), 1, "one present");
		ItemStack s = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(6)).stream().map(ItemEntity::getItem).filter(i -> i.is(RcContent.ITEMS.get("gift_box"))).findFirst().orElseThrow();
		h.assertTrue(s.get(RcContent.GIFT_CONTENTS) != null && s.getMaxStackSize() == 1, "contents travel in the item");
		// place it again and open it
		BlockState st = s.get(net.minecraft.core.component.DataComponents.BLOCK_STATE).apply(RcContent.GIFT_BOX.defaultBlockState());
		h.assertTrue(st.getValue(GiftBoxBlock.WRAPPED) && st.getValue(GiftBoxBlock.RIBBON) == 1, "looks the same");
		h.getLevel().setBlock(pos, st, 3);
		h.getLevel().getBlockEntity(pos).applyComponentsFromItemStack(s);
		use(h, p);
		h.assertValueEqual(count(p, Items.DIAMOND) + dropped(h, Items.DIAMOND), 3, "same three diamonds");
		done(h, p);
	}

	@GameTest
	public void openBoxSpillsOnceAndRejectsBadWrapping(GameTestHelper h) {
		ServerPlayer p = player(h, GameType.SURVIVAL);
		GiftBoxBlockEntity g = box(h);
		BlockPos pos = h.absolutePos(C);
		RcNetwork.wrap(p, new RcNetwork.WrapPayload(pos, 9, 0, 0, "", ""));
		h.assertTrue(!g.wrapped(), "unknown paper");
		g.setItem(1, new ItemStack(Items.SHULKER_BOX));
		RcNetwork.wrap(p, new RcNetwork.WrapPayload(pos, 0, 0, 0, "", ""));
		h.assertTrue(!g.wrapped(), "no containers inside presents");
		g.setItem(1, ItemStack.EMPTY);
		h.getLevel().destroyBlock(pos, true, p, 512);
		h.assertValueEqual(dropped(h, Items.DIAMOND), 3, "spilled once");
		h.setBlock(C, RcContent.GIFT_BOX);
		RcNetwork.wrap(p, new RcNetwork.WrapPayload(pos, 0, 0, 0, "", ""));
		h.assertTrue(!h.getBlockEntity(C, GiftBoxBlockEntity.class).wrapped(), "empty boxes stay open");
		done(h, p);
	}

	@GameTest(maxTicks = 100)
	public void hoppersCannotEmptyAWrappedPresent(GameTestHelper h) {
		ServerPlayer p = player(h, GameType.SURVIVAL);
		h.setBlock(C.below(), Blocks.HOPPER);
		GiftBoxBlockEntity g = box(h);
		RcNetwork.wrap(p, new RcNetwork.WrapPayload(h.absolutePos(C), 0, 0, 0, "", ""));
		h.runAfterDelay(40, () -> {
			h.assertTrue(g.getItem(0).getCount() == 3 && g.getItem(4).getCount() == 8, "still full");
			done(h, p);
		});
	}

	@GameTest
	public void furnitureStoresSwitchesAndSeats(GameTestHelper h) {
		ServerPlayer p = player(h, GameType.SURVIVAL);
		h.setBlock(C, RcContent.BLOCKS.get("wardrobe"));
		DecorStorageBlockEntity w = h.getBlockEntity(C, DecorStorageBlockEntity.class);
		h.assertValueEqual(w.getContainerSize(), 27, "27 slots");
		w.setItem(26, new ItemStack(Items.EMERALD, 5));
		BlockEntity copy = BlockEntity.loadStatic(w.getBlockPos(), w.getBlockState(), w.saveWithFullMetadata(h.getLevel().registryAccess()), h.getLevel().registryAccess());
		h.assertTrue(copy instanceof DecorStorageBlockEntity d && d.getItem(26).getCount() == 5, "saved");
		h.getLevel().destroyBlock(h.absolutePos(C), true, p, 512);
		h.assertValueEqual(dropped(h, Items.EMERALD), 5, "contents dropped once");
		h.setBlock(C, RcContent.BLOCKS.get("table_lamp"));
		boolean lit = h.getBlockState(C).getValue(DecorBlock.LIT);
		use(h, p);
		h.assertTrue(h.getBlockState(C).getValue(DecorBlock.LIT) != lit, "lamp switched");
		h.setBlock(C, RcContent.BLOCKS.get("armchair"));
		use(h, p);
		h.assertTrue(p.getVehicle() instanceof SeatEntity, "sitting");
		p.stopRiding();
		h.runAfterDelay(6, () -> {
			h.assertTrue(h.getLevel().getEntitiesOfClass(SeatEntity.class, new AABB(h.absolutePos(C))).isEmpty(), "seat removed");
			done(h, p);
		});
	}

	@GameTest
	public void vanillaRedstoneStillWorksNextToDecorations(GameTestHelper h) {
		h.setBlock(1, 1, 1, Blocks.REDSTONE_BLOCK);
		h.setBlock(2, 1, 1, Blocks.REDSTONE_LAMP);
		h.setBlock(3, 1, 1, RcContent.BLOCKS.get("grey_sofa"));
		h.runAfterDelay(4, () -> {
			h.assertTrue(h.getBlockState(new BlockPos(2, 1, 1)).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT), "lamp lit");
			h.succeed();
		});
	}

	@GameTest
	public void avatarsAreValidatedAndStored(GameTestHelper h) {
		ServerPlayer p = player(h, GameType.SURVIVAL);
		var a = new com.zmftech.realitycraft.core.AvatarSpec();
		a.hat = com.zmftech.realitycraft.core.AvatarSpec.Hat.SANTA;
		RcNetwork.avatar(p, new RcNetwork.AvatarPayload(a.encode()));
		RcNetwork.avatar(p, new RcNetwork.AvatarPayload("1|broken"));
		h.assertTrue(a.encode().equals(p.getAttached(RcNetwork.AVATAR)), "stored");
		done(h, p);
	}
}
