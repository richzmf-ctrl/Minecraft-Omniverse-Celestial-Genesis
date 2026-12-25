package com.zmftech.realitycraft.show;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.google.gson.Gson;

import com.zmftech.realitycraft.RealityCraft;

/** Messages between the show and its screens. */
public final class ShowNet {
	public enum Action { OPEN, START, ENTER, LEAVE, NEXT, DECIDE, PLAY, THROW, RESULT, TALK, STIR, TWIST, PICK_COMP, END_SEASON, RENAME, JUMP }

	/** Why the server sends its state. */
	public enum Open { UPDATE, MAIN, TALK, REPLY, GAME, CLOSE }

	static final Gson GSON = new Gson();
	public static final int MAX_TEXT = 6000, MAX_STATE = 240_000;

	public record ActionPayload(int action, int a, int b, int c, String text) implements CustomPacketPayload {
		public static final Type<ActionPayload> TYPE = new Type<>(RealityCraft.id("show_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ActionPayload> CODEC = StreamCodec.ofMember((p, b) -> {
			b.writeVarInt(p.action);
			b.writeVarInt(p.a);
			b.writeVarInt(p.b);
			b.writeVarInt(p.c);
			b.writeUtf(p.text, MAX_TEXT);
		}, b -> new ActionPayload(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readUtf(MAX_TEXT)));

		public ActionPayload(Action act, int a, int b, int c, String text) {
			this(act.ordinal(), a, b, c, text);
		}

		@Override
		public Type<ActionPayload> type() {
			return TYPE;
		}
	}

	/** view is a {@link com.zmftech.realitycraft.core.show.View} as JSON; extra depends on what is opened. */
	public record StatePayload(int open, int id, String view, String extra) implements CustomPacketPayload {
		public static final Type<StatePayload> TYPE = new Type<>(RealityCraft.id("show_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, StatePayload> CODEC = StreamCodec.ofMember((p, b) -> {
			b.writeVarInt(p.open);
			b.writeVarInt(p.id);
			b.writeUtf(p.view, MAX_STATE);
			b.writeUtf(p.extra, MAX_TEXT);
		}, b -> new StatePayload(b.readVarInt(), b.readVarInt(), b.readUtf(MAX_STATE), b.readUtf(MAX_TEXT)));

		@Override
		public Type<StatePayload> type() {
			return TYPE;
		}
	}

	/** Settings for a new season, sent as JSON text. */
	public static final class Setup {
		public String title = "", name = "";
		public int size = 12, difficulty = 1;
		public boolean host, allStars, twists = true;
	}

	/** One competition that is played on a screen. */
	public static final class Game {
		public int comp, seconds;
		public long seed;
		public java.util.List<String> questions = new java.util.ArrayList<>();
		public java.util.List<java.util.List<String>> answers = new java.util.ArrayList<>();
	}

	private ShowNet() {
	}

	public static void register() {
	}

	static {
		PayloadTypeRegistry.serverboundPlay().register(ActionPayload.TYPE, ActionPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(StatePayload.TYPE, StatePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ActionPayload.TYPE, (m, c) -> ShowManager.get(c.server()).act(c.player(), m));
	}

	static void send(ServerPlayer p, Open open, int id, String view, String extra) {
		if (ServerPlayNetworking.canSend(p, StatePayload.TYPE)) ServerPlayNetworking.send(p, new StatePayload(open.ordinal(), id, view, extra));
	}
}
