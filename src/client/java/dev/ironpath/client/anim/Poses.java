package dev.ironpath.client.anim;

import dev.ironpath.core.Exercise;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * Movement patterns for every exercise, parameterised by bar position p (0 stretched, 1 lockout).
 *
 * <p>Each pattern follows how the lift is actually performed: the squat and deadlift keep the bar over the
 * mid-foot, the bench press travels from sternum to shoulders, pulls keep the arms long until the hips open.
 */
public final class Poses {
	private static final float RAD = (float) (Math.PI / 180.0);
	private static final float ARM = 8.9f;
	public static final float PULL_BAR_Y = 35f, PULL_BAR_Z = -5f, DIP_BAR_Y = 20.6f, DIP_Z = 5f;
	public static final float DUMBBELL_STAND = -14f;

	private Poses() { }

	private static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	private static float smooth(float t) {
		return t * t * (3f - 2f * t);
	}

	public static Pose exercise(Exercise ex, float p, Physique ph, float balance, float strain, float time) {
		Pose pose = new Pose();
		p = Mth.clamp(p, 0f, 1f);
		float sx = ph.shoulderX();
		float stance = Math.max(2.6f, ph.hipX() + 0.4f);
		switch (ex) {
			case SQUAT -> {
				float d = 1f - p;
				pose.lean = lerp(6f, 43f, d) * RAD;
				float by = 10.6f, bz = -2f * ph.chestDepth - 0.6f;
				float barZ = lerp(-0.4f, 1.2f, d);
				pose.hip.set(0, lerp(11.85f, 5.3f, d), barZ - (by * Mth.sin(pose.lean) + bz * Mth.cos(pose.lean)));
				feet(pose, Math.max(3.7f, stance + 0.8f), 0);
				pose.kneeL.set(0.45f, 0.15f, 1f);
				pose.kneeR.set(-0.45f, 0.15f, 1f);
				fitLegs(pose, ph);
				Vector3f bar = pose.torsoPoint(0, by, bz);
				pose.hands(0, bar.y, bar.z, 7.6f);
				pose.poleL.set(0.15f, -1f, -0.6f);
				pose.poleR.set(-0.15f, -1f, -0.6f);
				pose.headPitch = -pose.lean * 0.7f;
			}
			case OVERHEAD_PRESS -> {
				pose.lean = (-3f - 4f * Mth.sin(Mth.PI * p)) * RAD;
				feet(pose, stance + 0.5f, 0);
				fitLegs(pose, ph);
				pose.hands(0, lerp(22f, 29.2f, p), 4.6f + (ph.chestDepth - 1f) - 0.4f * p, 6.9f);
				pose.poleL.set(0.55f, -1f, 0.25f);
				pose.poleR.set(-0.55f, -1f, 0.25f);
				pose.headPitch = -5f * Mth.sin(Mth.PI * p) * RAD;
			}
			case BENCH_PRESS, CLOSE_GRIP_BENCH -> {
				boolean close = ex == Exercise.CLOSE_GRIP_BENCH;
				pose.hipRot.rotationX(-90f * RAD);
				pose.hip.set(0, 7f + 2f * ph.chestDepth, 4f);
				float chest = pose.hip.y + 2f * ph.chestDepth + 0.55f;
				float top = pose.hip.y + 8.5f;
				float touchZ = close ? -2.4f : -3f;
				pose.hands(0, lerp(chest, top, p), lerp(touchZ, -6f, smooth(p)), close ? 4.7f : Math.max(8.5f, sx + 2.2f));
				if (close) {
					pose.poleL.set(0.25f, -1f, 0.9f);
					pose.poleR.set(-0.25f, -1f, 0.9f);
				} else {
					pose.poleL.set(0.9f, -1f, 0.45f);
					pose.poleR.set(-0.9f, -1f, 0.45f);
				}
				pose.footL.set(5f, 0, 10f);
				pose.footR.set(-5f, 0, 10f);
				pose.kneeL.set(0.4f, 1f, 0.5f);
				pose.kneeR.set(-0.4f, 1f, 0.5f);
			}
			case DEADLIFT, ROMANIAN_DEADLIFT -> {
				float barZ = 2f * ph.thigh + 1.3f;
				float barY;
				if (ex == Exercise.DEADLIFT) {
					float q = 1f - (float) Math.pow(1f - p, 1.6);
					barY = lerp(4.15f, 13.3f, p);
					pose.hip.set(0, lerp(8.3f, 11.85f, q), lerp(-4.8f, -0.2f, p));
				} else {
					barY = lerp(6.8f, 13.3f, p);
					barZ -= 0.4f * (1f - p);
					pose.hip.set(0, lerp(10.4f, 11.85f, p), lerp(-5.2f, -0.2f, p));
				}
				feet(pose, stance, 0);
				fitLegs(pose, ph);
				float grip = Math.max(sx - 0.2f, stance + 2f * ph.shin + 1.9f);
				pose.lean = hangLean(pose, sx, grip, barY, barZ);
				pose.hands(0, barY, barZ, grip);
				pose.poleL.set(0.3f, 0, -1f);
				pose.poleR.set(-0.3f, 0, -1f);
				pose.kneeL.set(0.25f, 0, 1f);
				pose.kneeR.set(-0.25f, 0, 1f);
				pose.headPitch = -pose.lean * 0.55f;
			}
			case BARBELL_ROW -> {
				pose.hip.set(0, 10.2f, -4.4f);
				pose.lean = 58f * RAD;
				feet(pose, stance, 0);
				fitLegs(pose, ph);
				Vector3f shoulder = pose.torsoPoint(0, 10, 0);
				Vector3f chest = pose.torsoPoint(0, 6.5f, 2f * ph.chestDepth + 0.7f);
				pose.hands(0, lerp(shoulder.y - 8.85f, chest.y, p), lerp(shoulder.z + 0.3f, chest.z, p), Math.max(6.6f, sx + 0.4f));
				pose.poleL.set(0.35f, 1f, -0.5f);
				pose.poleR.set(-0.35f, 1f, -0.5f);
				pose.headPitch = -pose.lean * 0.5f;
			}
			case BARBELL_CURL, DUMBBELL_CURL, HAMMER_CURL -> {
				boolean barbell = ex == Exercise.BARBELL_CURL;
				if (!barbell) pose.hip.z = DUMBBELL_STAND;
				feet(pose, stance, pose.hip.z);
				fitLegs(pose, ph);
				pose.lean = (-2f - 3f * p) * RAD;
				Vector3f shoulder = pose.torsoPoint(0, 10, 0);
				float angle = lerp(8f, 138f, p) * RAD;
				float y = shoulder.y - 4f - 5f * Mth.cos(angle);
				float z = shoulder.z - 0.2f + 0.8f * p + 5f * Mth.sin(angle) + (ph.chestDepth - 1f) * p;
				float grip = barbell ? sx + 0.2f : sx + 0.5f;
				pose.hands(0, y, z, grip);
				pose.hasBar = barbell;
				pose.poleL.set(0.1f, -0.2f, -1f);
				pose.poleR.set(-0.1f, -0.2f, -1f);
				pose.dumbbellAlongForearm = ex == Exercise.HAMMER_CURL;
			}
			case PULL_UP, CHIN_UP, LEG_RAISE -> {
				float grip = ex == Exercise.CHIN_UP ? 5.2f : 8f;
				float reach = (float) Math.sqrt(ARM * ARM - (grip - sx) * (grip - sx) - 4.7f * 4.7f);
				float hang = PULL_BAR_Y - reach - 10f;
				pose.hip.z = PULL_BAR_Z - 4.7f;
				pose.hands(0, PULL_BAR_Y, PULL_BAR_Z, grip);
				pose.hasBar = false;
				float hx = ph.hipX();
				if (ex == Exercise.LEG_RAISE) {
					pose.hip.y = hang;
					pose.lean = -8f * p * RAD;
					float a = 95f * p * RAD;
					pose.footL.set(hx, hang - 11.9f * Mth.cos(a), pose.hip.z + 11.9f * Mth.sin(a));
					pose.footR.set(-hx, pose.footL.y, pose.footL.z);
					pose.kneeL.set(0, Mth.sin(a) + 0.05f, Mth.cos(a));
					pose.kneeR.set(pose.kneeL);
					pose.poleL.set(1f, -0.8f, -0.3f);
					pose.poleR.set(-1f, -0.8f, -0.3f);
				} else {
					pose.hip.y = lerp(hang, PULL_BAR_Y - 11.2f, p);
					pose.lean = -10f * p * RAD;
					pose.footL.set(hx + 0.2f, pose.hip.y - 11.3f, pose.hip.z - 2.4f);
					pose.footR.set(-hx - 0.2f, pose.footL.y, pose.footL.z);
					if (ex == Exercise.CHIN_UP) {
						pose.poleL.set(0.2f, -1f, 0.25f);
						pose.poleR.set(-0.2f, -1f, 0.25f);
					} else {
						pose.poleL.set(1f, -0.8f, -0.3f);
						pose.poleR.set(-1f, -0.8f, -0.3f);
					}
				}
				pose.headPitch = -12f * (1f - p) * RAD;
			}
			case DIP -> {
				pose.lean = lerp(18f, 5f, p) * RAD;
				pose.hip.set(0, lerp(16.5f, 19.4f, p), lerp(3.1f, 4.2f, p));
				pose.hands(0, DIP_BAR_Y, DIP_Z, 7f);
				pose.hasBar = false;
				pose.poleL.set(0.25f, 0.1f, -1f);
				pose.poleR.set(-0.25f, 0.1f, -1f);
				pose.footL.set(ph.hipX(), pose.hip.y - 7.5f, pose.hip.z - 6.5f);
				pose.footR.set(-ph.hipX(), pose.footL.y, pose.footL.z);
				pose.kneeL.set(0, -0.3f, 1f);
				pose.kneeR.set(0, -0.3f, 1f);
				pose.headPitch = -pose.lean * 0.6f;
			}
			case LATERAL_RAISE -> {
				pose.hip.z = DUMBBELL_STAND;
				feet(pose, stance, pose.hip.z);
				fitLegs(pose, ph);
				pose.lean = 4f * RAD;
				Vector3f shoulder = pose.torsoPoint(0, 10, 0);
				float a = lerp(7f, 86f, p) * RAD;
				pose.handL = new Vector3f(sx + 8.7f * Mth.sin(a), shoulder.y - 8.7f * Mth.cos(a), shoulder.z + 1.1f);
				pose.handR = new Vector3f(-pose.handL.x, pose.handL.y, pose.handL.z);
				pose.poleL.set(0, 0.2f, -1f);
				pose.poleR.set(0, 0.2f, -1f);
				pose.dumbbellAlongForearm = true;
			}
			case DUMBBELL_PRESS -> {
				pose.hip.z = DUMBBELL_STAND;
				feet(pose, stance + 0.4f, pose.hip.z);
				fitLegs(pose, ph);
				pose.lean = -3f * RAD;
				Vector3f shoulder = pose.torsoPoint(0, 10, 0);
				pose.handL = new Vector3f(sx + lerp(2.4f, 1.3f, p), shoulder.y + lerp(0.8f, 8.6f, p), shoulder.z + lerp(1.3f, 0.6f, p));
				pose.handR = new Vector3f(-pose.handL.x, pose.handL.y, pose.handL.z);
				pose.poleL.set(1f, -0.6f, 0.15f);
				pose.poleR.set(-1f, -0.6f, 0.15f);
			}
			case TRICEPS_PUSHDOWN -> {
				pose.hip.z = -3f;
				feet(pose, stance, -3f);
				fitLegs(pose, ph);
				pose.lean = 10f * RAD;
				Vector3f shoulder = pose.torsoPoint(0, 10, 0);
				float a = lerp(118f, 6f, p) * RAD;
				pose.hands(0, shoulder.y - 3.9f - 5f * Mth.cos(a), shoulder.z + 0.4f + 5f * Mth.sin(a), 3.5f);
				pose.poleL.set(0.4f, -0.2f, -1f);
				pose.poleR.set(-0.4f, -0.2f, -1f);
				pose.headPitch = 4f * RAD;
			}
			case LAT_PULLDOWN -> {
				pose.hip.set(0, 9.2f, -3f);
				pose.lean = (-8f - 10f * p) * RAD;
				pose.footL.set(3f, 0, 3.5f);
				pose.footR.set(-3f, 0, 3.5f);
				pose.kneeL.set(0.2f, 1f, 0.3f);
				pose.kneeR.set(-0.2f, 1f, 0.3f);
				pose.hands(0, lerp(26.3f, 19.7f, p), lerp(-0.6f, -1.6f + (ph.chestDepth - 1f) * 2f, p), Math.max(9f, sx + 2.6f));
				pose.poleL.set(0.7f, -1f, -0.4f);
				pose.poleR.set(-0.7f, -1f, -0.4f);
				pose.headPitch = -6f * RAD;
			}
		}
		if (pose.hasBar) {
			pose.barRoll = balance * 0.07f;
			float tremble = Mth.sin(time * 2.6f) * 0.07f * strain;
			pose.bar.y += tremble;
			float tilt = Mth.sin(pose.barRoll);
			pose.handL.y += tremble + pose.handL.x * tilt;
			pose.handR.y += tremble + pose.handR.x * tilt;
		} else if (ex.kind == Exercise.LoadKind.DUMBBELL) {
			float tremble = Mth.sin(time * 2.6f) * 0.07f * strain;
			pose.handL.y += balance * 0.35f + tremble;
			pose.handR.y -= balance * 0.35f - tremble;
		}
		pose.hip.x += balance * 0.35f;
		return pose;
	}

