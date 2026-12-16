import java.awt.*; import java.awt.image.BufferedImage; import java.io.*;
/** Renders the REAL CelestialCinematicScreen drawing code offline (via stubs) to PNG frames. */
public class Render { public static void main(String[] a) throws Exception {
	int fps = Integer.parseInt(a[1]); float k = 2f; File out = new File(a[0]); out.mkdirs();
	double[] t = {0}; var f = com.zmftech.omniverse.client.CelestialCinematicScreen.class.getDeclaredField("previewClock"); f.setAccessible(true);
	f.set(null, (java.util.function.DoubleSupplier) () -> t[0]);
	var s = new com.zmftech.omniverse.client.CelestialCinematicScreen(43.2237, -77.1864, null); s.initForPreview();
	float from = a.length > 2 ? Float.parseFloat(a[2]) : 0, to = a.length > 3 ? Float.parseFloat(a[3]) : 120;
	int n = 0; for (double time = from; time < to; time += 1.0 / fps, n++) { t[0] = time;
		BufferedImage img = new BufferedImage(1280, 720, BufferedImage.TYPE_INT_RGB); Graphics2D g = img.createGraphics();
		g.setColor(new Color(90, 120, 80)); g.fillRect(0, 0, 1280, 720); // stand-in for the game world behind the final reveal
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		s.extractRenderState(new net.minecraft.client.gui.GuiGraphicsExtractor(g, k)); g.dispose();
		javax.imageio.ImageIO.write(img, "jpg", new File(out, String.format("f%05d.jpg", n))); }
	System.out.println("frames " + n); } }
