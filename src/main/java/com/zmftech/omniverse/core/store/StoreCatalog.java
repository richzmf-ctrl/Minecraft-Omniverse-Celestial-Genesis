package com.zmftech.omniverse.core.store;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.zmftech.omniverse.core.food.KitchenCatalog;
import com.zmftech.omniverse.core.garden.BotanyCatalog;

/**
 * ZMF LivingStores V1 — store types, what each sells and at what (virtual) price.
 * Inventories are real game data: an AI employee is only ever told what this catalog + the ledger hold.
 */
public final class StoreCatalog {
	private StoreCatalog() {
	}

	public enum Type {
		GROCERY("Grocery Store"), GARDEN_CENTER("Garden Center"), NURSERY("Plant Nursery"), FLORIST("Florist"), BOOKSTORE("Bookstore"),
		GENERAL("General Store"), CRAFT("Craft Store"), HOME_IMPROVEMENT("Home Improvement Store"), WITCHCRAFT("Witchcraft Shop"),
		METAPHYSICAL("Metaphysical Shop"), FARMERS_MARKET("Farmers' Market");

		public final String label;

		Type(String label) {
			this.label = label;
		}
	}

	/** One line on a shelf: item id, display name, price in cents, starting/restock quantity. */
	public record Line(String item, String name, int priceCents, int stock) {
	}

	static final String NS = "zmf_omniverse:";

	/** Store type for a mapped OpenMapTiles POI (class/subclass), or null when it is not a store we simulate. */
	public static Type typeFor(String cls, String subclass) {
		String s = subclass == null ? "" : subclass, c = cls == null ? "" : cls;
		return switch (s) {
			case "supermarket", "convenience", "grocery", "greengrocer", "deli" -> Type.GROCERY;
			case "garden_centre" -> Type.GARDEN_CENTER;
			case "plant_nursery" -> Type.NURSERY;
			case "florist" -> Type.FLORIST;
			case "books" -> Type.BOOKSTORE;
			case "general", "variety_store", "department_store" -> Type.GENERAL;
			case "craft", "art", "fabric" -> Type.CRAFT;
			case "doityourself", "hardware", "trade" -> Type.HOME_IMPROVEMENT;
			case "esoteric", "religion" -> Type.METAPHYSICAL;
			case "marketplace", "farm" -> Type.FARMERS_MARKET;
			default -> switch (c) {
				case "grocery" -> Type.GROCERY;
				case "garden_centre", "garden" -> Type.GARDEN_CENTER;
				case "books" -> Type.BOOKSTORE;
				case "hardware" -> Type.HOME_IMPROVEMENT;
				default -> null;
			};
		};
	}

