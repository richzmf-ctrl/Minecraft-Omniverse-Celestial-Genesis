package com.zmftech.realitycraft.core;

/** Every ornament that can hang on a tree. The id doubles as the item name suffix and never changes order. */
public enum OrnamentKind {
	RED_BAUBLE(0xB5141C, true), GOLD_BAUBLE(0xE0A92E, true), SILVER_BAUBLE(0xC9CFD6, true), BLUE_BAUBLE(0x1F4FA8, true), WHITE_BAUBLE(0xF2EFE8, true),
	CLEAR_BAUBLE(0xDDEEF4, true), GLITTER_BAUBLE(0xC23B8E, true), MIDNIGHT_BAUBLE(0x141D46, true), GREEN_BAUBLE(0x1F7A3C, true), CHAMPAGNE_BAUBLE(0xE6CDA2, true),
	SNOWFLAKE(0xFFFFFF, false), ANGEL(0xFFFFFF, false), WOODEN(0xFFFFFF, false), CANDY_CANE(0xFFFFFF, false), BELL(0xFFFFFF, false), STAR(0xFFFFFF, false),
	GINGERBREAD(0xFFFFFF, false), NAME(0xFFFFFF, false), PHOTO(0xFFFFFF, false), HEART(0xFFFFFF, false), PRIDE(0xFFFFFF, true), WHITE_BOW(0xFFFFFF, false), RED_BOW(0xFFFFFF, false), CUSTOM(0xFFFFFF, false),
	TEAL_BAUBLE(0x0F7C90, true), PEPPERMINT_BAUBLE(0xFFFFFF, true), PEARL_BAUBLE(0xF7F4EC, true), ICICLE(0xFFFFFF, false), WHITE_PINECONE(0xFFFFFF, false), DOVE(0xFFFFFF, false);

	public final int color;
	/** Round ornaments are drawn as small spheres, the rest as textured cards. */
	public final boolean round;

	OrnamentKind(int color, boolean round) {
		this.color = color;
		this.round = round;
	}

	public String id() {
		return "ornament_" + name().toLowerCase(java.util.Locale.ROOT);
	}

	public static OrnamentKind byOrdinal(int i) {
		OrnamentKind[] v = values();
		return i < 0 || i >= v.length ? null : v[i];
	}
}
