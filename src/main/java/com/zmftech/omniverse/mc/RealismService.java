package com.zmftech.omniverse.mc;

import java.time.ZonedDateTime;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import com.zmftech.omniverse.core.data.OmniConfig;
import com.zmftech.omniverse.core.sky.Astronomy;

/**
 * 1:1 realism: real walking speed and (optionally) a real-time sky. In REAL_TIME_1_TO_1 mode on-foot
 * movement is scaled to a real human pace (walk 1.4 m/s, sprint about 1.8 m/s) instead of Minecraft's
 * 4.3 m/s. With realSkyTime the overworld clock follows the computer's local time and the real Moon phase.
 */
public final class RealismService {
	private static final net.minecraft.resources.Identifier WALK_ID = OmniverseMod.id("real_walking_speed");
	/** Minecraft walks at 4.317 m/s; a real adult walks at ~1.4 m/s. */
	public static final double REAL_WALK_FACTOR = 1.4 / 4.317;
	private static int ticks;

	private RealismService() {
	}

	public static void tick(MinecraftServer server) {
		if (++ticks % 20 != 0) return;
		OmniConfig c = Omniverse.config();
		boolean real = c.travelRealism == OmniConfig.TravelRealism.REAL_TIME_1_TO_1;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
			if (speed == null) continue;
			boolean driving = VehicleService.session(p.getUUID()) != null;
			if (real && !driving) speed.addOrUpdateTransientModifier(new AttributeModifier(WALK_ID, REAL_WALK_FACTOR - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			else speed.removeModifier(WALK_ID);
		}
		if (c.realSkyTime && ticks % 200 == 0) {
			// 26.4 moved world time into a clock manager; the vanilla /time command is the stable public route.
			long t = Astronomy.minecraftDayTime(ZonedDateTime.now()) % 24000L;
			server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set " + t);
		}
	}
}
