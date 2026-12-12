package dev.ironpath.client.anim;

import dev.ironpath.core.Muscle;

/** Body proportions derived from muscle levels. Every value is a girth multiplier, 1.0 being untrained. */
public final class Physique {
	public static final Physique BASE = of(new float[Muscle.COUNT]);

	public float deltoid, arm, forearm, chestWidth, chestDepth, waistWidth, waistDepth, glute, thigh, shin;

	public static Physique of(float[] levels) {
		float chest = lv(levels, Muscle.CHEST), back = lv(levels, Muscle.BACK), shoulders = lv(levels, Muscle.SHOULDERS);
		float biceps = lv(levels, Muscle.BICEPS), triceps = lv(levels, Muscle.TRICEPS), forearms = lv(levels, Muscle.FOREARMS);
		float core = lv(levels, Muscle.CORE), quads = lv(levels, Muscle.QUADS), hams = lv(levels, Muscle.HAMSTRINGS);
		float glutes = lv(levels, Muscle.GLUTES);
		Physique p = new Physique();
		p.arm = 1f + 0.55f * (biceps + triceps) / 2f;
		p.deltoid = Math.max(p.arm, 1f + 0.6f * shoulders);
		p.forearm = 1f + 0.38f * forearms + 0.08f * (biceps + triceps) / 2f;
		p.chestWidth = 1f + 0.26f * (chest + back + shoulders) / 3f;
		p.chestDepth = 1f + 0.5f * (chest + back) / 2f;
		p.waistWidth = 1f + 0.08f * core + 0.06f * back;
		p.waistDepth = 1f + 0.18f * core + 0.06f * chest;
		p.glute = 1f + 0.5f * glutes;
		p.thigh = 1f + 0.45f * (quads * 0.6f + hams * 0.4f);
		p.shin = 1f + 0.26f * (quads + hams) / 2f;
		return p;
	}

	private static float lv(float[] levels, Muscle m) {
		return Math.max(0f, Math.min(1f, levels[m.ordinal()] / 100f));
	}

	/** Distance of the shoulder joint from the spine. */
	public float shoulderX() {
		return 4f * chestWidth + 2f;
	}

	public float hipX() {
		return Math.max(2f, 2f * thigh - 0.1f);
	}
}
