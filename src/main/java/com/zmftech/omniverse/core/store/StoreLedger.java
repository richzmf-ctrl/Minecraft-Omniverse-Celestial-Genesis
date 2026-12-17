package com.zmftech.omniverse.core.store;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.zmftech.omniverse.core.util.Json;
import com.zmftech.omniverse.core.util.JsonFile;

/**
 * Virtual money and store stock. world/zmf_omniverse/economy.json. No real money ever.
 * A purchase is atomic: either funds and stock are both sufficient and both change, or nothing changes.
 */
public final class StoreLedger {
	public static final long STARTING_CENTS = 50_000; // $500 of virtual money for a new player
	public static final long RESTOCK_MILLIS = 24L * 3600 * 1000;

	public enum Result { OK, NOT_SOLD_HERE, OUT_OF_STOCK, INSUFFICIENT_FUNDS, BAD_QUANTITY }

	public record Store(String id, String name, StoreCatalog.Type type, boolean mapped, double lat, double lon) {
	}

	private final Path file;
	private final Map<String, Long> wallets = new ConcurrentHashMap<>();
	private final Map<String, Map<String, Integer>> stock = new ConcurrentHashMap<>();
	private final Map<String, Long> restocked = new ConcurrentHashMap<>();
	private final Map<String, Store> stores = new ConcurrentHashMap<>();
	private final List<String> receipts = new ArrayList<>();

	public StoreLedger(Path file) {
		this.file = file;
		Map<String, Object> m = file == null ? null : Json.obj(JsonFile.read(file));
		if (m == null) return;
		Map<String, Object> w = Json.obj(m.get("wallets"));
		if (w != null) w.forEach((k, v) -> wallets.put(k, (long) Json.num(v, 0)));
		Map<String, Object> s = Json.obj(m.get("stock"));
		if (s != null) s.forEach((k, v) -> {
			Map<String, Integer> lines = new ConcurrentHashMap<>();
			Map<String, Object> o = Json.obj(v);
			if (o != null) o.forEach((i, q) -> lines.put(i, (int) Json.num(q, 0)));
			stock.put(k, lines);
		});
		Map<String, Object> r = Json.obj(m.get("restocked"));
		if (r != null) r.forEach((k, v) -> restocked.put(k, (long) Json.num(v, 0)));
		List<Object> st = Json.arr(m.get("stores"));
		if (st != null) for (Object o : st) {
			Map<String, Object> e = Json.obj(o);
			try {
				Store x = new Store(Json.str(e.get("id"), ""), Json.str(e.get("name"), ""), StoreCatalog.Type.valueOf(Json.str(e.get("type"), "GENERAL")),
						Json.bool(e.get("mapped"), false), Json.num(e.get("lat"), 0), Json.num(e.get("lon"), 0));
				stores.put(x.id(), x);
			} catch (IllegalArgumentException ignored) {
			}
		}
		List<Object> rc = Json.arr(m.get("receipts"));
		if (rc != null) for (Object o : rc) receipts.add(String.valueOf(o));
	}

	public synchronized long balance(String player) {
		return wallets.computeIfAbsent(player, k -> STARTING_CENTS);
	}

	public synchronized void credit(String player, long cents) {
		wallets.put(player, balance(player) + cents);
	}

	public Store register(Store s) {
		return stores.computeIfAbsent(s.id(), k -> s);
	}

	public Store store(String id) {
		return stores.get(id);
	}

	public List<Store> stores() {
		return new ArrayList<>(stores.values());
	}

	/** Current stock of a store, restocking to the catalog quantity once a real day has passed. */
	public synchronized Map<String, Integer> stock(String storeId, long now) {
		Store s = stores.get(storeId);
		if (s == null) return Map.of();
		Map<String, Integer> lines = stock.computeIfAbsent(storeId, k -> new ConcurrentHashMap<>());
		long last = restocked.getOrDefault(storeId, 0L);
		if (lines.isEmpty() || now - last >= RESTOCK_MILLIS) {
			for (StoreCatalog.Line l : StoreCatalog.assortment(s.type())) lines.put(l.item(), Math.max(lines.getOrDefault(l.item(), 0), l.stock()));
			restocked.put(storeId, now);
		}
		return lines;
	}

	public static StoreCatalog.Line line(Store s, String item) {
		for (StoreCatalog.Line l : StoreCatalog.assortment(s.type())) if (l.item().equals(item)) return l;
		return null;
	}

	/** Attempts a purchase. Does not hand out the item: the caller gives the item only on OK. */
	public synchronized Result buy(String player, String storeId, String item, int qty, long now) {
		if (qty <= 0 || qty > 64) return Result.BAD_QUANTITY;
		Store s = stores.get(storeId);
		StoreCatalog.Line l = s == null ? null : line(s, item);
		if (l == null) return Result.NOT_SOLD_HERE;
		Map<String, Integer> lines = stock(storeId, now);
		int have = lines.getOrDefault(item, 0);
		if (have < qty) return Result.OUT_OF_STOCK;
		long cost = (long) l.priceCents() * qty;
		if (balance(player) < cost) return Result.INSUFFICIENT_FUNDS;
		wallets.put(player, balance(player) - cost);
		lines.put(item, have - qty);
		receipts.add(now + " " + player + " bought " + qty + " x " + item + " at " + s.name() + " for " + StoreCatalog.money(cost));
		while (receipts.size() > 200) receipts.remove(0);
		return Result.OK;
	}

	public synchronized List<String> receipts(String player, int max) {
		List<String> out = new ArrayList<>();
		for (int i = receipts.size() - 1; i >= 0 && out.size() < max; i--) if (receipts.get(i).contains(" " + player + " ")) out.add(receipts.get(i));
		return out;
	}

	/** Inventory text given to an AI employee. Built only from real stock so the AI cannot invent items. */
	public String inventoryForAi(String storeId, long now) {
		Store s = stores.get(storeId);
		if (s == null) return "";
		StringBuilder b = new StringBuilder("You work at " + s.name() + " (" + s.type().label + (s.mapped() ? ", a real mapped business location; you are a fictional employee" : ", a fictional store") + "). ");
		b.append("The ONLY items in stock right now are: ");
		int n = 0;
		for (Map.Entry<String, Integer> e : stock(storeId, now).entrySet()) {
			if (e.getValue() <= 0) continue;
			StoreCatalog.Line l = line(s, e.getKey());
			if (l == null) continue;
			if (n++ > 0) b.append("; ");
			b.append(l.name()).append(' ').append(StoreCatalog.money(l.priceCents())).append(" (").append(e.getValue()).append(" left)");
		}
		b.append(". If asked for anything else, say it is not in stock. Customers buy with the store screen; prices are virtual money.");
		return b.toString();
	}

	public synchronized void save() {
		if (file == null) return;
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("version", 1);
		m.put("wallets", new LinkedHashMap<String, Object>(wallets));
		Map<String, Object> s = new LinkedHashMap<>();
		stock.forEach((k, v) -> s.put(k, new LinkedHashMap<String, Object>(v)));
		m.put("stock", s);
		m.put("restocked", new LinkedHashMap<String, Object>(restocked));
		List<Object> st = new ArrayList<>();
		for (Store x : stores.values()) {
			Map<String, Object> e = new LinkedHashMap<>();
			e.put("id", x.id());
			e.put("name", x.name());
			e.put("type", x.type().name());
			e.put("mapped", x.mapped());
			e.put("lat", x.lat());
			e.put("lon", x.lon());
			st.add(e);
		}
		m.put("stores", st);
		m.put("receipts", new ArrayList<Object>(receipts));
		JsonFile.write(file, m);
	}
}
