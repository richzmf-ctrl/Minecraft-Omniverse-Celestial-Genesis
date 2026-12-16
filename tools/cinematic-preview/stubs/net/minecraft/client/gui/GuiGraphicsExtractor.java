package net.minecraft.client.gui;
import java.awt.*; import java.awt.geom.AffineTransform;
/** PREVIEW STUB ONLY: renders the same calls with Java2D. Not Minecraft code. */
public class GuiGraphicsExtractor {
	public final Graphics2D g; final float k;
	public GuiGraphicsExtractor(Graphics2D g, float k) { this.g = g; this.k = k; g.scale(k, k); }
	public void fill(int x0, int y0, int x1, int y1, int argb) { g.setColor(new Color(argb, true)); g.fillRect(Math.min(x0,x1), Math.min(y0,y1), Math.abs(x1-x0), Math.abs(y1-y0)); }
	public void text(Font f, String s, int x, int y, int c) { g.setFont(f.awt); g.setColor(new Color(c, true)); g.drawString(s, x, y + 7); }
	public void centeredText(Font f, String s, int x, int y, int c) { g.setFont(f.awt); text(f, s, x - f.width(s) / 2, y, c); }
	public Pose pose() { return new Pose(g); }
	public static class Pose { final Graphics2D g; static java.util.ArrayDeque<AffineTransform> st = new java.util.ArrayDeque<>();
		Pose(Graphics2D g) { this.g = g; }
		public void pushMatrix() { st.push(g.getTransform()); } public void popMatrix() { g.setTransform(st.pop()); }
		public void translate(float x, float y) { g.translate(x, y); } public void scale(float s) { g.scale(s, s); } }
	public static class Font { public final java.awt.Font awt = new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, 8);
		final FontMetrics fm = new java.awt.image.BufferedImage(1,1,2).createGraphics().getFontMetrics(awt);
		public int width(String s) { return fm.stringWidth(s); } }
}
