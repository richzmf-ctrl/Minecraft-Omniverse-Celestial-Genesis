package com.zmftech.omniverse.mc;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.math.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * The 3D Celestial: an original six-eyed armoured cosmic architect, built as a 32-part model with emissive
 * eyes and energy seams, shown in the world through an item display entity scaled to ~210 blocks tall.
 */
public final class CelestialService {
	public static final float SCALE = 70f; // model is 48 units (3 blocks) tall -> 210 blocks
	private static final Map<UUID, Display.ItemDisplay> SUMMONED = new ConcurrentHashMap<>();

	private CelestialService() {
	}

	public static void toggle(ServerPlayer p) {
		Display.ItemDisplay old = SUMMONED.remove(p.getUUID());
		if (old != null && !old.isRemoved()) {
			old.discard();
			p.sendSystemMessage(Component.literal("[Celestial] The Celestial returns to the void."));
			return;
		}
		ServerLevel level = (ServerLevel) p.level();
		double yaw = Math.toRadians(p.getYRot());
		double dist = 140;
		double x = p.getX() - Math.sin(yaw) * dist, z = p.getZ() + Math.cos(yaw) * dist;
		Display.ItemDisplay d = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
		d.setItemStack(new ItemStack(OmniContent.ITEMS.get("celestial_model")));
		d.setItemTransform(ItemDisplayContext.FIXED);
		d.setTransformation(new Transformation(new Vector3f(0, 1.5f * SCALE, 0), new Quaternionf(), new Vector3f(SCALE, SCALE, SCALE), new Quaternionf()));
		d.setViewRange(12f);
		d.setPos(x, p.getY() - 2, z);
		d.setYRot(p.getYRot() + 180f);
		level.addFreshEntity(d);
		SUMMONED.put(p.getUUID(), d);
		p.sendSystemMessage(Component.literal("[Celestial] A Celestial rises 140 blocks ahead of you (about 210 blocks tall). Use the Beacon again to dismiss it."));
	}
}
