package dev.ironpath.core;

import net.minecraft.nbt.CompoundTag;

/** Everything the mod remembers about one athlete. Also used, unsaved, for gym NPCs. */
public class AthleteData {
	public static final int MAX_LEVEL = 100;
	public static final String[] TIER_NAMES = {"Iron Path Open", "Regional Championship", "National Championship", "World Championship"};

	public final float[] xp = new float[Muscle.COUNT];
	/** Local muscle fatigue 0..1, recovers with time and sleep. */
	public final float[] soreness = new float[Muscle.COUNT];
	public long sorenessTick;
	/** Whole-body fatigue left over from the last set, recovers within about two minutes. */
	public float setFatigue;
	public long setTick;
	public final float[] bestE1rm = new float[Exercise.ALL.length];
	public final float[] bestSingle = new float[Exercise.ALL.length];
	public final float[] lastLoad = new float[Exercise.ALL.length];
	public int tier;
	public int medals;
	public float bestTotal;
	public int meets;
	public boolean champion;
	public long proteinUntil;
	public long chalkUntil;
	public long shakeDay = -1;
	public long programDay = -1;
	public final int[] programExercise = new int[3];
	public final int[] programSets = new int[3];
	public final int[] programReps = new int[3];
	public final int[] programDone = new int[3];
	public boolean programRewarded;
	public boolean welcomed;
	public int totalReps;

	public static float levelForXp(float xp) {
		return Math.min(MAX_LEVEL, (-23f + (float) Math.sqrt(529f + 8f * xp)) / 4f);
	}

	public static float xpForLevel(float level) {
		return 2f * level * level + 23f * level;
	}

	public float level(Muscle m) {
		return levelForXp(xp[m.ordinal()]);
	}

	public void setLevel(Muscle m, float level) {
		xp[m.ordinal()] = xpForLevel(Math.max(0, Math.min(MAX_LEVEL, level)));
	}

	public float[] levels() {
		float[] out = new float[Muscle.COUNT];
		for (int i = 0; i < out.length; i++) out[i] = levelForXp(xp[i]);
		return out;
	}

	public float bodyMass() {
		float sum = 0;
		for (float v : xp) sum += levelForXp(v);
		return 70f + 0.03f * sum;
	}

	public float effectiveLevel(Exercise ex) {
		float sum = 0;
		for (int i = 0; i < Muscle.COUNT; i++) sum += ex.weights[i] * levelForXp(xp[i]);
		return sum / ex.weightSum;
	}

	public float sorenessFor(Exercise ex) {
		float sum = 0;
		for (int i = 0; i < Muscle.COUNT; i++) sum += ex.weights[i] * soreness[i];
		return sum / ex.weightSum;
	}

	/** Rested one-rep max in kg of total moved load. */
	public float freshMax(Exercise ex) {
		// Bodyweight lifts scale more slowly: the athlete also gets heavier.
		float gain = ex.kind == Exercise.LoadKind.BODYWEIGHT ? 0.018f : 0.065f;
		return ex.base * (1f + gain * effectiveLevel(ex));
	}

	/** One-rep max right now, reduced by sore muscles. */
	public float currentMax(Exercise ex) {
		return freshMax(ex) * (1f - 0.25f * sorenessFor(ex));
	}

	/** Total kilograms moved for a selected load, including body mass where it applies. */
	public float movedLoad(Exercise ex, float selected) {
		return bodyMass() * ex.bodyweightShare() + selected;
	}

	/** Selected load that corresponds to a fraction of the current max. */
	public float loadForFraction(Exercise ex, float fraction) {
		return ex.clampLoad(currentMax(ex) * fraction - bodyMass() * ex.bodyweightShare());
	}

	public static int repsPossible(float fraction) {
		if (fraction > 1.03f) return 0;
		return Math.max(1, (int) (30f * (1.03f / Math.max(0.05f, fraction) - 1f)));
	}

	public void recover(long now) {
		if (sorenessTick == 0 || now < sorenessTick) sorenessTick = now;
		float dt = (now - sorenessTick) / 14000f;
		if (dt > 0) {
			for (int i = 0; i < soreness.length; i++) soreness[i] = Math.max(0, soreness[i] - dt);
			sorenessTick = now;
		}
	}

	public float setFatigueAt(long now) {
		long dt = Math.max(0, now - setTick);
		return setFatigue * (float) Math.exp(-dt / 600.0);
	}

