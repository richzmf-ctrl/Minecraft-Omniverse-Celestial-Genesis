package com.zmftech.omniverse.mc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.zmftech.omniverse.core.food.KitchenCatalog;

/** Server-side cooking: checks the player's inventory, consumes ingredients (returning buckets/bottles), gives the dish. */
public final class KitchenService {
	private KitchenService() {
	}

	public static List<KitchenCatalog.Recipe> recipesFor(String appliance) {
		List<KitchenCatalog.Recipe> out = new ArrayList<>();
		for (KitchenCatalog.Recipe r : KitchenCatalog.RECIPES) if (r.appliance().equals(appliance)) out.add(r);
		for (KitchenCatalog.Recipe r : com.zmftech.omniverse.core.garden.BotanyCatalog.RECIPES) if (r.appliance().equals(appliance)) out.add(r);
		return out;
	}

	public static int count(Player p, Item item) {
		Inventory inv = p.getInventory();
		int n = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (!s.isEmpty() && s.is(item)) n += s.getCount();
		}
		return n;
	}

	/** Missing ingredients as readable text, or "" when the recipe can be cooked now. */
	public static String missing(Player p, KitchenCatalog.Recipe r) {
		StringBuilder b = new StringBuilder();
		for (KitchenCatalog.Ing g : r.ingredients()) {
			Item it = OmniContent.byId(g.id());
			int have = count(p, it);
			if (have < g.count()) {
				if (b.length() > 0) b.append(", ");
				b.append(g.count() - have).append("x ").append(it.getName(new ItemStack(it)).getString());
			}
		}
		return b.toString();
	}

	private static void take(Player p, Item item, int n) {
		Inventory inv = p.getInventory();
		for (int i = 0; i < inv.getContainerSize() && n > 0; i++) {
			ItemStack s = inv.getItem(i);
			if (s.isEmpty() || !s.is(item)) continue;
			int t = Math.min(n, s.getCount());
			inv.removeItem(i, t);
			n -= t;
		}
	}

	public static void give(Player p, ItemStack stack) {
		if (!p.getInventory().add(stack) && !stack.isEmpty()) {
			p.level().addFreshEntity(new ItemEntity(p.level(), p.getX(), p.getY() + 0.5, p.getZ(), stack));
		}
	}

	private static final Map<Item, Item> CONTAINER_REMAINDERS = Map.of(Items.MILK_BUCKET, Items.BUCKET, Items.WATER_BUCKET, Items.BUCKET, Items.HONEY_BOTTLE, Items.GLASS_BOTTLE);

	public static boolean cook(ServerPlayer p, KitchenCatalog.Recipe r) {
		String miss = missing(p, r);
		if (!miss.isEmpty()) {
			p.sendSystemMessage(Component.literal("[Kitchen] " + r.name() + " needs: " + miss));
			return false;
		}
		for (KitchenCatalog.Ing g : r.ingredients()) {
			Item it = OmniContent.byId(g.id());
			take(p, it, g.count());
			Item rem = CONTAINER_REMAINDERS.get(it);
			if (rem != null) give(p, new ItemStack(rem, g.count()));
		}
		give(p, new ItemStack(OmniContent.byId(r.output()), r.count()));
		p.sendSystemMessage(Component.literal("[Kitchen] Made " + r.count() + "x " + r.name() + (r.country().isEmpty() ? "" : " (" + r.country() + ")")));
		return true;
	}

	/** Sneak + right-click: cook the first recipe of this appliance that the player can make right now. */
	public static void quickCook(ServerPlayer p, String appliance) {
		for (KitchenCatalog.Recipe r : recipesFor(appliance)) {
			if (missing(p, r).isEmpty()) {
				cook(p, r);
				return;
			}
		}
		p.sendSystemMessage(Component.literal("[Kitchen] Nothing on the " + appliance.replace('_', ' ') + " menu can be made with your ingredients. Right-click (without sneaking) to see the recipes."));
	}

	public static KitchenCatalog.Recipe byOutput(String output) {
		for (KitchenCatalog.Recipe r : KitchenCatalog.RECIPES) if (r.output().equals(output)) return r;
		for (KitchenCatalog.Recipe r : com.zmftech.omniverse.core.garden.BotanyCatalog.RECIPES) if (r.output().equals(output)) return r;
		return null;
	}
}
