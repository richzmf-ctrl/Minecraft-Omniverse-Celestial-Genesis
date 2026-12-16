package net.minecraft.client.gui.screens;
import net.minecraft.client.gui.GuiGraphicsExtractor; import net.minecraft.network.chat.Component;
/** PREVIEW STUB ONLY. */
public class Screen { public int width = 640, height = 360; public GuiGraphicsExtractor.Font font = new GuiGraphicsExtractor.Font();
	public net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
	protected Screen(Component c) {} protected void init() {} public void onClose() {}
	protected <T> T addRenderableWidget(T w) { return w; } public void extractRenderState(GuiGraphicsExtractor g) {} public void initForPreview() { init(); } }