	public void sleepRecover() {
		java.util.Arrays.fill(soreness, 0f);
		setFatigue = 0;
	}

	public void sleepRecoverSetOnly() {
		setFatigue = 0;
	}

	public boolean hasProgram(long day) {
		return programDay == day && programSets[0] > 0;
	}

	public boolean programComplete() {
		for (int i = 0; i < 3; i++) if (programDone[i] < programSets[i]) return false;
		return true;
	}

	public float total() {
		return bestSingle[Exercise.SQUAT.ordinal()] + bestSingle[Exercise.BENCH_PRESS.ordinal()]
				+ bestSingle[Exercise.DEADLIFT.ordinal()];
	}

	/** DOTS coefficient points for a total at a body mass (men's coefficients). */
	public static float dots(float total, float bodyMass) {
		double x = Math.max(40, Math.min(210, bodyMass));
		double d = -0.000001093 * x * x * x * x + 0.0007391293 * x * x * x - 0.1918759221 * x * x
				+ 24.0900756 * x - 307.75076;
		return (float) (total * 500.0 / d);
	}

	public CompoundTag toNbt() {
		CompoundTag t = new CompoundTag();
		putFloats(t, "xp", xp);
		putFloats(t, "sore", soreness);
		t.putLong("soreTick", sorenessTick);
		t.putFloat("setFatigue", setFatigue);
		t.putLong("setTick", setTick);
		putFloats(t, "e1rm", bestE1rm);
		putFloats(t, "single", bestSingle);
		putFloats(t, "lastLoad", lastLoad);
		t.putInt("tier", tier);
		t.putInt("medals", medals);
		t.putFloat("bestTotal", bestTotal);
		t.putInt("meets", meets);
		t.putBoolean("champion", champion);
		t.putLong("protein", proteinUntil);
		t.putLong("chalk", chalkUntil);
		t.putLong("shakeDay", shakeDay);
		t.putLong("programDay", programDay);
		t.putIntArray("programEx", programExercise);
		t.putIntArray("programSets", programSets);
		t.putIntArray("programReps", programReps);
		t.putIntArray("programDone", programDone);
		t.putBoolean("programRewarded", programRewarded);
		t.putBoolean("welcomed", welcomed);
		t.putInt("totalReps", totalReps);
		return t;
	}

	public static AthleteData fromNbt(CompoundTag t) {
		AthleteData d = new AthleteData();
		getFloats(t, "xp", d.xp);
		getFloats(t, "sore", d.soreness);
		d.sorenessTick = t.getLong("soreTick");
		d.setFatigue = t.getFloat("setFatigue");
		d.setTick = t.getLong("setTick");
		getFloats(t, "e1rm", d.bestE1rm);
		getFloats(t, "single", d.bestSingle);
		getFloats(t, "lastLoad", d.lastLoad);
		d.tier = t.getInt("tier");
		d.medals = t.getInt("medals");
		d.bestTotal = t.getFloat("bestTotal");
		d.meets = t.getInt("meets");
		d.champion = t.getBoolean("champion");
		d.proteinUntil = t.getLong("protein");
		d.chalkUntil = t.getLong("chalk");
		d.shakeDay = t.contains("shakeDay") ? t.getLong("shakeDay") : -1;
		d.programDay = t.contains("programDay") ? t.getLong("programDay") : -1;
		getInts(t, "programEx", d.programExercise);
		getInts(t, "programSets", d.programSets);
		getInts(t, "programReps", d.programReps);
		getInts(t, "programDone", d.programDone);
		d.programRewarded = t.getBoolean("programRewarded");
		d.welcomed = t.getBoolean("welcomed");
		d.totalReps = t.getInt("totalReps");
		return d;
	}

	private static void putFloats(CompoundTag t, String key, float[] values) {
		int[] bits = new int[values.length];
		for (int i = 0; i < bits.length; i++) bits[i] = Float.floatToIntBits(values[i]);
		t.putIntArray(key, bits);
	}

	private static void getFloats(CompoundTag t, String key, float[] out) {
		int[] bits = t.getIntArray(key);
		for (int i = 0; i < Math.min(bits.length, out.length); i++) out[i] = Float.intBitsToFloat(bits[i]);
	}

	private static void getInts(CompoundTag t, String key, int[] out) {
		int[] in = t.getIntArray(key);
		System.arraycopy(in, 0, out, 0, Math.min(in.length, out.length));
	}
}
