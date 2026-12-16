package com.zmftech.omniverse.mc;

import java.util.Locale;
import java.util.UUID;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

import com.zmftech.omniverse.core.data.OmniConfig;
import com.zmftech.omniverse.core.geo.GeoAddress;
import com.zmftech.omniverse.core.plan.ChunkPlan;
import com.zmftech.omniverse.core.plan.ChunkPlanner;

/**
 * Geographic fast travel. Only the DESTINATION is prepared: its source data is loaded and the
 * arrival column is planned before the player is moved, so the arrival height is real and safe.
 * Nothing between the start and the destination is generated or downloaded. The old area is
 * released by vanilla chunk unloading once the player has left.
 */
public final class TravelService {
	private TravelService() {
	}

	public static EarthChunkGenerator generator(MinecraftServer server) {
		ServerLevel level = server.overworld();
		return level.getChunkSource().getGenerator() instanceof EarthChunkGenerator g ? g : null;
	}

	public static void travel(MinecraftServer server, UUID playerId, double lat, double lon, String label) {
		EarthChunkGenerator gen = generator(server);
		ServerPlayer player0 = server.getPlayerList().getPlayer(playerId);
		if (player0 == null) return;
		if (gen == null) {
			player0.sendSystemMessage(Component.literal("[Omniverse] This world is not an Omniverse Earth world."));
			return;
		}
		double[] b = gen.projection().toBlock(lat, lon);
		int bx = (int) Math.floor(b[0]), bz = (int) Math.floor(b[1]);
		int cx = bx >> 4, cz = bz >> 4;
		ChunkPlanner planner = gen.planner();
		boolean offline = Omniverse.config().dataMode == OmniConfig.DataMode.OFFLINE;
		player0.sendSystemMessage(Component.literal(String.format(Locale.ROOT,
				"[Omniverse] Preparing %s (%.5f, %.5f)%s...", label, lat, lon, offline ? " from local cache" : "")));
		// Warm the 3x3 chunks around the arrival point (only the destination, never the route).
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (dx != 0 || dz != 0) planner.plan(cx + dx, cz + dz);
		planner.plan(cx, cz).whenComplete((plan, err) -> server.execute(() -> arrive(server, gen, playerId, plan, err, bx, bz, lat, lon, label)));
	}

	private static void arrive(MinecraftServer server, EarthChunkGenerator gen, UUID playerId, ChunkPlan plan, Throwable err, int bx, int bz, double lat, double lon, String label) {
		ServerPlayer p = server.getPlayerList().getPlayer(playerId);
		if (p == null) return;
		if (plan == null) {
			p.sendSystemMessage(Component.literal("[Omniverse] Could not prepare destination: " + err));
			return;
		}
		int y = plan.safeStandY(bx & 15, bz & 15) + VehicleService.arrivalAltitude(playerId);
		ServerLevel level = server.overworld();
		p.teleport(new TeleportTransition(level, new Vec3(bx + 0.5, y + 0.05, bz + 0.5), Vec3.ZERO, p.getYRot(), p.getXRot(), TeleportTransition.DO_NOTHING));
		if (VehicleService.session(playerId) == null) p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0));
		p.sendSystemMessage(Component.literal(String.format(Locale.ROOT, "[Omniverse] Arrived: %s  |  %.5f, %.5f  |  Y %d%s",
				label, lat, lon, y, plan.approximate ? "  |  APPROXIMATE terrain (no data)" : "")));
		p.sendSystemMessage(Component.literal("[Omniverse] Address " + GeoAddress.of(lat, lon)));
	}
}
