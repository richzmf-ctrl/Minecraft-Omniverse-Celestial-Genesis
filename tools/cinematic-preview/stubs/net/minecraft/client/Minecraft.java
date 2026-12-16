package net.minecraft.client;
/** PREVIEW STUB ONLY. */
public class Minecraft { static final Minecraft I = new Minecraft(); public static Minecraft getInstance() { return I; }
	public P player = new P(); public static class P { public double getX() { return 0; } public double getZ() { return 0; } } public net.minecraft.client.multiplayer.ClientLevel level = new net.minecraft.client.multiplayer.ClientLevel(); public Gui gui = new Gui();
	public Sounds getSoundManager() { return new Sounds(); }
	public static class Gui { public void setScreen(Object s) {} }
	public static class Sounds { public void play(Object o) {} public void stop(Object o) {} } }
