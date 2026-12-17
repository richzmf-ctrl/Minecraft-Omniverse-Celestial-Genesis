package com.zmftech.omniverse.client;

import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerPlayer;

/** Runs game logic for the local player on the integrated (singleplayer) server thread. */
final class Srv {
	private Srv() {
	}

	static boolean available() {
		return Minecraft.getInstance().getSingleplayerServer() != null && Minecraft.getInstance().player != null;
	}

	static void run(Consumer<ServerPlayer> action) {
		Minecraft mc = Minecraft.getInstance();
		IntegratedServer s = mc.getSingleplayerServer();
		if (s == null || mc.player == null) {
			ClientMsg.chat("[Omniverse] This feature works in singleplayer worlds in v0.1.2.");
			return;
		}
		UUID id = mc.player.getUUID();
		s.execute(() -> {
			ServerPlayer p = s.getPlayerList().getPlayer(id);
			if (p != null) action.accept(p);
		});
	}

	/** Runs on the server and hands the result back on the client thread. */
	static <T> void call(Function<ServerPlayer, T> action, Consumer<T> onClient) {
		Minecraft mc = Minecraft.getInstance();
		run(p -> {
			T r = action.apply(p);
			mc.execute(() -> onClient.accept(r));
		});
	}
}
