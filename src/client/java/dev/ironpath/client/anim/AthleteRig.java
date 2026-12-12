package dev.ironpath.client.anim;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Articulated athlete with elbows and knees, textured with any standard 64x64 player skin. Limbs are split in
 * the middle of the vanilla texture areas, so ordinary skins bend without special art.
 */
public final class AthleteRig {
	public static final float UPPER_ARM = 4f, FOREARM = 5f, THIGH = 6f, SHIN = 6f;

	public static final class Bones {
		public final Matrix4f torso = new Matrix4f(), pelvis = new Matrix4f(), head = new Matrix4f();
		public final Matrix4f[] upperArm = {new Matrix4f(), new Matrix4f()}, forearm = {new Matrix4f(), new Matrix4f()},
				elbow = {new Matrix4f(), new Matrix4f()}, thigh = {new Matrix4f(), new Matrix4f()},
				shin = {new Matrix4f(), new Matrix4f()}, knee = {new Matrix4f(), new Matrix4f()};
		/** Where each hand actually ended up (index 0 left, 1 right). */
		public final Vector3f[] hand = {new Vector3f(), new Vector3f()};
	}

	private AthleteRig() { }

	public static Bones solve(Pose pose, Physique ph) {
		Bones b = new Bones();
		Matrix4f base = new Matrix4f().translate(pose.hip).rotate(pose.hipRot);
		b.torso.set(base).rotateX(pose.lean);
		b.pelvis.set(base).rotateX(pose.lean * 0.5f);
		b.head.set(b.torso).translate(0, 12, 0).rotateY(pose.headYaw).rotateX(pose.headPitch);
		for (int i = 0; i < 2; i++) {
			float side = i == 0 ? 1f : -1f;
			Vector3f shoulder = b.torso.transformPosition(new Vector3f(side * ph.shoulderX(), 10, 0));
			Vector3f target = i == 0 ? pose.handL : pose.handR;
			if (target == null) {
				target = new Vector3f(shoulder).add(side * 0.9f, -8.75f, 0.7f);
			}
			ik(shoulder, target, i == 0 ? pose.poleL : pose.poleR, UPPER_ARM, FOREARM, true,
					b.upperArm[i], b.forearm[i], b.elbow[i], b.hand[i]);
			Vector3f hip = base.transformPosition(new Vector3f(side * ph.hipX(), 0, 0));
			ik(hip, i == 0 ? pose.footL : pose.footR, i == 0 ? pose.kneeL : pose.kneeR, THIGH, SHIN, false,
					b.thigh[i], b.shin[i], b.knee[i], new Vector3f());
		}
		return b;
	}

	/**
	 * Two-bone inverse kinematics. Bones hang along their local -Y; the joint bends about local X. Arms fold
	 * the forearm toward the front of the upper arm, legs fold the shin toward the back of the thigh.
	 */
	private static void ik(Vector3f root, Vector3f target, Vector3f pole, float l1, float l2, boolean arm,
			Matrix4f upper, Matrix4f lower, Matrix4f joint, Vector3f end) {
		Vector3f dir = new Vector3f(target).sub(root);
		float len = dir.length();
		if (len < 1e-4f) {
			dir.set(0, -1, 0);
			len = 1e-4f;
		} else {
			dir.div(len);
		}
		float d = Math.max(Math.abs(l1 - l2) + 0.05f, Math.min(l1 + l2 - 0.01f, len));
		float a = (l1 * l1 - l2 * l2 + d * d) / (2f * d);
		float h = (float) Math.sqrt(Math.max(0f, l1 * l1 - a * a));
		Vector3f perp = new Vector3f(pole).sub(new Vector3f(dir).mul(pole.dot(dir)));
		if (perp.lengthSquared() < 1e-6f) {
			perp.set(Math.abs(dir.y) < 0.9f ? new Vector3f(0, 1, 0) : new Vector3f(0, 0, 1));
			perp.sub(new Vector3f(dir).mul(perp.dot(dir)));
		}
		perp.normalize();
		Vector3f mid = new Vector3f(root).add(new Vector3f(dir).mul(a)).add(new Vector3f(perp).mul(h));
		end.set(root).add(new Vector3f(dir).mul(d));

		Vector3f y1 = new Vector3f(root).sub(mid).normalize();
		Vector3f y2 = new Vector3f(mid).sub(end).normalize();
		// The front of the limb faces away from the joint's bulge for arms and toward it for legs.
		Vector3f front = new Vector3f(perp).mul(arm ? -1f : 1f);
		Vector3f z1 = new Vector3f(front).sub(new Vector3f(y1).mul(front.dot(y1))).normalize();
		Vector3f x = new Vector3f(y1).cross(z1).normalize();
		z1.set(x).cross(y1).normalize();
		Vector3f z2 = new Vector3f(x).cross(y2).normalize();
		Vector3f yj = new Vector3f(y1).add(y2);
		if (yj.lengthSquared() < 1e-6f) yj.set(y1); else yj.normalize();
		Vector3f zj = new Vector3f(x).cross(yj).normalize();
		basis(upper, x, y1, z1, root);
		basis(lower, x, y2, z2, mid);
		basis(joint, x, yj, zj, mid);
	}

