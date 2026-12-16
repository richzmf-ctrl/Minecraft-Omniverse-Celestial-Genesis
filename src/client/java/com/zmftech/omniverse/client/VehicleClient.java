package com.zmftech.omniverse.client;

import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;

import com.zmftech.omniverse.core.geo.VerticalScale;
import com.zmftech.omniverse.core.vehicle.VehicleCatalog;

/**
 * Client-side vehicle physics (smooth, no network packets needed): the local player IS the vehicle body.
 * Cars: throttle/brake/steer with road vs off-road grip. Planes: throttle, take-off speed, mouse pitch/yaw.
 * Speeds are real-world: 1 block per tick = 72 km/h.
 */
public final class VehicleClient {
	public static VehicleCatalog.Vehicle active;
	static double speed;     // blocks per tick
	static double throttle;  // planes 0..1
	static float heading;
	static boolean airborne;

	private VehicleClient() {
	}

	public static void toggle(VehicleCatalog.Vehicle v) {
		LocalPlayer p = Minecraft.getInstance().player;
		if (active != null) {
			active = null;
			speed = 0;
			throttle = 0;
			airborne = false;
			if (p != null) p.setNoGravity(false);
			return;
		}
		active = v;
		speed = 0;
		throttle = 0;
		heading = p == null ? 0 : p.getYRot();
	}

	static double maxSpeed() {
		return switch (active.id()) {
			case "sports_car" -> 2.4;   // 173 km/h
			case "suv" -> 1.7;
			case "airliner" -> 4.4;     // 317 km/h low-altitude cap (chunks must keep up)
			case "private_jet" -> 4.8;
			default -> 1.8;             // 130 km/h
		};
	}

	static boolean onRoad(LocalPlayer p) {
		Block b = p.level().getBlockState(p.blockPosition().below()).getBlock();
		return b == Blocks.CONCRETE.pick(DyeColor.GRAY) || b == Blocks.CONCRETE.pick(DyeColor.BLACK) || b == Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY)
				|| b == Blocks.SMOOTH_STONE || b == Blocks.STONE_BRICKS || b == Blocks.DIRT_PATH || b == Blocks.POLISHED_ANDESITE;
	}

	public static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (active == null || p == null) return;
		boolean fwd = mc.options.keyUp.isDown(), back = mc.options.keyDown.isDown(), left = mc.options.keyLeft.isDown(), right = mc.options.keyRight.isDown(), brake = mc.options.keyJump.isDown();
		Vec3 v = p.getDeltaMovement();
		if (active.kind() == VehicleCatalog.Kind.CAR) {
			double max = maxSpeed() * (onRoad(p) ? 1.0 : 0.45);
			if (fwd) speed += 0.035;
			else if (back) speed -= speed > 0 ? 0.08 : 0.02;
			else speed *= 0.985;
			if (brake) speed *= 0.85;
			speed = Math.max(-0.4, Math.min(max, speed));
			if (Math.abs(speed) < 0.003 && !fwd && !back) speed = 0;
			double grip = Math.min(1, Math.abs(speed) / 0.4);
			float turn = (float) (4.0 * grip * Math.signum(speed));
			if (left) heading -= turn;
			if (right) heading += turn;
			double rad = Math.toRadians(heading);
			p.setYRot(heading);
			p.setYBodyRot(heading);
			p.setYHeadRot(heading);
			p.setDeltaMovement(-Math.sin(rad) * speed, v.y, Math.cos(rad) * speed);
		} else {
			if (fwd) throttle = Math.min(1, throttle + 0.01);
			if (back) throttle = Math.max(0, throttle - 0.015);
			double target = throttle * maxSpeed();
			speed += (target - speed) * 0.02;
			if (brake) speed *= 0.97;
			double takeoff = active.id().equals("airliner") ? 2.0 : 1.7;
			heading = p.getYRot();
			if (!airborne && speed > takeoff && p.getXRot() < -5) airborne = true;
			if (airborne && p.onGround() && speed < takeoff * 0.8) airborne = false;
			double yaw = Math.toRadians(heading);
			if (airborne) {
				p.setNoGravity(true);
				double pitch = Math.toRadians(Math.max(-35, Math.min(35, p.getXRot())));
				double lift = speed < takeoff ? -(takeoff - speed) * 0.3 : 0; // stall: sink
				p.setDeltaMovement(-Math.sin(yaw) * Math.cos(pitch) * speed, -Math.sin(pitch) * speed + lift, Math.cos(yaw) * Math.cos(pitch) * speed);
			} else {
				p.setNoGravity(false);
				if (left) p.setYRot(p.getYRot() - 2.5f);
				if (right) p.setYRot(p.getYRot() + 2.5f);
				p.setDeltaMovement(-Math.sin(yaw) * speed, v.y, Math.cos(yaw) * speed);
			}
		}
	}

	public static String hud(LocalPlayer p) {
		if (active == null) return null;
		double kmh = Math.abs(speed) * 20 * 3.6;
		if (active.kind() == VehicleCatalog.Kind.CAR) return String.format(Locale.ROOT, "%s  |  %.0f km/h  |  W/S drive  A/D steer  Space brake", active.name(), kmh);
		return String.format(Locale.ROOT, "%s  |  %.0f km/h  |  throttle %.0f%%  |  alt %.0f m  |  %s", active.name(), kmh, throttle * 100,
				VerticalScale.toElevation(p.getY()), airborne ? "AIRBORNE - Atlas = fly to city" : "pull up past take-off speed");
	}

	public static boolean flying() {
		return active != null && active.kind() == VehicleCatalog.Kind.PLANE && airborne;
	}
}
