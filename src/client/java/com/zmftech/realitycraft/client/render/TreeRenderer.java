package com.zmftech.realitycraft.client.render;

import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;

import org.joml.Vector3f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

import com.zmftech.realitycraft.block.TreeBlockEntity;
import com.zmftech.realitycraft.client.RealityCraftClient;
import com.zmftech.realitycraft.core.MeshData;
import com.zmftech.realitycraft.core.TreeDecor;
import com.zmftech.realitycraft.core.TreeShape;

/** Draws a whole tree from a handful of cached meshes. Ornaments are not entities and never tick. */
public class TreeRenderer implements BlockEntityRenderer<TreeBlockEntity, TreeRenderer.State> {
	public static final class State extends BlockEntityRenderState {
		TreeMeshes meshes;
		MeshData foliage;
		Identifier treeTexture;
		TreeDecor decor;
		TreeShape.Size size;
		double distance;
		float time;
		int selected = -1;
		int light;
	}

	private static final Map<TreeBlockEntity, TreeMeshes> CACHE = new WeakHashMap<>();
	private static final Identifier GLOW = TreeMeshes.tex("tree/glow"), WHITE = TreeMeshes.tex("tree/white");
	private static int drawn, ornaments;
	public static int drawnLastFrame, ornamentsLastFrame;
	/** Ornament highlighted by the decoration editor. */
	public static BlockPos selectedTree;
	public static int selectedSlot = -1;

	public TreeRenderer(BlockEntityRendererProvider.Context ctx) {
	}

	public static void clear() {
		CACHE.clear();
		TreeMeshes.clear();
	}

