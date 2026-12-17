package com.zmftech.omniverse.mc;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import com.zmftech.omniverse.core.garden.BotanyCatalog;
import net.minecraft.world.level.block.state.BlockBehaviour;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;

import com.zmftech.omniverse.core.food.KitchenCatalog;
import com.zmftech.omniverse.core.vehicle.VehicleCatalog;

/** Registers World Kitchen (27 crops, 17 ingredients, 100 foods, 30 drinks, 10 appliances) and vehicles. */
public final class OmniContent {
	public static final Map<String, Item> ITEMS = new LinkedHashMap<>();
	public static final Map<Block, String> APPLIANCES = new LinkedHashMap<>();
	public static final Map<String, Item> SEEDS = new LinkedHashMap<>();
	public static final Map<Item, VehicleCatalog.Vehicle> VEHICLE_KEYS = new LinkedHashMap<>();
	public static final Map<String, Item> VEHICLE_MODELS = new LinkedHashMap<>();
	public static Item SEED_POUCH;
	public static final String[] HUMAN_ITEMS = {"human_creation_crystal", "population_controller", "communication_device", "human_identity_viewer", "local_ai_manager", "realityskin_controller"};

	private OmniContent() {
	}

	static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties props) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, OmniverseMod.id(name));
		Item it = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(props.setId(key)));
		ITEMS.put(name, it);
		return it;
	}

	static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, OmniverseMod.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
	}

	static FoodProperties food(int nutrition, float saturation) {
		return new FoodProperties.Builder().nutrition(Math.max(1, nutrition)).saturationModifier(saturation).build();
	}

	public static void register() {
		for (KitchenCatalog.Crop c : KitchenCatalog.CROPS) {
			Block crop = block(c.id() + "_crop", CropBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.WHEAT));
			SEEDS.put(c.id(), item(c.id() + "_seeds", p -> new BlockItem(crop, p), new Item.Properties().useItemDescriptionPrefix()));
			Item.Properties pp = new Item.Properties();
			if (c.nutrition() > 0) pp.food(food(c.nutrition(), 0.3f));
			item(c.id(), Item::new, pp);
		}
		for (String i : KitchenCatalog.INTERMEDIATES) item(i, Item::new, new Item.Properties());
		for (KitchenCatalog.Recipe r : KitchenCatalog.RECIPES) {
			if (r.kind().equals("PREP")) continue;
			String name = r.output().substring(r.output().indexOf(':') + 1);
			Item.Properties p = new Item.Properties();
			if (r.kind().equals("DRINK")) {
				p.food(food(r.nutrition(), r.saturation()), Consumables.DEFAULT_DRINK).usingConvertsTo(Items.GLASS_BOTTLE).stacksTo(16);
			} else {
				p.food(food(r.nutrition(), r.saturation()));
				if (r.ingredients().stream().anyMatch(g -> g.id().equals("minecraft:bowl"))) p.usingConvertsTo(Items.BOWL).stacksTo(16);
			}
			item(name, Item::new, p);
		}
		for (String a : KitchenCatalog.APPLIANCES) {
			Block b = block(a, Block::new, BlockBehaviour.Properties.of().strength(2.0f, 6.0f).noOcclusion());
			APPLIANCES.put(b, a);
			item(a, p -> new BlockItem(b, p), new Item.Properties());
		}
		SEED_POUCH = item("world_seed_pouch", Item::new, new Item.Properties().stacksTo(16));
		item("celestial_beacon", Item::new, new Item.Properties().stacksTo(1));
		item("observatory_lens", Item::new, new Item.Properties().stacksTo(1));
		item("celestial_model", Item::new, new Item.Properties().stacksTo(1));
		for (String n : HUMAN_ITEMS) item(n, Item::new, new Item.Properties().stacksTo(1));
		// ---- V0.1.2 BotanicalDNA / WitchcraftDNA / LivingStores ----
		for (BotanyCatalog.Herb h : BotanyCatalog.HERBS) {
			if (!h.existingCrop()) {
				Block crop = block(h.id() + "_crop", CropBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.WHEAT));
				SEEDS.put(h.id(), item(h.id() + "_seeds", p -> new BlockItem(crop, p), new Item.Properties().useItemDescriptionPrefix()));
				Item.Properties hp = new Item.Properties();
				if (h.culinary()) hp.food(food(1, 0.1f));
				item(h.id(), Item::new, hp);
			}
			item("dried_" + h.id(), Item::new, new Item.Properties());
		}
		for (String b : BotanyCatalog.BLENDS) item(b, Item::new, new Item.Properties().stacksTo(16));
		for (String t : BotanyCatalog.TEAS)
			item(t, Item::new, new Item.Properties().food(food(2, 0.3f), Consumables.DEFAULT_DRINK).usingConvertsTo(Items.GLASS_BOTTLE).stacksTo(16));
		for (String s : BotanyCatalog.SUPPLY_ITEMS) item(s, Item::new, new Item.Properties().stacksTo(s.endsWith("deck") || s.equals("wooden_wand") || s.equals("book_of_shadows") || s.equals("pendulum") ? 1 : 64));
		for (String s : BotanyCatalog.TOOL_ITEMS) item(s, Item::new, new Item.Properties().stacksTo(s.equals("compost") || s.equals("garden_fertilizer") || s.equals("garden_soil") ? 64 : 1));
		for (String a : BotanyCatalog.APPLIANCES) {
			Block b = block(a, Block::new, BlockBehaviour.Properties.of().strength(1.5f, 4.0f).noOcclusion());
			APPLIANCES.put(b, a);
			item(a, p -> new BlockItem(b, p), new Item.Properties());
		}
		for (VehicleCatalog.Vehicle v : VehicleCatalog.ALL) {
			Item keys = item(v.id() + "_keys", Item::new, new Item.Properties().stacksTo(1));
			VEHICLE_KEYS.put(keys, v);
			VEHICLE_MODELS.put(v.id(), item(v.id() + "_model", Item::new, new Item.Properties().stacksTo(1)));
		}

		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, ResourceKey.create(Registries.CREATIVE_MODE_TAB, OmniverseMod.id("kitchen")), FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.zmf_omniverse.kitchen"))
				.icon(() -> new ItemStack(ITEMS.get("margherita_pizza")))
				.displayItems((ctx, out) -> {
					out.accept(SEED_POUCH);
					for (String a : KitchenCatalog.APPLIANCES) out.accept(ITEMS.get(a));
					for (KitchenCatalog.Crop c : KitchenCatalog.CROPS) {
						out.accept(ITEMS.get(c.id() + "_seeds"));
						out.accept(ITEMS.get(c.id()));
					}
					for (String i : KitchenCatalog.INTERMEDIATES) out.accept(ITEMS.get(i));
					for (KitchenCatalog.Recipe r : KitchenCatalog.RECIPES) {
						if (!r.kind().equals("PREP")) out.accept(ITEMS.get(r.output().substring(r.output().indexOf(':') + 1)));
					}
				})
				.build());
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, ResourceKey.create(Registries.CREATIVE_MODE_TAB, OmniverseMod.id("garden")), FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.zmf_omniverse.garden"))
				.icon(() -> new ItemStack(ITEMS.get("lavender")))
				.displayItems((ctx, out) -> {
					for (String s : BotanyCatalog.TOOL_ITEMS) out.accept(ITEMS.get(s));
					for (String a : BotanyCatalog.APPLIANCES) out.accept(ITEMS.get(a));
					for (BotanyCatalog.Herb h : BotanyCatalog.HERBS) out.accept(ITEMS.get(h.id() + "_seeds"));
					for (BotanyCatalog.Herb h : BotanyCatalog.HERBS) out.accept(ITEMS.get(h.id()));
					for (BotanyCatalog.Herb h : BotanyCatalog.HERBS) out.accept(ITEMS.get("dried_" + h.id()));
					for (String b : BotanyCatalog.BLENDS) out.accept(ITEMS.get(b));
					for (String t : BotanyCatalog.TEAS) out.accept(ITEMS.get(t));
					for (String s : BotanyCatalog.SUPPLY_ITEMS) out.accept(ITEMS.get(s));
				})
				.build());
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, ResourceKey.create(Registries.CREATIVE_MODE_TAB, OmniverseMod.id("humans")), FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.zmf_omniverse.humans"))
				.icon(() -> new ItemStack(ITEMS.get("human_creation_crystal")))
				.displayItems((ctx, out) -> {
					for (String n : HUMAN_ITEMS) out.accept(ITEMS.get(n));
					out.accept(ITEMS.get("celestial_beacon"));
					out.accept(ITEMS.get("observatory_lens"));
				})
				.build());
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, ResourceKey.create(Registries.CREATIVE_MODE_TAB, OmniverseMod.id("vehicles")), FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.zmf_omniverse.vehicles"))
				.icon(() -> new ItemStack(ITEMS.get("taxi_keys")))
				.displayItems((ctx, out) -> {
					for (Item k : VEHICLE_KEYS.keySet()) out.accept(k);
				})
				.build());
	}

	public static Item byId(String id) {
		return BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
	}
}
