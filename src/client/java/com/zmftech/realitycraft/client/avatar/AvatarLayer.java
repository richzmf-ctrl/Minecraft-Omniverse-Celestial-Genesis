package com.zmftech.realitycraft.client.avatar;

import com.mojang.blaze3d.vertex.PoseStack;

import org.joml.Matrix4f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Pose;

import com.zmftech.realitycraft.client.RealityCraftClient;
import com.zmftech.realitycraft.client.render.MeshEmitter;
import com.zmftech.realitycraft.core.HumanMesh;

import static com.zmftech.realitycraft.core.HumanMesh.*;

/**
 * Draws the human mesh with the pose the vanilla model has this frame. Vanilla animation decides what the body does (swimming, riding,
 * aiming, swinging); this class softens the walk and adds the elbows, knees, breathing and hair movement a human needs.
 */
public class AvatarLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	@SuppressWarnings({"unchecked", "rawtypes"})
	public AvatarLayer(RenderLayerParent parent) {
		super(parent);
	}

	private static Matrix4f at(float px, float py, float pz, float[] j, float xr, float yr, float zr) {
		return new Matrix4f().translate(px + j[0], py + j[1], pz + j[2]).rotateZ(zr).rotateY(yr).rotateX(xr).translate(-j[0], -j[1], -j[2]);
	}

	private static Matrix4f bend(Matrix4f parent, float[] j, float x, float z) {
		return new Matrix4f(parent).translate(j[0], j[1], j[2]).rotateX(x).rotateZ(z).translate(-j[0], -j[1], -j[2]);
	}

	@Override
	public void submit(PoseStack ps, SubmitNodeCollector out, int light, AvatarRenderState s, float yRot, float xRot) {
		AvatarFrame f = s.getData(AvatarFrame.KEY);
		if (f == null) return;
		PlayerModel m = getParentModel();
		m.setupAnim(s);
		float[] bones = pose(m, s, f);
		HumanMesh h = f.avatar().lods[f.lod()];
		boolean helmet = !s.headEquipment.isEmpty() || s.wornHeadType != null;
		int overlay = LivingEntityRenderer.getOverlayCoords(s, 0);
		ps.pushPose();
		float k = f.avatar().spec.height / 100f / 16f;
		ps.translate(0, 1.5f - 24 * k, 0);
		ps.scale(k, k, k);
		AvatarManager.countDrawn();
		out.submitCustomGeometry(ps, RenderTypes.entityCutout(f.avatar().texture), (pose, vc) -> {
			MeshEmitter.skin(h.mesh, combine(pose, bones));
			MeshEmitter.emit(h.mesh, 0, helmet ? h.hairFirst : h.blinkFirst, vc, light, overlay);
			if (f.eyesClosed()) MeshEmitter.emit(h.mesh, h.blinkFirst, h.blinkEnd, vc, light, overlay);
		});
		ps.popPose();
	}

	/** Multiplies the frame's pose into every bone matrix. */
	static float[] combine(PoseStack.Pose pose, float[] bones) {
		Matrix4f a = pose.pose();
		float[] o = new float[bones.length];
		float[] r = {a.m00(), a.m10(), a.m20(), a.m30(), a.m01(), a.m11(), a.m21(), a.m31(), a.m02(), a.m12(), a.m22(), a.m32()};
		for (int b = 0; b < bones.length; b += 12) for (int i = 0; i < 3; i++) for (int c = 0; c < 4; c++)
			o[b + i * 4 + c] = r[i * 4] * bones[b + c] + r[i * 4 + 1] * bones[b + 4 + c] + r[i * 4 + 2] * bones[b + 8 + c] + (c == 3 ? r[i * 4 + 3] : 0);
		return o;
	}

	private static void put(float[] o, int b, Matrix4f m) {
		int i = b * 12;
		o[i] = m.m00();
		o[i + 1] = m.m10();
		o[i + 2] = m.m20();
		o[i + 3] = m.m30();
		o[i + 4] = m.m01();
		o[i + 5] = m.m11();
		o[i + 6] = m.m21();
		o[i + 7] = m.m31();
		o[i + 8] = m.m02();
		o[i + 9] = m.m12();
		o[i + 10] = m.m22();
		o[i + 11] = m.m32();
	}

	private static float dx(ModelPart p) {
		return p.x - p.getInitialPose().x();
	}

	private static float dy(ModelPart p) {
		return p.y - p.getInitialPose().y();
	}

	private static float dz(ModelPart p) {
		return p.z - p.getInitialPose().z();
	}

	/** Bone matrices in model units. */
	static float[] pose(PlayerModel m, AvatarRenderState s, AvatarFrame f) {
		float[] o = new float[BONES * 12];
		boolean joints = RealityCraftClient.CONFIG.animateJoints, calm = RealityCraftClient.CONFIG.reducedMotion;
		boolean upright = !s.isVisuallySwimming && s.swimAmount < .1f && !s.isFallFlying && !s.isPassenger && !s.hasPose(Pose.SLEEPING);
		float w = s.walkAnimationPos * .6662f, amp = Math.min(1, s.walkAnimationSpeed) / Math.max(1, s.speedValue), t = s.ageInTicks;
		float sin = (float) Math.sin(w), cos = (float) Math.cos(w);

		Matrix4f body = at(m.body.x, m.body.y, m.body.z, new float[3], m.body.xRot, m.body.yRot + (upright && joints ? cos * amp * .09f : 0), m.body.zRot);
		if (upright && joints && !calm) body.translate(0, -Math.abs(sin) * amp * .35f, 0);
		put(o, BODY, body);
		Matrix4f head = at(m.head.x, m.head.y - m.body.y * 0, m.head.z, JOINT[HEAD], m.head.xRot, m.head.yRot, m.head.zRot);
		if (upright && joints && !calm) head.translateLocal(0, -Math.abs(sin) * amp * .35f, 0);
		put(o, HEAD, head);
		float sway = calm || !RealityCraftClient.CONFIG.hairMotion ? 0 : .05f * (float) Math.sin(t * .09f) + amp * (.22f + .07f * (float) Math.sin(w * 2));
		put(o, HAIR_TAIL, bend(head, JOINT[HAIR_TAIL], Math.max(-.5f, Math.min(.9f, sway - m.head.xRot * .55f)), 0));

		float breath = upright && !calm ? (float) Math.sin(t * .075f) * .06f : 0;
		for (int side = 0; side < 2; side++) {
			boolean right = side == 0;
			ModelPart arm = right ? m.rightArm : m.leftArm, leg = right ? m.rightLeg : m.leftLeg;
			PartPose ap = arm.getInitialPose();
			int up = right ? R_ARM : L_ARM, fore = right ? R_FORE : L_FORE, thigh = right ? R_LEG : L_LEG, shin = right ? R_SHIN : L_SHIN;
			boolean holds = right ? !s.rightHandItemState.isEmpty() : !s.leftHandItemState.isEmpty();
			float swing = (right ? -cos : cos) * amp, ax = arm.xRot, elbow = -.16f, ez = arm.zRot;
			boolean busy = s.attackTime > 0 || f.usingItem();
			if (upright && joints && !busy) {
				ax -= swing * .42f;
				elbow = -.16f - amp * .5f - Math.max(0, -swing) * .45f;
				ez += right ? -.02f : .02f;
			}
			// the vanilla hand transform assumes a straight arm, so a hand that holds something keeps it straight
			if (holds || busy || !joints) elbow = 0;
			if (s.isPassenger && joints && !holds && !busy) elbow = -.55f;
			Matrix4f a = at(dx(arm), dy(arm) + breath, dz(arm), JOINT[up], ax, arm.yRot, ez + ap.zRot());
			put(o, up, a);
			put(o, fore, bend(a, JOINT[fore], elbow, 0));

			float lx = leg.xRot, knee = 0, lz = leg.zRot, ly = leg.yRot;
			if (joints && upright) {
				float ph = right ? 1 : -1;
				lx = cos * ph * .74f * amp - .05f * amp;
				knee = Math.max(0, sin * ph) * 1.15f * amp + .04f + .1f * amp;
				ly = 0;
				if (s.isCrouching) {
					lx -= .55f;
					knee += .85f;
				}
			} else if (joints && s.isPassenger) {
				lx = -1.5f;
				knee = 1.45f;
				ly = right ? .1f : -.1f;
			} else if (joints && s.isVisuallySwimming) knee = .25f + .2f * (float) Math.sin(t * .4f + side * 3.14f);
			Matrix4f l = at(dx(leg), joints && s.isCrouching && upright ? 1.6f : dy(leg), joints && s.isCrouching && upright ? 3.4f : dz(leg), JOINT[thigh], lx, ly, lz);
			put(o, thigh, l);
			put(o, shin, bend(l, JOINT[shin], knee, 0));
		}
		return o;
	}

	/** First-person arm. The caller has already placed the vanilla arm; this puts the human hand at the same spot. */
	public static boolean submitHand(PoseStack ps, SubmitNodeCollector out, int light, ModelPart arm, boolean right) {
		Minecraft mc = Minecraft.getInstance();
		if (!RealityCraftClient.CONFIG.humanAvatars || !RealityCraftClient.CONFIG.realisticHands || mc.player == null) return false;
		AvatarManager.Avatar a = AvatarManager.get(mc.player.getSkin(), AvatarManager.localSpec());
		if (a == null) return false;
		HumanMesh h = a.lods[RealityCraftClient.CONFIG.profile.bestLod > 0 ? 1 : 0];
		int up = right ? R_ARM : L_ARM, fore = right ? R_FORE : L_FORE;
		float[] j = JOINT[up];
		float[] bones = new float[BONES * 12];
		Matrix4f base = new Matrix4f().translate(arm.x, arm.y, arm.z).rotateZ(right ? .1f : -.1f).rotateY(right ? 1.25f : -1.25f).translate(-j[0] + (right ? .6f : -.6f), -j[1] - .4f, -j[2]);
		for (int b = 0; b < BONES; b++) put(bones, b, base);
		ps.pushPose();
		ps.scale(1 / 16f, 1 / 16f, 1 / 16f);
		out.submitCustomGeometry(ps, RenderTypes.entityCutout(a.texture), (pose, vc) -> {
			MeshEmitter.skin(h.mesh, combine(pose, bones));
			for (int q = 0; q < h.hairFirst; q++) {
				int b = h.mesh.bone0[h.mesh.quads[q * 4]];
				if (b == up || b == fore) MeshEmitter.emitQuad(h.mesh, q, vc, light, OverlayTexture.NO_OVERLAY);
			}
		});
		ps.popPose();
		return true;
	}
}
