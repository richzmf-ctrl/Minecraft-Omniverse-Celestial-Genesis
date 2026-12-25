package com.zmftech.realitycraft.net;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.zmftech.realitycraft.RealityCraft;
import com.zmftech.realitycraft.block.GiftBoxBlockEntity;
import com.zmftech.realitycraft.block.TreeBlock;
import com.zmftech.realitycraft.block.TreeBlockEntity;
import com.zmftech.realitycraft.content.GiftInfo;
import com.zmftech.realitycraft.core.AvatarSpec;
import com.zmftech.realitycraft.core.TreeDecor;
import com.zmftech.realitycraft.core.TreeShape;

/** Client requests. Every one is length-limited while decoding, rate limited, range checked and permission checked. */
public final class RcNetwork {
	/** The avatar a player chose, saved with the player and synced to everyone who can see them. */
	public static AttachmentType<String> AVATAR;

	public enum TreeAction { STYLE, DESIGN, PRESET, ADJUST, REMOVE, MOVE, RESIZE }

	public record AvatarPayload(String avatar) implements CustomPacketPayload {
		public static final Type<AvatarPayload> TYPE = new Type<>(RealityCraft.id("avatar"));
		public static final StreamCodec<RegistryFriendlyByteBuf, AvatarPayload> CODEC = StreamCodec.ofMember((p, b) -> b.writeUtf(p.avatar, AvatarSpec.MAX_ENCODED), b -> new AvatarPayload(b.readUtf(AvatarSpec.MAX_ENCODED)));

		@Override
		public Type<AvatarPayload> type() {
			return TYPE;
		}
	}

