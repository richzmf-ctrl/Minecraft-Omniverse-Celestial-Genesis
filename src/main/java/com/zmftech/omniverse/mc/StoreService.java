package com.zmftech.omniverse.mc;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

import com.zmftech.omniverse.core.data.OsmModel;
import com.zmftech.omniverse.core.geo.WebMercator;
import com.zmftech.omniverse.core.human.HumanBrain;
import com.zmftech.omniverse.core.store.StoreCatalog;
import com.zmftech.omniverse.core.store.StoreLedger;

/**
 * ZMF LivingStores V1. Real mapped shops come from OpenStreetMap points of interest near the player
 * (labelled "mapped"); players can also open clearly-labelled fictional stores anywhere.
 */
public final class StoreService {
	private StoreService() {
	}

	public static final int ENTER_RANGE = 64;
	private static StoreLedger ledger;

	/** What the client needs to list a store. */
	public record View(String id, String name, String type, boolean mapped, int distance, double lat, double lon) {
	}

	public static StoreLedger ledger() {
		return ledger;
	}

	public static void start(MinecraftServer server) {
		ledger = new StoreLedger(server.getWorldPath(LevelResource.ROOT).resolve("zmf_omniverse").resolve("economy.json"));
		HumanBrain.extraContext = h -> {
			String sid = h.traits.get("storeId");
			return sid == null || ledger == null ? "" : ledger.inventoryForAi(sid, System.currentTimeMillis());
		};
	}

	public static void stop(MinecraftServer server) {
		if (ledger != null) ledger.save();
	}

	static int distance(ServerPlayer p, double lat, double lon) {
		EarthChunkGenerator g = TravelService.generator(p.level().getServer());
		if (g == null) return Integer.MAX_VALUE;
		double[] b = g.projection().toBlock(lat, lon);
		return (int) Math.round(Math.hypot(b[0] - p.getX(), b[1] - p.getZ()));
	}

	/** Mapped stores in the 3x3 z14 tiles around the player (about 7 km) plus fictional ones, nearest first. */
	public static CompletableFuture<List<View>> nearby(ServerPlayer p) {
		double[] ll = HumanService.geo((ServerLevel) p.level(), p.getX(), p.getZ());
		int z = com.zmftech.omniverse.core.data.VectorTileSource.Z, tx = WebMercator.tileX(ll[1], z), ty = WebMercator.tileY(ll[0], z);
		List<CompletableFuture<OsmModel.Tile>> fs = new ArrayList<>();
		for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) fs.add(Omniverse.vectors().tile(tx + dx, ty + dy).exceptionally(e -> null));
		return CompletableFuture.allOf(fs.toArray(new CompletableFuture[0])).thenApply(v -> {
			List<View> out = new ArrayList<>();
			for (CompletableFuture<OsmModel.Tile> f : fs) {
				OsmModel.Tile t = f.join();
				if (t == null) continue;
				for (OsmModel.Poi poi : t.pois) {
					StoreCatalog.Type type = StoreCatalog.typeFor(poi.cls(), poi.subclass());
					if (type == null) continue;
					String id = String.format(Locale.ROOT, "osm:%.5f,%.5f", poi.lat(), poi.lon());
					String name = poi.name().isBlank() ? type.label : poi.name();
					ledger.register(new StoreLedger.Store(id, name, type, true, poi.lat(), poi.lon()));
					out.add(new View(id, name, type.label, true, distance(p, poi.lat(), poi.lon()), poi.lat(), poi.lon()));
				}
			}
			for (StoreLedger.Store s : ledger.stores()) if (!s.mapped()) {
				int d = distance(p, s.lat(), s.lon());
				if (d < 20000) out.add(new View(s.id(), s.name(), s.type().label, false, d, s.lat(), s.lon()));
			}
			out.sort((a, b) -> Integer.compare(a.distance(), b.distance()));
			return out.size() > 40 ? new ArrayList<>(out.subList(0, 40)) : out;
		});
	}

	public static StoreLedger.Store openFictional(ServerPlayer p, StoreCatalog.Type type, String name) {
		double[] ll = HumanService.geo((ServerLevel) p.level(), p.getX(), p.getZ());
		String id = "fic:" + UUID.randomUUID();
		StoreLedger.Store s = ledger.register(new StoreLedger.Store(id, (name == null || name.isBlank() ? type.label : name) + " (fictional)", type, false, ll[0], ll[1]));
		ledger.save();
		p.sendSystemMessage(Component.literal("[Stores] Opened " + s.name() + " here. It is a fictional business, not a real one."));
		return s;
	}

	/** Enter a store: must be within range; spawns its employee next to the player. Returns an error or null. */
	public static String enter(ServerPlayer p, String storeId) {
		StoreLedger.Store s = ledger.store(storeId);
		if (s == null) return "Unknown store.";
		int d = distance(p, s.lat(), s.lon());
		if (d > ENTER_RANGE) return "You are " + d + " blocks away. Walk or travel to " + s.name() + " first (within " + ENTER_RANGE + " blocks).";
		double yaw = Math.toRadians(p.getYRot());
		HumanService.employee((ServerLevel) p.level(), s, p.getX() - Math.sin(yaw) * 2.5, p.getZ() + Math.cos(yaw) * 2.5);
		return null;
	}

	public static Map<String, Integer> stock(String storeId) {
		return ledger.stock(storeId, System.currentTimeMillis());
	}

	public static String buy(ServerPlayer p, String storeId, String item, int qty) {
		StoreLedger.Store s = ledger.store(storeId);
		if (s == null) return "Unknown store.";
		if (distance(p, s.lat(), s.lon()) > ENTER_RANGE) return "You must be at the store to buy.";
		Item it = OmniContent.byId(item);
		if (it == null || it == net.minecraft.world.item.Items.AIR) return "That item does not exist in this game version.";
		StoreLedger.Result r = ledger.buy(p.getUUID().toString(), storeId, item, qty, System.currentTimeMillis());
		if (r != StoreLedger.Result.OK) return switch (r) {
			case OUT_OF_STOCK -> "Out of stock.";
			case INSUFFICIENT_FUNDS -> "Not enough virtual money (" + StoreCatalog.money(ledger.balance(p.getUUID().toString())) + ").";
			case NOT_SOLD_HERE -> "Not sold here.";
			default -> "Invalid quantity.";
		};
		KitchenService.give(p, new ItemStack(it, qty));
		ledger.save();
		return "Bought " + qty + " x " + StoreLedger.line(s, item).name() + ". Balance " + StoreCatalog.money(ledger.balance(p.getUUID().toString())) + ".";
	}
}
