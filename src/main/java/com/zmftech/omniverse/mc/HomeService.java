package com.zmftech.omniverse.mc;

import java.util.Locale;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

import com.zmftech.omniverse.core.home.HomeRegistry;
import com.zmftech.omniverse.core.human.HumanRecord;

/** Personal homes: claim a residence with the Earth Property Deed, name rooms, keep a household. */
public final class HomeService {
	private HomeService() {
	}

	private static HomeRegistry registry;

	public static HomeRegistry registry() {
		return registry;
	}

	public static void start(MinecraftServer server) {
		registry = new HomeRegistry(server.getWorldPath(LevelResource.ROOT).resolve("zmf_omniverse").resolve("homes.json"));
	}

	public static void stop(MinecraftServer server) {
		if (registry != null) registry.save();
	}

	public static void claim(ServerPlayer p) {
		double[] ll = HumanService.geo((net.minecraft.server.level.ServerLevel) p.level(), p.getX(), p.getZ());
		String addr = String.format(Locale.ROOT, "%.5f, %.5f", ll[0], ll[1]);
		HomeRegistry.Home h = registry.claim(p.getUUID().toString(), p.level().dimension().identifier().toString(), p.getBlockX(), p.getBlockY(), p.getBlockZ(), ll[0], ll[1], addr, System.currentTimeMillis());
		registry.save();
		p.sendSystemMessage(Component.literal("[Home] This is now your home at " + addr + " (block " + h.x + " " + h.y + " " + h.z + "). Your changes here are saved with the world."));
	}

	public static void goHome(ServerPlayer p) {
		HomeRegistry.Home h = registry.get(p.getUUID().toString());
		if (h == null) {
			p.sendSystemMessage(Component.literal("[Home] You have no home yet. Use the Earth Property Deed where you want to live."));
			return;
		}
		p.teleportTo(h.x + 0.5, h.y + 0.1, h.z + 0.5);
	}

	public static void nameRoom(ServerPlayer p, String room) {
		HomeRegistry.Home h = registry.get(p.getUUID().toString());
		if (h == null) {
			p.sendSystemMessage(Component.literal("[Home] Claim a home first."));
			return;
		}
		h.rooms.add(room + " @ " + p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ());
		registry.save();
		p.sendSystemMessage(Component.literal("[Home] Saved room: " + room));
	}

	public static void addToHousehold(ServerPlayer p, HumanRecord human) {
		HomeRegistry.Home h = registry.get(p.getUUID().toString());
		if (h == null) return;
		if (!h.household.contains(human.id.toString())) h.household.add(human.id.toString());
		human.traits.put("homeAddress", h.address);
		registry.save();
	}

	/** Invites the nearest AI human within 8 blocks to the household. */
	public static void inviteNearest(ServerPlayer p) {
		var friends = HumanService.nearbyFriends(p, 8);
		HumanRecord best = null;
		for (java.util.UUID id : HumanService.activeIds()) {
			HumanRecord r = HumanService.store().get(id);
			var e = r == null ? null : ((net.minecraft.server.level.ServerLevel) p.level()).getEntity(id);
			if (e != null && e.distanceToSqr(p) < 64) {
				best = r;
				break;
			}
		}
		if (best == null && !friends.isEmpty()) best = friends.get(0);
		if (best == null) {
			p.sendSystemMessage(Component.literal("[Home] Stand next to an AI human to invite them."));
			return;
		}
		if (registry.get(p.getUUID().toString()) == null) {
			p.sendSystemMessage(Component.literal("[Home] Claim a home first."));
			return;
		}
		best.homeX = p.getX();
		best.homeZ = p.getZ();
		best.homeY = p.getY();
		best.remember("Moved into " + p.getName().getString() + "'s home");
		addToHousehold(p, best);
		HumanService.store().save();
		p.sendSystemMessage(Component.literal("[Home] " + best.name() + " is now part of your household."));
	}
}
