package com.zmftech.omniverse.mc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.math.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import com.zmftech.omniverse.core.vehicle.VehicleCatalog;

/**
 * Server side of vehicles. The DRIVER moves (client-side physics in VehicleClient, so it is smooth);
 * the server keeps a 3D model (an item display entity rendering the vehicle's block model, scaled to real
 * size) glued to the driver, carries passengers (other players who right-click the driver), and keeps
 * fall damage and flight checks out of the way while driving or flying.
 */
public final class VehicleService {
	public static final class Session {
		public final VehicleCatalog.Vehicle vehicle;
		public Display.ItemDisplay model;
		public final List<UUID> passengers = new ArrayList<>();

		Session(VehicleCatalog.Vehicle v) {
			this.vehicle = v;
		}
	}

	public static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

	private VehicleService() {
	}

	public static Session session(UUID driver) {
		return SESSIONS.get(driver);
	}

	public static void toggle(ServerPlayer p, VehicleCatalog.Vehicle v) {
		Session s = SESSIONS.get(p.getUUID());
		if (s != null) {
			exit(p);
			return;
		}
		for (Session other : SESSIONS.values()) if (other.passengers.remove(p.getUUID())) break;
		s = new Session(v);
		ServerLevel level = (ServerLevel) p.level();
		Display.ItemDisplay d = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
		d.setItemStack(new ItemStack(OmniContent.VEHICLE_MODELS.get(v.id())));
		d.setItemTransform(ItemDisplayContext.FIXED);
		float sc = v.modelScale();
		d.setTransformation(new Transformation(new Vector3f(0, 0.5f * sc, 0), new Quaternionf(), new Vector3f(sc, sc, sc), new Quaternionf()));
		d.setPosRotInterpolationDuration(2);
		d.setTransformationInterpolationDuration(2);
		d.setViewRange(v.kind() == VehicleCatalog.Kind.PLANE ? 8f : 3f);
		d.setPos(p.getX(), p.getY(), p.getZ());
		d.setYRot(p.getYRot());
		level.addFreshEntity(d);
		s.model = d;
		SESSIONS.put(p.getUUID(), s);
		p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 20 * 60 * 60 * 6, 0, false, false));
		AttributeInstance step = p.getAttribute(Attributes.STEP_HEIGHT);
		if (step != null) step.setBaseValue(1.1);
		if (v.kind() == VehicleCatalog.Kind.PLANE) {
			p.getAbilities().mayfly = true;
			p.onUpdateAbilities();
		}
		p.sendSystemMessage(Component.literal("[Vehicles] " + v.name() + " ready. " + (v.kind() == VehicleCatalog.Kind.CAR
				? "W/S accelerate/brake, A/D steer, Space handbrake. Friends: right-click you to ride along."
				: "W/S throttle, mouse to steer & pitch, Space air-brake. Open the Earth Atlas in the air to fly to another city.")
				+ " Use the keys again to get out."));
	}

	public static void exit(ServerPlayer p) {
		Session s = SESSIONS.remove(p.getUUID());
		if (s == null) return;
		if (s.model != null) s.model.discard();
		p.removeEffect(MobEffects.INVISIBILITY);
		AttributeInstance step = p.getAttribute(Attributes.STEP_HEIGHT);
		if (step != null) step.setBaseValue(0.6);
		if (s.vehicle.kind() == VehicleCatalog.Kind.PLANE && !p.isCreative() && !p.isSpectator()) {
			p.getAbilities().mayfly = false;
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		}
		p.resetFallDistance();
		p.sendSystemMessage(Component.literal("[Vehicles] You left the " + s.vehicle.name() + "."));
	}

	public static boolean board(ServerPlayer passenger, ServerPlayer driver) {
		Session s = SESSIONS.get(driver.getUUID());
		if (s == null || passenger == driver || SESSIONS.containsKey(passenger.getUUID())) return false;
		int seats = s.vehicle.kind() == VehicleCatalog.Kind.CAR ? 4 : 8;
		if (s.passengers.size() >= seats) {
			passenger.sendSystemMessage(Component.literal("[Vehicles] That " + s.vehicle.name() + " is full."));
			return true;
		}
		if (!s.passengers.contains(passenger.getUUID())) s.passengers.add(passenger.getUUID());
		passenger.sendSystemMessage(Component.literal("[Vehicles] You are riding with " + driver.getName().getString() + ". Sneak to get out."));
		driver.sendSystemMessage(Component.literal("[Vehicles] " + passenger.getName().getString() + " got in."));
		return true;
	}

	/** Extra arrival height so planes arrive in the air after a long-distance flight. */
	public static int arrivalAltitude(UUID driver) {
		Session s = SESSIONS.get(driver);
		return s != null && s.vehicle.kind() == VehicleCatalog.Kind.PLANE ? 160 : 0;
	}

	public static void tick(MinecraftServer server) {
		for (Map.Entry<UUID, Session> e : SESSIONS.entrySet()) {
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			Session s = e.getValue();
			if (p == null || !p.isAlive()) {
				if (s.model != null) s.model.discard();
				SESSIONS.remove(e.getKey());
				continue;
			}
			p.resetFallDistance();
			if (s.model == null || s.model.isRemoved() || s.model.level() != p.level()) {
				if (s.model != null) s.model.discard();
				SESSIONS.remove(e.getKey());
				toggle(p, s.vehicle);
				continue;
			}
			s.model.setPos(p.getX(), p.getY(), p.getZ());
			s.model.setYRot(p.getYRot());
			if (s.vehicle.kind() == VehicleCatalog.Kind.PLANE) {
				float sc = s.vehicle.modelScale();
				float pitch = p.onGround() ? 0 : (float) Math.toRadians(Math.max(-35, Math.min(35, p.getXRot())));
				s.model.setTransformation(new Transformation(new Vector3f(0, 0.5f * sc, 0), new Quaternionf().rotateX(pitch), new Vector3f(sc, sc, sc), new Quaternionf()));
			}
			double yaw = Math.toRadians(p.getYRot());
			int i = 0;
			for (UUID id : new ArrayList<>(s.passengers)) {
				ServerPlayer q = server.getPlayerList().getPlayer(id);
				if (q == null || q.isShiftKeyDown() || q.level() != p.level()) {
					s.passengers.remove(id);
					if (q != null) {
						q.sendSystemMessage(Component.literal("[Vehicles] You got out."));
						q.resetFallDistance();
					}
					continue;
				}
				double side = (i % 2 == 0 ? 1 : -1) * (s.vehicle.kind() == VehicleCatalog.Kind.CAR ? 0.9 : 1.2);
				double back = (i / 2) * (s.vehicle.kind() == VehicleCatalog.Kind.CAR ? -1.4 : -2.0) + (i == 0 ? 0 : 0);
				double ox = -Math.sin(yaw) * back + Math.cos(yaw) * side, oz = Math.cos(yaw) * back + Math.sin(yaw) * side;
				q.teleportTo(p.getX() + ox, p.getY() + (s.vehicle.kind() == VehicleCatalog.Kind.PLANE ? 0.6 : 0.0), p.getZ() + oz);
				q.resetFallDistance();
				i++;
			}
		}
	}
}
