package com.zmftech.omniverse.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Local chat notices (client-side only). */
final class ClientMsg {
	private ClientMsg() {
	}

	static void chat(String s) {
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> {
			if (mc.player != null) mc.player.sendSystemMessage(Component.literal(s));
		});
	}
}
