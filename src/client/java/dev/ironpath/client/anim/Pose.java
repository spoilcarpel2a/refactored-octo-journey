package dev.ironpath.client.anim;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A body position described the way a coach would: where the hips are, how far the torso leans, and where
 * hands and feet are planted. Joint angles follow from inverse kinematics. Units are rig pixels in station
 * space (x to the athlete's left, y up from the floor, z forward).
 */
public final class Pose {
	public final Vector3f hip = new Vector3f(0, 11.85f, 0);
	public final Quaternionf hipRot = new Quaternionf();
	/** Forward lean of the torso in radians. */
	public float lean;
	public float headPitch, headYaw;
	public Vector3f handL, handR;
	public final Vector3f poleL = new Vector3f(0.25f, 0, -1), poleR = new Vector3f(-0.25f, 0, -1);
	public final Vector3f footL = new Vector3f(2.2f, 0, 0), footR = new Vector3f(-2.2f, 0, 0);
	public final Vector3f kneeL = new Vector3f(0.1f, 0, 1), kneeR = new Vector3f(-0.1f, 0, 1);
	/** Centre of the bar or cable attachment, when the exercise has one. */
	public final Vector3f bar = new Vector3f();
	public boolean hasBar;
	public float barRoll;
	public boolean dumbbellAlongForearm;

	public Vector3f torsoPoint(float x, float y, float z) {
		Vector3f v = new Vector3f(x, y, z).rotateX(lean);
		hipRot.transform(v);
		return v.add(hip);
	}

	public void hands(float x, float y, float z, float halfGrip) {
		bar.set(x, y, z);
		hasBar = true;
		handL = new Vector3f(x + halfGrip, y, z);
		handR = new Vector3f(x - halfGrip, y, z);
	}
}
