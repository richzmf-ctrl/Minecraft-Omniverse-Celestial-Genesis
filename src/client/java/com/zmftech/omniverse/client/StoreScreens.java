package com.zmftech.omniverse.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import com.zmftech.omniverse.core.store.StoreCatalog;
import com.zmftech.omniverse.core.store.StoreLedger;
import com.zmftech.omniverse.mc.StoreService;
import com.zmftech.omniverse.mc.TravelService;

/** LivingStores V1 menus: Virtual Wallet / Seed Catalog -> store directory -> store shelves. */
final class StoreScreens {
	private StoreScreens() {
	}

	static final class Directory extends OmniScreen {
		private List<StoreService.View> stores = new ArrayList<>();
		private long balance = -1;
		private int page;
		private StoreCatalog.Type newType = StoreCatalog.Type.GARDEN_CENTER;
		private List<String> receipts = List.of();

		Directory() {
			super("VIRTUAL WALLET  -  STORES NEAR YOU");
			status = "Looking up shops mapped in OpenStreetMap near you...";
			Srv.run(p -> {
				long bal = StoreService.ledger().balance(p.getUUID().toString());
				List<String> rc = StoreService.ledger().receipts(p.getUUID().toString(), 3);
				StoreService.nearby(p).thenAccept(l -> Minecraft.getInstance().execute(() -> {
					stores = l;
					balance = bal;
					receipts = rc;
					status = l.isEmpty() ? "No mapped stores found nearby. Open a fictional store here, or travel to a town." : "";
					refresh();
				}));
			});
		}

		@Override
		protected void init() {
			int y = 44;
			for (int i = page * 8; i < Math.min(stores.size(), page * 8 + 8); i++) {
				StoreService.View v = stores.get(i);
				boolean here = v.distance() <= StoreService.ENTER_RANGE;
				btn(here ? "Enter" : "Travel", this.width - 150, y, 60, () -> {
					if (here) Minecraft.getInstance().gui.setScreen(new Shelves(v));
					else {
						Srv.run(p -> TravelService.travel(p.level().getServer(), p.getUUID(), v.lat(), v.lon(), v.name()));
						onClose();
					}
				});
				y += 22;
			}
			if (page > 0) btn("< Prev", 10, this.height - 50, 60, () -> {
				page--;
				refresh();
			});
			if ((page + 1) * 8 < stores.size()) btn("Next >", 74, this.height - 50, 60, () -> {
				page++;
				refresh();
			});
			btn("Type: " + newType.label, this.width - 330, this.height - 50, 170, () -> {
				newType = next(newType);
				refresh();
			});
			btn("Open fictional store here", this.width - 156, this.height - 50, 150, () -> Srv.call(p -> {
				StoreLedger.Store s = StoreService.openFictional(p, newType, clip().length() > 2 && clip().length() < 40 ? clip() : null);
				return new StoreService.View(s.id(), s.name(), s.type().label, false, 0, s.lat(), s.lon());
			}, v -> Minecraft.getInstance().gui.setScreen(new Shelves(v))));
			closeButton();
		}

		@Override
		protected void body(GuiGraphicsExtractor g) {
			g.text(this.font, "Balance: " + (balance < 0 ? "..." : StoreCatalog.money(balance)) + "  (virtual money only - no real purchases)", 10, 24, 0xff90ff90);
			int y = 50;
			for (int i = page * 8; i < Math.min(stores.size(), page * 8 + 8); i++) {
				StoreService.View v = stores.get(i);
				line(g, (v.mapped() ? "\u00a7a[mapped] \u00a7r" : "\u00a7d[fictional] \u00a7r") + v.name() + " - " + v.type() + " - " + (v.distance() > 2000 ? v.distance() / 1000 + " km" : v.distance() + " m"), 10, y, 0xffe0e0e0);
				y += 22;
			}
			int ry = this.height - 76;
			for (String r : receipts) {
				line(g, "Receipt: " + r.substring(r.indexOf(' ') + 1), 10, ry, 0xff909090);
				ry -= 10;
			}
			g.text(this.font, "Mapped = real business location from OpenStreetMap (its staff and stock here are fictional).", 10, this.height - 62, 0xff808080);
		}
	}

	static final class Shelves extends OmniScreen {
		private final StoreService.View store;
		private List<StoreCatalog.Line> lines = new ArrayList<>();
		private Map<String, Integer> stock = Map.of();
		private long balance = -1;
		private int page;

		Shelves(StoreService.View v) {
			super(v.name().toUpperCase() + "  (" + v.type() + (v.mapped() ? ", mapped location" : ", fictional") + ")");
			this.store = v;
			load(true);
		}

		void load(boolean enter) {
			Srv.call(p -> {
				String err = enter ? StoreService.enter(p, store.id()) : null;
				StoreLedger.Store s = StoreService.ledger().store(store.id());
				return new Object[] {err, s == null ? List.of() : StoreCatalog.assortment(s.type()), StoreService.stock(store.id()), StoreService.ledger().balance(p.getUUID().toString())};
			}, r -> {
				if (r[0] != null) status = (String) r[0];
				else if (enter) status = "An employee is here - talk to them in chat (or hold V) to ask about items.";
				@SuppressWarnings("unchecked")
				List<StoreCatalog.Line> l = (List<StoreCatalog.Line>) r[1];
				lines = l;
				@SuppressWarnings("unchecked")
				Map<String, Integer> st = (Map<String, Integer>) r[2];
				stock = st;
				balance = (Long) r[3];
				refresh();
			});
		}

		@Override
		protected void init() {
			int per = Math.max(4, (this.height - 110) / 22), y = 40;
			for (int i = page * per; i < Math.min(lines.size(), page * per + per); i++) {
				StoreCatalog.Line l = lines.get(i);
				int have = stock.getOrDefault(l.item(), 0);
				for (int q : new int[] {1, 5}) {
					var b = btn("Buy " + q, this.width - (q == 1 ? 130 : 70), y - 4, 56, () -> Srv.call(p -> StoreService.buy(p, store.id(), l.item(), q), msg -> {
						status = msg;
						load(false);
					}));
					b.active = have >= q;
				}
				y += 22;
			}
			if (page > 0) btn("< Prev", 10, this.height - 50, 60, () -> {
				page--;
				refresh();
			});
			if ((page + 1) * per < lines.size()) btn("Next >", 74, this.height - 50, 60, () -> {
				page++;
				refresh();
			});
			btn("Back", 140, this.height - 50, 60, () -> Minecraft.getInstance().gui.setScreen(new Directory()));
			closeButton();
		}

		@Override
		protected void body(GuiGraphicsExtractor g) {
			g.text(this.font, "Wallet: " + (balance < 0 ? "..." : StoreCatalog.money(balance)), 10, 24, 0xff90ff90);
			int per = Math.max(4, (this.height - 110) / 22), y = 40;
			for (int i = page * per; i < Math.min(lines.size(), page * per + per); i++) {
				StoreCatalog.Line l = lines.get(i);
				int have = stock.getOrDefault(l.item(), 0);
				g.text(this.font, l.name() + "  " + StoreCatalog.money(l.priceCents()) + "  " + (have > 0 ? "(" + have + " in stock)" : "\u00a7c(sold out - restocks daily)"), 10, y, 0xffe0e0e0);
				y += 22;
			}
		}
	}
}