	private static void basis(Matrix4f m, Vector3f x, Vector3f y, Vector3f z, Vector3f origin) {
		m.set(x.x, x.y, x.z, 0, y.x, y.y, y.z, 0, z.x, z.y, z.z, 0, origin.x, origin.y, origin.z, 1);
	}

	// --- drawing -----------------------------------------------------------------------------------------

	public static void draw(PoseStack ps, MultiBufferSource buffers, ResourceLocation skin, boolean slim, Bones b,
			Physique ph, int light, boolean overlays) {
		VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(skin));
		for (int pass = 0; pass < (overlays ? 2 : 1); pass++) {
			boolean over = pass == 1;
			float g = over ? 0.28f : 0f;
			// Torso tapers from the waist to the chest; pelvis fills the hip crease when the torso leans.
			part(ps, b.pelvis, vc, light, 4f * ph.waistWidth + g, -2f * ph.glute - g, 2f * ph.waistDepth + g,
					4f * ph.waistWidth + g, -2f * ph.glute - g, 2f * ph.waistDepth + g, -0.7f - g, 2.4f,
					over ? 16 : 16, over ? 32 : 16, 8, 4, 9.6f, 12f);
			part(ps, b.torso, vc, light, 4f * ph.waistWidth + g, -2f * ph.waistDepth - g, 2f * ph.waistDepth + g,
					4f * ph.chestWidth + g, -2f * ph.chestDepth * 0.85f - g, 2f * ph.chestDepth + g, 0f, 12f + g,
					over ? 16 : 16, over ? 32 : 16, 8, 4, 0f, 12f);
			float hg = over ? 0.5f : 0f;
			part(ps, b.head, vc, light, 4f + hg, -4f - hg, 4f + hg, 4f + hg, -4f - hg, 4f + hg, -hg, 8f + hg,
					over ? 32 : 0, 0, 8, 8, 0f, 8f);
			for (int i = 0; i < 2; i++) {
				boolean left = i == 0;
				float aw = slim ? 1.5f : 2f;
				int w = slim ? 3 : 4;
				int au = left ? (over ? 48 : 32) : 40, av = left ? 48 : (over ? 32 : 16);
				float top = Math.max(ph.arm, ph.deltoid), wrist = 0.94f + 0.3f * (ph.forearm - 1f);
				limb(ps, b.upperArm[i], vc, light, aw, 2f, ph.arm * 0.96f, top, -UPPER_ARM, 2f, g, au, av, w, 0f, 6f);
				limb(ps, b.elbow[i], vc, light, aw, 2f, ph.forearm * 0.97f, ph.arm * 0.94f, -1.3f, 1.3f, g - 0.02f, au, av, w, 4.7f, 7.3f);
				limb(ps, b.forearm[i], vc, light, aw, 2f, wrist, ph.forearm, -6f, 0f, g, au, av, w, 6f, 12f);
				int lu = left ? (over ? 0 : 16) : 0, lv = left ? 48 : (over ? 32 : 16);
				float kneeScale = 0.96f + 0.5f * (ph.thigh - 1f);
				limb(ps, b.thigh[i], vc, light, 2f, 2f, kneeScale, ph.thigh, -THIGH, 0f, g, lu, lv, 4, 0f, 6f);
				limb(ps, b.knee[i], vc, light, 2f, 2f, ph.shin * 0.98f, kneeScale * 0.98f, -1.3f, 1.3f, g - 0.02f, lu, lv, 4, 4.7f, 7.3f);
				limb(ps, b.shin[i], vc, light, 2f, 2f, 1f, ph.shin, -SHIN, 0f, g, lu, lv, 4, 6f, 12f);
			}
		}
	}

	private static void limb(PoseStack ps, Matrix4f bone, VertexConsumer vc, int light, float hx, float hz,
			float bottomScale, float topScale, float y0, float y1, float grow, int u, int v, int w, float rowTop, float rowBottom) {
		part(ps, bone, vc, light, hx * bottomScale + grow, -hz * bottomScale - grow, hz * bottomScale + grow,
				hx * topScale + grow, -hz * topScale - grow, hz * topScale + grow, y0 - (grow > 0.1f ? grow : 0f), y1 + (grow > 0.1f ? grow : 0f),
				u, v, w, 4, rowTop, rowBottom);
	}

	/**
	 * Emits one tapered box. The bottom and top rectangles are centred on x and span z0..z1; texture rows
	 * rowTop..rowBottom select which slice of the vanilla side strip is used.
	 */
	private static void part(PoseStack ps, Matrix4f bone, VertexConsumer vc, int light, float bx, float bz0, float bz1,
			float tx, float tz0, float tz1, float y0, float y1, int u, int v, int w, int d, float rowTop, float rowBottom) {
		ps.pushPose();
		ps.mulPose(bone);
		PoseStack.Pose pose = ps.last();
		float k = 1f / 64f;
		float vt = (v + d + rowTop) * k, vb = (v + d + rowBottom) * k;
		float uR = u * k, uF = (u + d) * k, uL = (u + d + w) * k, uB = (u + d + w + d) * k, uE = (u + 2 * d + 2 * w) * k;
		// front (+Z)
		quad(vc, pose, light, -bx, y0, bz1, uF, vb, bx, y0, bz1, uL, vb, tx, y1, tz1, uL, vt, -tx, y1, tz1, uF, vt, 0, 0, 1);
		// back (-Z)
		quad(vc, pose, light, bx, y0, bz0, uB, vb, -bx, y0, bz0, uE, vb, -tx, y1, tz0, uE, vt, tx, y1, tz0, uB, vt, 0, 0, -1);
		// left (+X)
		quad(vc, pose, light, bx, y0, bz1, uL, vb, bx, y0, bz0, uB, vb, tx, y1, tz0, uB, vt, tx, y1, tz1, uL, vt, 1, 0, 0);
		// right (-X)
		quad(vc, pose, light, -bx, y0, bz0, uR, vb, -bx, y0, bz1, uF, vb, -tx, y1, tz1, uF, vt, -tx, y1, tz0, uR, vt, -1, 0, 0);
		// top
		float v0 = v * k, v1 = (v + d) * k;
		quad(vc, pose, light, -tx, y1, tz1, uF, v1, tx, y1, tz1, uL, v1, tx, y1, tz0, uL, v0, -tx, y1, tz0, uF, v0, 0, 1, 0);
		// bottom
		float uX = (u + d + 2 * w) * k;
		quad(vc, pose, light, -bx, y0, bz0, uL, v0, bx, y0, bz0, uX, v0, bx, y0, bz1, uX, v1, -bx, y0, bz1, uL, v1, 0, -1, 0);
		ps.popPose();
	}

	private static void quad(VertexConsumer vc, PoseStack.Pose pose, int light, float x0, float y0, float z0, float u0, float v0,
			float x1, float y1, float z1, float u1, float v1, float x2, float y2, float z2, float u2, float v2,
			float x3, float y3, float z3, float u3, float v3, float nx, float ny, float nz) {
		vertex(vc, pose, light, x0, y0, z0, u0, v0, nx, ny, nz);
		vertex(vc, pose, light, x1, y1, z1, u1, v1, nx, ny, nz);
		vertex(vc, pose, light, x2, y2, z2, u2, v2, nx, ny, nz);
		vertex(vc, pose, light, x3, y3, z3, u3, v3, nx, ny, nz);
	}

	private static void vertex(VertexConsumer vc, PoseStack.Pose pose, int light, float x, float y, float z, float u, float v,
			float nx, float ny, float nz) {
		vc.addVertex(pose, x, y, z).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(light).setNormal(pose, nx, ny, nz);
	}
}