	private static void feet(Pose pose, float half, float z) {
		pose.footL.set(half, 0, z);
		pose.footR.set(-half, 0, z);
	}

	/** Lowers the hips just enough that both planted feet stay within reach of the legs. */
	private static void fitLegs(Pose pose, Physique ph) {
		float dx = pose.footL.x - ph.hipX();
		float dz = pose.footL.z - pose.hip.z;
		float max = (float) Math.sqrt(Math.max(1f, 11.95f * 11.95f - dx * dx - dz * dz)) + pose.footL.y;
		if (pose.hip.y > max) pose.hip.y = max;
	}

	/** Torso lean at which straight arms reach a bar at the given height and distance. */
	private static float hangLean(Pose pose, float sx, float grip, float barY, float barZ) {
		float lo = -8f * RAD, hi = 100f * RAD;
		for (int i = 0; i < 24; i++) {
			float mid = (lo + hi) / 2f;
			float y = pose.hip.y + 10f * Mth.cos(mid), z = pose.hip.z + 10f * Mth.sin(mid);
			float dist = (float) Math.sqrt((grip - sx) * (grip - sx) + (y - barY) * (y - barY) + (z - barZ) * (z - barZ));
			if (dist > ARM) lo = mid; else hi = mid;
		}
		return lo;
	}

