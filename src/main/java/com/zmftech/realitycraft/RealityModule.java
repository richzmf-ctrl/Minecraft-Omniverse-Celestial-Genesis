package com.zmftech.realitycraft;

/** The systems from the RealityCraft design and what version 0.1.1 really contains. Shown on the About page and in the log. */
public enum RealityModule {
	CORE("RealityCore", Status.WORKING, "Settings, registration, logging, fallbacks"),
	WORLD("RealityWorld", Status.PARTIAL, "Realistic ground, foliage and plant textures; vanilla shapes"),
	BUILD("RealityBuild", Status.PARTIAL, "Block materials for just over half of all blocks; the rest fall back to vanilla (see coverage report)"),
	HUMAN("RealityHuman", Status.WORKING, "Human avatars with three detail levels"),
	SKIN("RealitySkin", Status.WORKING, "Automatic avatars from Minecraft skins"),
	HAIR("RealityHair", Status.WORKING, "Twelve hairstyles, colours and streaks"),
	FASHION("RealityFashion", Status.PARTIAL, "Wardrobe of tops, trousers, swim shorts, shoes, hats, scarves and necklaces"),
	ANIMATION("RealityAnimation", Status.PARTIAL, "Joint-based movement, breathing and blinking; no social emotes"),
	LIFE("RealityLife", Status.PLANNED, "Mobs keep their vanilla look"),
	WATER("RealityWater", Status.PARTIAL, "Animated water and lava surfaces; no foam or reflections"),
	WEATHER("RealityWeather", Status.PARTIAL, "Winter theme, drifting snow and visible breath"),
	SNOW("RealitySnow", Status.PARTIAL, "Snow materials and snow footsteps; no footprints"),
	SOUND("RealitySound", Status.PARTIAL, "Eight original sounds with volume controls"),
	PHYSICS("RealityPhysics", Status.PARTIAL, "Swaying ornaments and long hair"),
	LIGHTING("RealityLighting", Status.PARTIAL, "Colour grading with soft bloom; no ray tracing"),
	FURNITURE("RealityFurniture", Status.WORKING, "Furniture with seats, storage and lamps"),
	FOOD("RealityFood", Status.PARTIAL, "Christmas food and placeable dishes; new icons for vanilla food"),
	CHRISTMAS("RealityChristmas", Status.WORKING, "Trees, ornaments, presents and decorations"),
	SHOW("RealityShow", Status.WORKING, "Reality competition seasons with computer-played houseguests"),
	CAMERA("RealityCamera", Status.PARTIAL, "Photo mode with looks, zoom and guides; no free camera or paths"),
	COMPATIBILITY("RealityCompatibility", Status.PLANNED, "Other mods keep their own look"),
	PERFORMANCE("RealityPerformance", Status.WORKING, "Profiles, dashboard and optimisation wizard"),
	ASSET_STUDIO("RealityAssetStudio", Status.PARTIAL, "Custom ornament images and tree presets"),
	NETWORK("RealityNetwork", Status.WORKING, "Validated, rate-limited multiplayer sync");

	public enum Status { WORKING, PARTIAL, PLANNED }

	public final String title, summary;
	public final Status status;

	RealityModule(String title, Status status, String summary) {
		this.title = title;
		this.status = status;
		this.summary = summary;
	}
}
