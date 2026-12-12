package dev.ironpath.client.render;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.ironpath.IronPath;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A small retained mesh of textured quads, grouped by material. Equipment is modelled in the same pixel units
 * as the athlete rig (x to the athlete's left, y up, z forward), so bars always meet hands exactly.
 */
public final class Mesh {
	public enum Mat {
		FRAME, FRAME_RED, CHROME, STEEL, RUBBER, PAD, WOOD, STACK, CABLE, CHALK, GRIP, DUMBBELL,
		PLATE_25, PLATE_20, PLATE_15, PLATE_10, PLATE_5, PLATE_2_5, PLATE_1_25;

		public final ResourceLocation texture = IronPath.id("textures/equipment/" + name().toLowerCase() + ".png");
		private RenderType type;

		RenderType type() {
			if (type == null) type = RenderType.entityCutoutNoCull(texture);
			return type;
		}
	}

	private static final class Buf {
		float[] data = new float[256];
		int size;

		void add(float... v) {
			if (size + v.length > data.length) data = java.util.Arrays.copyOf(data, Math.max(data.length * 2, size + v.length));
			System.arraycopy(v, 0, data, size, v.length);
			size += v.length;
		}
	}

	/** Texels per model pixel divided by the texture size: every material tile is 32 texels, two per pixel. */
	private static final float UV = 1f / 16f;
	private final Map<Mat, Buf> quads = new EnumMap<>(Mat.class);
	private final Deque<Matrix4f> stack = new ArrayDeque<>();
	private Matrix4f tf = new Matrix4f();
	private final Vector3f tmp = new Vector3f();

	public Mesh push() {
		stack.push(new Matrix4f(tf));
		return this;
	}

	public Mesh pop() {
		tf = stack.pop();
		return this;
	}

	public Mesh move(float x, float y, float z) {
		tf.translate(x, y, z);
		return this;
	}

	public Mesh rotX(float degrees) {
		tf.rotateX((float) Math.toRadians(degrees));
		return this;
	}

	public Mesh rotY(float degrees) {
		tf.rotateY((float) Math.toRadians(degrees));
		return this;
	}

	public Mesh rotZ(float degrees) {
		tf.rotateZ((float) Math.toRadians(degrees));
		return this;
	}

	private void vertex(Buf b, float x, float y, float z, float u, float v, float nx, float ny, float nz) {
		tf.transformPosition(x, y, z, tmp);
		float px = tmp.x, py = tmp.y, pz = tmp.z;
		tf.transformDirection(nx, ny, nz, tmp).normalize();
		b.add(px, py, pz, u, v, tmp.x, tmp.y, tmp.z);
	}

	private Buf buf(Mat m) {
		return quads.computeIfAbsent(m, k -> new Buf());
	}

	public Mesh box(Mat m, float x0, float y0, float z0, float x1, float y1, float z1) {
		Buf b = buf(m);
		if (x0 > x1) { float t = x0; x0 = x1; x1 = t; }
		if (y0 > y1) { float t = y0; y0 = y1; y1 = t; }
		if (z0 > z1) { float t = z0; z0 = z1; z1 = t; }
		// +Z / -Z
		vertex(b, x0, y0, z1, x0 * UV, -y0 * UV, 0, 0, 1);
		vertex(b, x1, y0, z1, x1 * UV, -y0 * UV, 0, 0, 1);
		vertex(b, x1, y1, z1, x1 * UV, -y1 * UV, 0, 0, 1);
		vertex(b, x0, y1, z1, x0 * UV, -y1 * UV, 0, 0, 1);
		vertex(b, x1, y0, z0, -x1 * UV, -y0 * UV, 0, 0, -1);
		vertex(b, x0, y0, z0, -x0 * UV, -y0 * UV, 0, 0, -1);
		vertex(b, x0, y1, z0, -x0 * UV, -y1 * UV, 0, 0, -1);
		vertex(b, x1, y1, z0, -x1 * UV, -y1 * UV, 0, 0, -1);
		// +X / -X
		vertex(b, x1, y0, z1, -z1 * UV, -y0 * UV, 1, 0, 0);
		vertex(b, x1, y0, z0, -z0 * UV, -y0 * UV, 1, 0, 0);
		vertex(b, x1, y1, z0, -z0 * UV, -y1 * UV, 1, 0, 0);
		vertex(b, x1, y1, z1, -z1 * UV, -y1 * UV, 1, 0, 0);
		vertex(b, x0, y0, z0, z0 * UV, -y0 * UV, -1, 0, 0);
		vertex(b, x0, y0, z1, z1 * UV, -y0 * UV, -1, 0, 0);
		vertex(b, x0, y1, z1, z1 * UV, -y1 * UV, -1, 0, 0);
		vertex(b, x0, y1, z0, z0 * UV, -y1 * UV, -1, 0, 0);
		// +Y / -Y
		vertex(b, x0, y1, z1, x0 * UV, z1 * UV, 0, 1, 0);
		vertex(b, x1, y1, z1, x1 * UV, z1 * UV, 0, 1, 0);
		vertex(b, x1, y1, z0, x1 * UV, z0 * UV, 0, 1, 0);
		vertex(b, x0, y1, z0, x0 * UV, z0 * UV, 0, 1, 0);
		vertex(b, x0, y0, z0, x0 * UV, z0 * UV, 0, -1, 0);
		vertex(b, x1, y0, z0, x1 * UV, z0 * UV, 0, -1, 0);
		vertex(b, x1, y0, z1, x1 * UV, z1 * UV, 0, -1, 0);
		vertex(b, x0, y0, z1, x0 * UV, z1 * UV, 0, -1, 0);
		return this;
	}

	/** Cylinder along X centred on (cx, cy, cz). With {@code face} the caps show the whole texture once. */
	public Mesh cylX(Mat m, float cx, float cy, float cz, float r, float len, int segments, boolean face) {
		Buf b = buf(m);
		float x0 = cx - len / 2f, x1 = cx + len / 2f;
		float circumference = (float) (2 * Math.PI * r);
		for (int i = 0; i < segments; i++) {
			double a0 = 2 * Math.PI * i / segments, a1 = 2 * Math.PI * (i + 1) / segments;
			float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
			float y0 = cy + r * c0, z0 = cz + r * s0, y1 = cy + r * c1, z1 = cz + r * s1;
			float v0, v1, ua, ub;
			if (face) {
				ua = 0.47f; ub = 0.53f; v0 = 0.015f; v1 = 0.04f;
			} else {
				ua = x0 * UV; ub = x1 * UV;
				v0 = circumference * i / segments * UV;
				v1 = circumference * (i + 1) / segments * UV;
			}
			vertex(b, x0, y0, z0, ua, v0, 0, c0, s0);
			vertex(b, x1, y0, z0, ub, v0, 0, c0, s0);
			vertex(b, x1, y1, z1, ub, v1, 0, c1, s1);
			vertex(b, x0, y1, z1, ua, v1, 0, c1, s1);
			for (int side = 0; side < 2; side++) {
				float x = side == 0 ? x0 : x1, n = side == 0 ? -1 : 1;
				float u0, w0, u1, w1, uc, wc;
				if (face) {
					uc = 0.5f; wc = 0.5f;
					u0 = 0.5f + 0.5f * s0 * n; w0 = 0.5f - 0.5f * c0;
					u1 = 0.5f + 0.5f * s1 * n; w1 = 0.5f - 0.5f * c1;
				} else {
					uc = cz * UV; wc = -cy * UV;
					u0 = z0 * UV; w0 = -y0 * UV; u1 = z1 * UV; w1 = -y1 * UV;
				}
				vertex(b, x, cy, cz, uc, wc, n, 0, 0);
				vertex(b, x, y0, z0, u0, w0, n, 0, 0);
				vertex(b, x, y1, z1, u1, w1, n, 0, 0);
				vertex(b, x, y1, z1, u1, w1, n, 0, 0);
			}
		}
		return this;
	}

	public Mesh cylX(Mat m, float cx, float cy, float cz, float r, float len) {
		return cylX(m, cx, cy, cz, r, len, 12, false);
	}

	public Mesh cylY(Mat m, float cx, float cy, float cz, float r, float len) {
		push().move(cx, cy, cz).rotZ(90).cylX(m, 0, 0, 0, r, len, 12, false);
		return pop();
	}

	public Mesh cylZ(Mat m, float cx, float cy, float cz, float r, float len) {
		push().move(cx, cy, cz).rotY(-90).cylX(m, 0, 0, 0, r, len, 12, false);
		return pop();
	}

	/** Square tube from one point to another. */
	public Mesh beam(Mat m, float ax, float ay, float az, float bx, float by, float bz, float half) {
		Vector3f d = new Vector3f(bx - ax, by - ay, bz - az);
		float len = d.length();
		if (len < 1e-4f) return this;
		d.div(len);
		push().move(ax, ay, az);
		tf.rotate(new org.joml.Quaternionf().rotationTo(new Vector3f(0, 1, 0), d));
		box(m, -half, 0, -half, half, len, half);
		return pop();
	}

	public void render(PoseStack ps, MultiBufferSource buffers, int light) {
		PoseStack.Pose pose = ps.last();
		for (Map.Entry<Mat, Buf> e : quads.entrySet()) {
			VertexConsumer vc = buffers.getBuffer(e.getKey().type());
			float[] a = e.getValue().data;
			int n = e.getValue().size;
			for (int i = 0; i < n; i += 8) {
				vc.addVertex(pose, a[i], a[i + 1], a[i + 2]).setColor(255, 255, 255, 255).setUv(a[i + 3], a[i + 4])
						.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, a[i + 5], a[i + 6], a[i + 7]);
			}
		}
	}
}
