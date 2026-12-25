package com.zmftech.realitycraft.content;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.block.DecorBlock;
import com.zmftech.realitycraft.block.DecorStorageBlockEntity;
import com.zmftech.realitycraft.block.GiftBoxBlock;
import com.zmftech.realitycraft.block.GiftBoxBlockEntity;
import com.zmftech.realitycraft.block.PlateBlockEntity;
import com.zmftech.realitycraft.block.SeatEntity;
import com.zmftech.realitycraft.block.TreeBlock;
import com.zmftech.realitycraft.block.TreeBlockEntity;
import com.zmftech.realitycraft.block.TreePartBlock;
import com.zmftech.realitycraft.core.OrnamentKind;
import com.zmftech.realitycraft.core.TreeShape;

/** Registers everything listed in realitycraft_catalog.json, which the asset generator writes together with the models. */
public final class RcContent {
	/** Behaviour of one decoration, read from the catalogue. Lengths are in sixteenths of a block. */
	public record Spec(String id, String group, double[] shape, int light, double sit, int storage, boolean toggle, boolean startOn, String use, String place, boolean soft, boolean noCollide,
			String sound, double[] flame, int servings, int nutrition, float saturation) {
	}

	public static final Map<String, Block> BLOCKS = new LinkedHashMap<>();
	public static final Map<String, Item> ITEMS = new LinkedHashMap<>();
	public static final Map<OrnamentKind, Item> ORNAMENTS = new EnumMap<>(OrnamentKind.class);
	public static final Map<Item, OrnamentKind> ORNAMENT_OF = new HashMap<>();
	public static final Map<Item, String> ACCESSORIES = new HashMap<>();
	private static final Map<String, List<Item>> TABS = new LinkedHashMap<>();

	public static TreePartBlock TREE_PART;
	public static GiftBoxBlock GIFT_BOX;
	public static BlockEntityType<TreeBlockEntity> TREE_ENTITY;
	public static BlockEntityType<GiftBoxBlockEntity> GIFT_ENTITY;
	public static BlockEntityType<DecorStorageBlockEntity> STORAGE_ENTITY;
	public static BlockEntityType<PlateBlockEntity> PLATE_ENTITY;
	public static BlockEntityType<com.zmftech.realitycraft.block.PortraitBlockEntity> PORTRAIT_ENTITY;
	public static EntityType<SeatEntity> SEAT;
	public static EntityType<com.zmftech.realitycraft.show.HouseguestEntity> HOUSEGUEST;
	public static DataComponentType<String> TREE_DECOR;
	public static DataComponentType<GiftInfo> GIFT_INFO;
	public static DataComponentType<ItemContainerContents> GIFT_CONTENTS;

	private RcContent() {
	}