	static String pretty(String id) {
		String s = id.substring(id.indexOf(':') + 1).replace('_', ' ');
		StringBuilder b = new StringBuilder();
		for (String w : s.split(" ")) if (!w.isEmpty()) b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1)).append(' ');
		return b.toString().trim();
	}

	static void add(Map<String, Line> m, String item, int cents, int stock) {
		m.put(item, new Line(item, pretty(item), cents, stock));
	}

	/** The full assortment of a store type. Deterministic. */
	public static List<Line> assortment(Type t) {
		Map<String, Line> m = new LinkedHashMap<>();
		boolean seeds = t == Type.GARDEN_CENTER || t == Type.NURSERY || t == Type.FARMERS_MARKET || t == Type.GENERAL || t == Type.HOME_IMPROVEMENT;
		boolean witchy = t == Type.WITCHCRAFT || t == Type.METAPHYSICAL;
		if (seeds || witchy) for (BotanyCatalog.Herb h : BotanyCatalog.HERBS) add(m, NS + h.id() + "_seeds", h.seedPriceCents(), witchy ? 6 : 24);
		if (t == Type.GARDEN_CENTER || t == Type.NURSERY || t == Type.HOME_IMPROVEMENT || t == Type.FARMERS_MARKET) {
			for (KitchenCatalog.Crop c : KitchenCatalog.CROPS) if (BotanyCatalog.herb(c.id()) == null) add(m, NS + c.id() + "_seeds", 249, 16);
		}
		if (t == Type.GARDEN_CENTER || t == Type.NURSERY || t == Type.HOME_IMPROVEMENT) {
			for (String s : List.of("watering_can", "gardening_trowel", "herb_basket", "compost", "garden_fertilizer", "garden_soil", "gardening_journal"))
				add(m, NS + s, price(s), 12);
			add(m, "minecraft:flower_pot", 399, 20);
			add(m, "minecraft:composter", 2499, 4);
			add(m, "minecraft:oak_fence", 299, 64);
			add(m, "minecraft:glass", 499, 64);
		}
		if (t == Type.FLORIST || t == Type.NURSERY || t == Type.FARMERS_MARKET || witchy) {
			for (String f : List.of("rose", "lavender", "sunflower", "jasmine", "violet", "calendula", "chamomile")) add(m, NS + f, 199, 20);
		}
		if (t == Type.GROCERY || t == Type.FARMERS_MARKET) {
			for (String f : List.of("basil", "mint", "rosemary", "thyme", "parsley", "cilantro", "dill", "chives", "garlic", "lemongrass")) add(m, NS + f, 249, 20);
			for (String f : List.of("tomato", "onion", "lettuce", "lemon", "lime", "orange", "banana", "rice", "corn", "strawberry")) add(m, NS + f, 199, 30);
			add(m, "minecraft:bread", 299, 30);
			add(m, "minecraft:egg", 49, 48);
			add(m, "minecraft:milk_bucket", 399, 10);
			add(m, NS + "sea_salt", 199, 20);
			add(m, "minecraft:glass_bottle", 99, 40);
		}
		if (t == Type.GROCERY || t == Type.GENERAL) for (String d : List.of("dried_basil", "dried_oregano", "dried_rosemary", "dried_thyme", "dried_bay_laurel")) add(m, NS + d, 349, 15);
		if (t == Type.BOOKSTORE) {
			add(m, "minecraft:book", 1299, 20);
			add(m, "minecraft:writable_book", 999, 20);
			add(m, NS + "gardening_journal", price("gardening_journal"), 10);
			add(m, NS + "book_of_shadows", price("book_of_shadows"), 5);
			add(m, NS + "tarot_deck", price("tarot_deck"), 4);
			add(m, NS + "ritual_calendar", price("ritual_calendar"), 6);
		}
		if (t == Type.CRAFT || t == Type.GENERAL) {
			add(m, "minecraft:candle", 299, 40);
			add(m, "minecraft:string", 99, 64);
			add(m, NS + "mason_jar", price("mason_jar"), 30);
			add(m, NS + "cloth_pouch", price("cloth_pouch"), 30);
			add(m, "minecraft:paper", 49, 64);
		}
		if (t == Type.HOME_IMPROVEMENT || t == Type.GENERAL) {
			for (String s : List.of("oak_planks", "bricks", "stone_bricks", "glass_pane", "lantern", "oak_door", "white_bed", "crafting_table", "barrel", "bookshelf"))
				add(m, "minecraft:" + s, s.equals("white_bed") ? 9999 : s.equals("bookshelf") ? 4999 : 499, 32);
		}
		if (witchy) {
			for (String s : BotanyCatalog.SUPPLY_ITEMS) if (price(s) > 0) add(m, NS + s, price(s), 6);
			add(m, "minecraft:candle", 299, 30);
			add(m, "minecraft:amethyst_shard", 899, 10);
			add(m, NS + "ritual_calendar", price("ritual_calendar"), 4);
			for (String h : List.of("lavender", "rosemary", "sage", "bay_laurel", "calendula", "rose", "yarrow")) add(m, NS + "dried_" + h, 349, 12);
		}
		return new ArrayList<>(m.values());
	}

	public static int price(String id) {
		for (BotanyCatalog.Priced p : BotanyCatalog.PRICED) if (p.id().equals(id)) return p.priceCents();
		return 0;
	}

	public static String money(long cents) {
		return String.format(Locale.ROOT, "$%d.%02d", cents / 100, Math.abs(cents % 100));
	}
}