	public static void endFrame() {
		drawnLastFrame = drawn;
		ornamentsLastFrame = ornaments;
		drawn = 0;
		ornaments = 0;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public int getViewDistance() {
		return RealityCraftClient.CONFIG.profile.decorRange * 2;
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true; // branches reach far outside the trunk block
	}

	@Override
	public void extractRenderState(TreeBlockEntity t, State s, float partial, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderState.extractBase(t, s, crumbling);
		s.size = t.size();
		s.distance = Math.sqrt(t.getBlockPos().distToCenterSqr(camera.x, camera.y, camera.z));
		double near = RealityCraftClient.CONFIG.profile.decorRange * (s.size.ordinal() >= 3 ? .7 : .45);
		int lod = Math.max(s.distance < near ? 0 : s.distance < near * 2 ? 1 : 2, RealityCraftClient.CONFIG.profile == com.zmftech.realitycraft.core.QualityProfile.POTATO ? 1 : 0);
		TreeMeshes m = CACHE.get(t);
		boolean dense = RealityCraftClient.CONFIG.profile.particles == 2;
		if (m == null || m.revision != t.revision || m.lod != lod || m.dense != dense) {
			m = new TreeMeshes(t.decor(), t.variety(), s.size, t.revision, lod, dense);
			CACHE.put(t, m);
		}
		s.meshes = m;
		s.foliage = TreeMeshes.foliage(t.variety(), s.size, lod);
		s.treeTexture = TreeMeshes.treeTexture(t.variety());
		s.decor = t.decor();
		s.time = t.getLevel() == null ? 0 : (t.getLevel().getGameTime() % 72000 + partial) / 20f;
		s.selected = t.getBlockPos().equals(selectedTree) ? selectedSlot : -1;
		// light the tree from its middle instead of the dark trunk cell
		s.light = t.getLevel() == null ? LightCoordsUtil.FULL_BRIGHT : LightCoordsUtil.max(s.lightCoords, LightCoordsUtil.getLightCoords(t.getLevel(), t.getBlockPos().above((int) (s.size.height * .5f))));
	}

	@Override
	public void submit(State s, PoseStack ps, SubmitNodeCollector out, CameraRenderState cam) {
		if (s.meshes == null) return;
		drawn++;
		ornaments += s.meshes.ornaments;
		int light = s.light;
		boolean sway = RealityCraftClient.CONFIG.ornamentSway && !RealityCraftClient.CONFIG.reducedMotion;
		float sx = sway ? s.time * 1.1f : 0, sz = sway ? s.time * .8f : 0;
		ps.pushPose();
		ps.translate(.5, 0, .5);
		out.submitCustomGeometry(ps, RenderTypes.entityCutout(s.treeTexture), (pose, vc) -> MeshEmitter.draw(s.foliage, pose, vc, light, OverlayTexture.NO_OVERLAY, 0, 0));
		// decorations catch a little of the tree's own light
		int dl = s.decor.lights > 0 ? LightCoordsUtil.max(light, LightCoordsUtil.pack(8 + s.decor.lights, 0)) : light;
		for (TreeMeshes.Batch b : s.meshes.batches) out.submitCustomGeometry(ps, RenderTypes.entityCutout(b.texture()), (pose, vc) -> MeshEmitter.draw(b.mesh(), pose, vc, dl, OverlayTexture.NO_OVERLAY, sx, sz));
		if (s.meshes.bulbs.length > 0) bulbs(s, ps, out, cam);
		if (s.decor.topper == TreeDecor.Topper.LIT_STAR && RealityCraftClient.CONFIG.treeGlow) glow(ps, out, cam, new float[]{0, s.size.height + r(s) * 3f, 0}, r(s) * 22f, 0x70FFF3CC);
		if (s.distance < 10) for (TreeMeshes.Label l : s.meshes.labels) label(l, ps, out, dl);
		if (s.selected >= 0 && s.selected < TreeShape.points(s.size).length) {
			TreeShape.Point p = TreeShape.points(s.size)[s.selected];
			glow(ps, out, cam, new float[]{p.x(), p.y() - .05f, p.z()}, .28f, 0xFFF0CB6A);
		}
		ps.popPose();
	}

	private void label(TreeMeshes.Label l, PoseStack ps, SubmitNodeCollector out, int light) {
		Font font = Minecraft.getInstance().font;
		ps.pushPose();
		ps.translate(l.x(), l.y(), l.z());
		ps.rotate(new org.joml.Quaternionf().rotationY(l.yaw()));
		float k = Math.min(.012f, .13f / Math.max(1, font.width(l.text())));
		ps.scale(k, -k, k);
		out.submitText(ps, -font.width(l.text()) / 2f, -4, Component.literal(l.text()).getVisualOrderText(), false, Font.DisplayMode.POLYGON_OFFSET, light, 0xFF4A1A1E, 0, 0);
		ps.popPose();
	}

	/** Bulb radius. */
	private static float r(State s) {
		return s.size == TreeShape.Size.TABLETOP ? .006f : s.size.ordinal() <= 2 ? .013f : s.size == TreeShape.Size.LARGE ? .018f : .024f;
	}

	private static void bulbs(State s, PoseStack ps, SubmitNodeCollector out, CameraRenderState cam) {
		float[] b = s.meshes.bulbs;
		float r = r(s);
		float time = RealityCraftClient.CONFIG.reducedMotion ? 1.3f : s.time;
		Vector3f right = new Vector3f(1, 0, 0).rotate(cam.orientation), up = new Vector3f(0, 1, 0).rotate(cam.orientation);
		// lit glass: small camera-facing diamonds, always at full brightness
		out.submitCustomGeometry(ps, RenderTypes.entityCutout(WHITE), (pose, vc) -> {
			for (int i = 0; i < b.length; i += 3) {
				float k = .35f + .65f * s.decor.bulbLevel(i / 3, time);
				quad(pose, vc, b[i], b[i + 1], b[i + 2], right, up, r, shade(s.decor.bulbColor(i / 3), k, .62f * k), true, LightCoordsUtil.FULL_BRIGHT);
			}
		});
		if (!RealityCraftClient.CONFIG.treeGlow || s.distance > RealityCraftClient.CONFIG.profile.decorRange) return;
		out.submitCustomGeometry(ps, RenderTypes.entityTranslucentEmissive(GLOW), (pose, vc) -> {
			for (int i = 0; i < b.length; i += 3) {
				float k = s.decor.bulbLevel(i / 3, time);
				if (k < .08f) continue;
				quad(pose, vc, b[i], b[i + 1], b[i + 2], right, up, r * 5.5f, (int) (110 * k) << 24 | s.decor.bulbColor(i / 3), false, LightCoordsUtil.FULL_BRIGHT);
				// every few bulbs light up the needles around them
				if (i % 12 == 0) quad(pose, vc, b[i], b[i + 1], b[i + 2], right, up, r * 17f, (int) (34 * k) << 24 | s.decor.bulbColor(i / 3), false, LightCoordsUtil.FULL_BRIGHT);
			}
		});
	}

	private static void glow(PoseStack ps, SubmitNodeCollector out, CameraRenderState cam, float[] at, float r, int argb) {
		Vector3f right = new Vector3f(1, 0, 0).rotate(cam.orientation), up = new Vector3f(0, 1, 0).rotate(cam.orientation);
		out.submitCustomGeometry(ps, RenderTypes.entityTranslucentEmissive(GLOW), (pose, vc) -> quad(pose, vc, at[0], at[1], at[2], right, up, r, argb, false, LightCoordsUtil.FULL_BRIGHT));
	}

	/** Colour brightened towards white in the middle of a lit bulb. */
	private static int shade(int rgb, float k, float white) {
		int o = 0xFF;
		for (int sh = 16; sh >= 0; sh -= 8) {
			float c = (rgb >> sh & 255) * k;
			o = o << 8 | Math.min(255, (int) (c + (255 - c) * white));
		}
		return o;
	}

	private static void quad(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer vc, float x, float y, float z, Vector3f r, Vector3f u, float s, int argb, boolean diamond, int light) {
		float[][] c = diamond ? new float[][]{{0, 1.3f}, {-1, 0}, {0, -1.3f}, {1, 0}} : new float[][]{{-1, 1}, {-1, -1}, {1, -1}, {1, 1}};
		for (float[] q : c)
			vc.addVertex(pose, x + (r.x * q[0] + u.x * q[1]) * s, y + (r.y * q[0] + u.y * q[1]) * s, z + (r.z * q[0] + u.z * q[1]) * s).setColor(argb).setUv(.5f + q[0] * .5f, .5f - Math.max(-1, Math.min(1, q[1])) * .5f)
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
	}
}