	private static <T> DataComponentType<T> component(String name, Codec<T> codec) {
		return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, RealityCraft.id(name), DataComponentType.<T>builder().persistent(codec).build());
	}

	private static <B extends Block> B block(String name, Function<BlockBehaviour.Properties, B> f, BlockBehaviour.Properties p) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, RealityCraft.id(name));
		B b = Registry.register(BuiltInRegistries.BLOCK, key, f.apply(p.setId(key)));
		BLOCKS.put(name, b);
		return b;
	}

	private static Item item(String name, String tab, Function<Item.Properties, Item> f, Item.Properties p) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, RealityCraft.id(name));
		Item it = Registry.register(BuiltInRegistries.ITEM, key, f.apply(p.setId(key)));
		ITEMS.put(name, it);
		TABS.computeIfAbsent(tab, k -> new ArrayList<>()).add(it);
		return it;
	}

	private static ResourceKey<BlockSoundSet> sound(String s) {
		return switch (s) {
		case "wool" -> BlockSoundSets.WOOL;
		case "metal" -> BlockSoundSets.METAL;
		case "stone" -> BlockSoundSets.STONE;
		case "glass" -> BlockSoundSets.GLASS;
		case "snow" -> BlockSoundSets.SNOW;
		default -> BlockSoundSets.WOOD;
		};
	}

	private static double[] doubles(JsonObject o, String k) {
		if (!o.has(k)) return null;
		JsonArray a = o.getAsJsonArray(k);
		double[] d = new double[a.size()];
		for (int i = 0; i < d.length; i++) d[i] = a.get(i).getAsDouble();
		return d;
	}

	private static int integer(JsonObject o, String k) {
		return o.has(k) ? o.get(k).getAsInt() : 0;
	}

	private static boolean flag(JsonObject o, String k) {
		return o.has(k) && o.get(k).getAsBoolean();
	}

	private static String text(JsonObject o, String k) {
		return o.has(k) ? o.get(k).getAsString() : "";
	}

	public static void register() {
		TREE_DECOR = component("tree_decor", Codec.string(0, com.zmftech.realitycraft.core.TreeDecor.MAX_ENCODED));
		GIFT_INFO = component("gift_info", GiftInfo.CODEC);
		GIFT_CONTENTS = component("gift_contents", ItemContainerContents.CODEC);

		JsonObject cat;
		try (var in = new InputStreamReader(RcContent.class.getResourceAsStream("/realitycraft_catalog.json"), StandardCharsets.UTF_8)) {
			cat = JsonParser.parseReader(in).getAsJsonObject();
		} catch (java.io.IOException e) {
			throw new IllegalStateException("RealityCraft catalogue is missing from the jar", e);
		}
		List<Block> trees = new ArrayList<>(), storage = new ArrayList<>(), plates = new ArrayList<>(), portraits = new ArrayList<>();
		for (JsonElement e : cat.getAsJsonArray("blocks")) {
			JsonObject o = e.getAsJsonObject();
			String id = text(o, "id"), group = text(o, "group");
			if (flag(o, "tree")) {
				TreeShape.Variety v = null;
				for (TreeShape.Variety x : TreeShape.Variety.values()) if (x.id().equals(id)) v = x;
				TreeShape.Variety variety = java.util.Objects.requireNonNull(v, id);
				Block b = block(id, p -> new TreeBlock(variety, p), BlockBehaviour.Properties.of().strength(.6f, 2f).sound(BlockSoundSets.GRASS).noOcclusion().pushReaction(PushReaction.IMMOVEABLE)
						.lightLevel(s -> s.getValue(TreeBlock.GLOW)));
				trees.add(b);
				item(id, "trees", p -> new BlockItem(b, p), new Item.Properties().stacksTo(16).useBlockDescriptionPrefix());
				continue;
			}
			double[] food = doubles(o, "food");
			Spec s = new Spec(id, group, doubles(o, "shape"), integer(o, "light"), o.has("sit") ? o.get("sit").getAsDouble() : 0, integer(o, "storage"), flag(o, "toggle"), flag(o, "start_on"), text(o, "use"),
					text(o, "place"), flag(o, "soft"), flag(o, "nocollide"), text(o, "sound"), doubles(o, "flame"), integer(o, "servings"), food == null ? 0 : (int) food[0], food == null ? 0 : (float) food[1]);
			BlockBehaviour.Properties p = BlockBehaviour.Properties.of().sound(sound(s.sound())).noOcclusion().strength(s.soft() ? .3f : 1.4f, s.soft() ? .3f : 3f);
			if (s.noCollide()) p.noCollision();
			if (s.light() > 0) p.lightLevel(st -> !s.toggle() || st.getValue(DecorBlock.LIT) ? s.light() : 0);
			Block b = block(id, q -> DecorBlock.create(s, q), p);
			if (s.storage() > 0) storage.add(b);
			if (s.use().equals("plate")) plates.add(b);
			if (s.use().equals("portrait")) portraits.add(b);
			item(id, group, q -> new BlockItem(b, q), new Item.Properties().useBlockDescriptionPrefix());
		}
		TREE_PART = block("tree_part", TreePartBlock::new, BlockBehaviour.Properties.of().strength(.6f, 2f).sound(BlockSoundSets.GRASS).noOcclusion().noLootTable().pushReaction(PushReaction.IMMOVEABLE));
		GIFT_BOX = block("gift_box", GiftBoxBlock::new, BlockBehaviour.Properties.of().strength(.3f, 1200f).sound(BlockSoundSets.WOOL).noOcclusion().pushReaction(PushReaction.IMMOVEABLE));
		item("gift_box", "christmas", p -> new GiftBoxBlock.GiftItem(GIFT_BOX, p), new Item.Properties().stacksTo(16).useBlockDescriptionPrefix());

		for (JsonElement e : cat.getAsJsonArray("items")) {
			JsonObject o = e.getAsJsonObject();
			String id = text(o, "id");
			Item.Properties p = new Item.Properties();
			double[] f = doubles(o, "food");
			if (f != null) {
				FoodProperties fp = new FoodProperties.Builder().nutrition((int) f[0]).saturationModifier((float) f[1]).build();
				if (flag(o, "drink")) p.food(fp, Consumables.DEFAULT_DRINK).usingConvertsTo(Items.GLASS_BOTTLE).stacksTo(16);
				else p.food(fp);
				if (flag(o, "bowl")) p.usingConvertsTo(Items.BOWL).stacksTo(16);
			}
			Item it = item(id, text(o, "group"), Item::new, p);
			if (id.startsWith("ornament_")) {
				OrnamentKind k = OrnamentKind.valueOf(id.substring(9).toUpperCase(java.util.Locale.ROOT));
				ORNAMENTS.put(k, it);
				ORNAMENT_OF.put(it, k);
			}
			if (o.has("accessory")) ACCESSORIES.put(it, id);
		}

		TREE_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, RealityCraft.id("christmas_tree"), FabricBlockEntityTypeBuilder.create(TreeBlockEntity::new, trees.toArray(new Block[0])).build());
		GIFT_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, RealityCraft.id("gift_box"), FabricBlockEntityTypeBuilder.create(GiftBoxBlockEntity::new, GIFT_BOX).build());
		STORAGE_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, RealityCraft.id("storage"), FabricBlockEntityTypeBuilder.create(DecorStorageBlockEntity::new, storage.toArray(new Block[0])).build());
		PLATE_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, RealityCraft.id("plate"), FabricBlockEntityTypeBuilder.create(PlateBlockEntity::new, plates.toArray(new Block[0])).build());
		PORTRAIT_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, RealityCraft.id("portrait"), FabricBlockEntityTypeBuilder.create(com.zmftech.realitycraft.block.PortraitBlockEntity::new, portraits.toArray(new Block[0])).build());
		ResourceKey<EntityType<?>> guest = ResourceKey.create(Registries.ENTITY_TYPE, RealityCraft.id("houseguest"));
		HOUSEGUEST = Registry.register(BuiltInRegistries.ENTITY_TYPE, guest, EntityType.Builder.<com.zmftech.realitycraft.show.HouseguestEntity>of(com.zmftech.realitycraft.show.HouseguestEntity::new, MobCategory.MISC).sized(.6f, 1.8f).eyeHeight(1.62f).noSummon().noSave().noLootTable().fireImmune().clientTrackingRange(8).updateInterval(2).build(guest));
		net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(HOUSEGUEST, net.minecraft.world.entity.Mob.createMobAttributes().add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, .3));
		ResourceKey<EntityType<?>> seat = ResourceKey.create(Registries.ENTITY_TYPE, RealityCraft.id("seat"));
		SEAT = Registry.register(BuiltInRegistries.ENTITY_TYPE, seat, EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC).sized(.01f, .01f).noSummon().fireImmune().clientTrackingRange(6).build(seat));

		tab("christmas", "christmas_wreath");
		tab("trees", "fraser_fir_christmas_tree");
		tab("ornaments", "ornament_red_bauble");
		tab("furniture", "armchair");
		tab("show", "winner_trophy");
	}

	private static void tab(String name, String icon) {
		List<Item> items = List.copyOf(TABS.getOrDefault(name, List.of()));
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, ResourceKey.<CreativeModeTab>create(Registries.CREATIVE_MODE_TAB, RealityCraft.id(name)), FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.realitycraft." + name)).icon(() -> new ItemStack(ITEMS.get(icon))).displayItems((ctx, out) -> items.forEach(out::accept)).build());
	}
}
