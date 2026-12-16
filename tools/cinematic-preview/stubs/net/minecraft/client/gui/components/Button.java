package net.minecraft.client.gui.components;
/** PREVIEW STUB ONLY. */
public class Button { public boolean active = true;
	public interface OnPress { void onPress(Button b); }
	public static Builder builder(net.minecraft.network.chat.Component c, OnPress p) { return new Builder(); }
	public static class Builder { public Builder pos(int x, int y) { return this; } public Builder size(int w, int h) { return this; } public Button build() { return new Button(); } } }
