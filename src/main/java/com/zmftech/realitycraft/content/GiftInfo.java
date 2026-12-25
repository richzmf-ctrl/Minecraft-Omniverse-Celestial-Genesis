package com.zmftech.realitycraft.content;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Card on a wrapped present. The paper and ribbon are stored in the block state. */
public record GiftInfo(String owner, String ownerId, String recipient, String message, int lock) {
	public static final int MAX_NAME = 16, MAX_MESSAGE = 120;
	public static final GiftInfo EMPTY = new GiftInfo("", "", "", "", 0);
	public static final Codec<GiftInfo> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("owner").forGetter(GiftInfo::owner), Codec.STRING.fieldOf("owner_id").forGetter(GiftInfo::ownerId),
			Codec.STRING.fieldOf("recipient").forGetter(GiftInfo::recipient), Codec.STRING.fieldOf("message").forGetter(GiftInfo::message),
			Codec.INT.fieldOf("lock").forGetter(GiftInfo::lock)).apply(i, GiftInfo::new));

	/** Player names: letters, digits and underscore only. */
	public static String cleanName(String s) {
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < s.length() && b.length() < MAX_NAME; i++) {
			char c = s.charAt(i);
			if (c == '_' || c >= '0' && c <= '9' || c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z') b.append(c);
		}
		return b.toString();
	}

	public static String cleanMessage(String s) {
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < s.length() && b.length() < MAX_MESSAGE; i++) {
			char c = s.charAt(i);
			if (c >= ' ' && c != '\u00a7' && c != 127) b.append(c);
		}
		return b.toString().trim();
	}
}