	/** a..d mean slot/turn/lift/scale for ADJUST, slot for REMOVE, slot/step for MOVE, size for RESIZE and preset for PRESET. */
	public record TreePayload(BlockPos pos, int action, int a, int b, int c, int d, String text) implements CustomPacketPayload {
		public static final Type<TreePayload> TYPE = new Type<>(RealityCraft.id("tree"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TreePayload> CODEC = StreamCodec.ofMember((p, b) -> {
			b.writeBlockPos(p.pos);
			b.writeVarInt(p.action);
			b.writeVarInt(p.a);
			b.writeVarInt(p.b);
			b.writeVarInt(p.c);
			b.writeVarInt(p.d);
			b.writeUtf(p.text, TreeDecor.MAX_ENCODED);
		}, b -> new TreePayload(b.readBlockPos(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readUtf(TreeDecor.MAX_ENCODED)));

		public TreePayload(BlockPos pos, TreeAction act, int a, int b, int c, int d) {
			this(pos, act.ordinal(), a, b, c, d, "");
		}

		public TreePayload(BlockPos pos, TreeAction act, String text) {
			this(pos, act.ordinal(), 0, 0, 0, 0, text);
		}

		@Override
		public Type<TreePayload> type() {
			return TYPE;
		}
	}

	public record WrapPayload(BlockPos pos, int paper, int ribbon, int lock, String recipient, String message) implements CustomPacketPayload {
		public static final Type<WrapPayload> TYPE = new Type<>(RealityCraft.id("wrap"));
		public static final StreamCodec<RegistryFriendlyByteBuf, WrapPayload> CODEC = StreamCodec.ofMember((p, b) -> {
			b.writeBlockPos(p.pos);
			b.writeVarInt(p.paper);
			b.writeVarInt(p.ribbon);
			b.writeVarInt(p.lock);
			b.writeUtf(p.recipient, GiftInfo.MAX_NAME);
			b.writeUtf(p.message, GiftInfo.MAX_MESSAGE);
		}, b -> new WrapPayload(b.readBlockPos(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readUtf(GiftInfo.MAX_NAME), b.readUtf(GiftInfo.MAX_MESSAGE)));

		@Override
		public Type<WrapPayload> type() {
			return TYPE;
		}
	}

	private static final Map<UUID, long[]> RATE = new ConcurrentHashMap<>();

	private RcNetwork() {
	}

	/** Allows a fixed number of requests per second and player; the rest are dropped. */
	public static boolean allow(UUID id, long nowMs, int perSecond) {
		long[] r = RATE.computeIfAbsent(id, k -> new long[2]);
		synchronized (r) {
			if (nowMs - r[0] >= 1000 || nowMs < r[0]) {
				r[0] = nowMs;
				r[1] = 0;
			}
			return ++r[1] <= perSecond;
		}
	}

	private static boolean reachable(ServerPlayer p, ServerLevel level, BlockPos pos, double range) {
		return level.isLoaded(pos) && p.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) <= range * range && p.mayBuild() && p.mayInteract(level, pos);
	}

	public static void register() {
		AVATAR = AttachmentRegistry.create(RealityCraft.id("avatar"), b -> b.persistent(Codec.string(0, AvatarSpec.MAX_ENCODED)).copyOnDeath().syncWith(ByteBufCodecs.stringUtf8(AvatarSpec.MAX_ENCODED), AttachmentSyncPredicate.all()));
		PayloadTypeRegistry.serverboundPlay().register(AvatarPayload.TYPE, AvatarPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(TreePayload.TYPE, TreePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(WrapPayload.TYPE, WrapPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(AvatarPayload.TYPE, (m, c) -> avatar(c.player(), m));
		ServerPlayNetworking.registerGlobalReceiver(TreePayload.TYPE, (m, c) -> tree(c.player(), m));
		ServerPlayNetworking.registerGlobalReceiver(WrapPayload.TYPE, (m, c) -> wrap(c.player(), m));
		ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> RATE.remove(h.player.getUUID()));
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> {
			if (be instanceof GiftBoxBlockEntity g && !g.mayHandle(player)) {
				player.sendOverlayMessage(Component.translatable("message.realitycraft.gift_not_yours", g.info().recipient()));
				return false;
			}
			return true;
		});
	}

	private static boolean limited(ServerPlayer p) {
		return !allow(p.getUUID(), System.currentTimeMillis(), RealityCraft.SERVER.editsPerSecond);
	}

	public static void avatar(ServerPlayer p, AvatarPayload m) {
		if (limited(p) || !RealityCraft.SERVER.allowAvatars) return;
		AvatarSpec s = AvatarSpec.decode(m.avatar());
		if (s != null) p.setAttached(AVATAR, s.encode());
	}

	public static void tree(ServerPlayer p, TreePayload m) {
		ServerLevel level = p.level();
		if (limited(p) || m.action() < 0 || m.action() >= TreeAction.values().length || !reachable(p, level, m.pos(), 12)) return;
		if (!(level.getBlockEntity(m.pos()) instanceof TreeBlockEntity t)) return;
		if (!t.mayDecorate(p)) {
			p.sendOverlayMessage(Component.translatable("message.realitycraft.tree_protected"));
			return;
		}
		switch (TreeAction.values()[m.action()]) {
		case STYLE -> {
			TreeDecor d = TreeDecor.decode(m.text(), t.size().points);
			if (d != null) t.setStyle(d);
		}
		case DESIGN -> report(p, t, TreeDecor.decode(m.text(), t.size().points));
		case PRESET -> {
			if (m.a() >= 0 && m.a() < TreeDecor.Preset.values().length) report(p, t, TreeDecor.preset(TreeDecor.Preset.values()[m.a()], t.size()));
		}
		case ADJUST -> t.adjust(m.a(), m.b(), m.c(), m.d());
		case REMOVE -> t.removeSlot(m.a(), p);
		case MOVE -> t.moveSlot(m.a(), m.b());
		case RESIZE -> {
			if (m.a() >= 0 && m.a() < TreeShape.Size.values().length && !TreeBlock.resize(level, m.pos(), TreeShape.Size.values()[m.a()])) p.sendOverlayMessage(Component.translatable("message.realitycraft.no_room"));
		}
		}
	}

	private static void report(ServerPlayer p, TreeBlockEntity t, TreeDecor d) {
		if (d == null) return;
		int missing = t.applyDesign(d, p);
		if (missing > 0) p.sendSystemMessage(Component.translatable("message.realitycraft.design_missing", missing));
	}

	public static void wrap(ServerPlayer p, WrapPayload m) {
		ServerLevel level = p.level();
		if (limited(p) || !reachable(p, level, m.pos(), 8)) return;
		if (level.getBlockEntity(m.pos()) instanceof GiftBoxBlockEntity g) g.wrap(p, m.paper(), m.ribbon(), m.lock(), m.recipient(), m.message());
	}
}