	public static Pose standing(float time, float limbSwing, float swingAmount, float headYaw, float headPitch) {
		Pose pose = new Pose();
		float a = Mth.clamp(swingAmount, 0f, 1f);
		float phase = limbSwing * 0.6662f;
		float breathe = Mth.sin(time * 0.08f);
		pose.hip.y = 11.85f - 0.25f * a + 0.12f * a * Mth.cos(phase * 2f);
		pose.lean = 3f * a * RAD;
		float s = Mth.sin(phase), c = Mth.cos(phase);
		pose.footL.set(2.2f, Math.max(0f, c) * 1.7f * a, s * 4.2f * a);
		pose.footR.set(-2.2f, Math.max(0f, -c) * 1.7f * a, -s * 4.2f * a);
		Vector3f shoulder = pose.torsoPoint(0, 10, 0);
		float sx = 6f;
		pose.handL = new Vector3f(sx + 0.9f + 0.1f * breathe, shoulder.y - 8.75f, shoulder.z + 0.7f - s * 3.4f * a);
		pose.handR = new Vector3f(-sx - 0.9f - 0.1f * breathe, shoulder.y - 8.75f, shoulder.z + 0.7f + s * 3.4f * a);
		pose.headYaw = headYaw;
		pose.headPitch = headPitch;
		return pose;
	}

	public static Pose sitting(float time, float headYaw, float headPitch) {
		Pose pose = new Pose();
		pose.hip.set(0, 2.2f, -1f);
		pose.lean = 4f * RAD;
		pose.footL.set(2.2f, -8.3f, 4.4f);
		pose.footR.set(-2.2f, -8.3f, 4.4f);
		pose.kneeL.set(0, 1f, 0.4f);
		pose.kneeR.set(0, 1f, 0.4f);
		pose.handL = new Vector3f(3.6f, 5f, 2.3f);
		pose.handR = new Vector3f(-3.6f, 5f, 2.3f);
		pose.poleL.set(1f, 0, -0.8f);
		pose.poleR.set(-1f, 0, -0.8f);
		pose.headYaw = headYaw;
		pose.headPitch = headPitch;
		return pose;
	}
}
