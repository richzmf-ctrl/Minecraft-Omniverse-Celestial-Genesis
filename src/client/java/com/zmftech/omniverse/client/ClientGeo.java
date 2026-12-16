package com.zmftech.omniverse.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;

import com.zmftech.omniverse.mc.EarthChunkGenerator;
import com.zmftech.omniverse.mc.TravelService;

/** Client-side helpers. v0.1 GUIs talk to the integrated (singleplayer) server directly. */
public final class ClientGeo {
	private ClientGeo() {
	}

	public static EarthChunkGenerator generator() {
		IntegratedServer s = Minecraft.getInstance().getSingleplayerServer();
		return s == null ? null : TravelService.generator(s);
	}

	/** {lat, lon} of the local player, or null. */
	public static double[] playerGeo() {
		Minecraft mc = Minecraft.getInstance();
		EarthChunkGenerator g = generator();
		if (g == null || mc.player == null) return null;
		double[] ll = g.projection().toGeo(mc.player.getX(), mc.player.getZ());
		return Double.isNaN(ll[0]) ? null : ll;
	}

	public static void travel(double lat, double lon, String label) {
		Minecraft mc = Minecraft.getInstance();
		IntegratedServer s = mc.getSingleplayerServer();
		if (s == null || mc.player == null) return;
		java.util.UUID id = mc.player.getUUID();
		s.execute(() -> TravelService.travel(s, id, lat, lon, label));
	}
}
