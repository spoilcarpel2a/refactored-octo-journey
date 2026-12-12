package dev.ironpath.core;

import static dev.ironpath.core.Muscle.*;

public enum Exercise {
	SQUAT("Back Squat", StationType.RACK, LoadKind.BARBELL, 45f, true, 0.25f, 1.0f,
			"Break at hips and knees together, sink below parallel, drive up through mid-foot.",
			QUADS, 1f, GLUTES, .8f, HAMSTRINGS, .35f, CORE, .4f, BACK, .2f),
	OVERHEAD_PRESS("Overhead Press", StationType.RACK, LoadKind.BARBELL, 22.5f, false, 0.35f, 0.9f,
			"Squeeze glutes, press in a straight line and lock out overhead.",
			SHOULDERS, 1f, TRICEPS, .6f, CORE, .3f, CHEST, .15f),
	BENCH_PRESS("Bench Press", StationType.BENCH, LoadKind.BARBELL, 32.5f, true, 0.3f, 0.8f,
			"Lower to the sternum with tucked elbows, press back toward the rack.",
			CHEST, 1f, TRICEPS, .6f, SHOULDERS, .5f),
	CLOSE_GRIP_BENCH("Close-Grip Bench", StationType.BENCH, LoadKind.BARBELL, 28f, true, 0.55f, 0.8f,
			"Shoulder-width grip, elbows close to the ribs. Triceps finish the lockout.",
			TRICEPS, 1f, CHEST, .7f, SHOULDERS, .4f),
	DEADLIFT("Deadlift", StationType.PLATFORM, LoadKind.BARBELL, 60f, false, 0.12f, 0.6f,
			"Bar over mid-foot, flat back, push the floor away and stand tall.",
			GLUTES, 1f, HAMSTRINGS, .8f, BACK, .8f, QUADS, .4f, FOREARMS, .4f, CORE, .4f),
	ROMANIAN_DEADLIFT("Romanian Deadlift", StationType.PLATFORM, LoadKind.BARBELL, 50f, true, 0.2f, 0.6f,
			"Soft knees, push the hips back and keep the bar close to the legs.",
			HAMSTRINGS, 1f, GLUTES, .8f, BACK, .4f, FOREARMS, .3f),
	BARBELL_ROW("Bent-Over Row", StationType.PLATFORM, LoadKind.BARBELL, 32.5f, false, 0.85f, 0.5f,
			"Hold the hinge, pull the bar to the lower chest, elbows drive back.",
			BACK, 1f, BICEPS, .5f, FOREARMS, .3f, CORE, .2f, SHOULDERS, .2f),
	BARBELL_CURL("Barbell Curl", StationType.PLATFORM, LoadKind.BARBELL, 20f, false, 0.5f, 0.5f,
			"Elbows pinned to your sides. No swinging.",
			BICEPS, 1f, FOREARMS, .4f),
	PULL_UP("Pull-Up", StationType.TOWER, LoadKind.BODYWEIGHT, 72f, false, 0.9f, 0.5f,
			"Dead hang to chin over the bar. Pull the elbows down to your ribs.",
			BACK, 1f, BICEPS, .6f, FOREARMS, .3f, CORE, .15f),
	CHIN_UP("Chin-Up", StationType.TOWER, LoadKind.BODYWEIGHT, 75f, false, 0.9f, 0.5f,
			"Underhand shoulder-width grip. More biceps than the pull-up.",
			BACK, .8f, BICEPS, .9f, FOREARMS, .3f),
	DIP("Dip", StationType.TOWER, LoadKind.BODYWEIGHT, 78f, true, 0.15f, 0.5f,
			"Lean in slightly, lower until the shoulders reach elbow height, press to lockout.",
			TRICEPS, 1f, CHEST, .8f, SHOULDERS, .5f),
	LEG_RAISE("Hanging Leg Raise", StationType.TOWER, LoadKind.BODYWEIGHT, 31f, false, 0.9f, 0.6f,
			"Raise straight legs to hip height without swinging.",
			CORE, 1f, FOREARMS, .2f),
	DUMBBELL_CURL("Dumbbell Curl", StationType.DUMBBELLS, LoadKind.DUMBBELL, 9f, false, 0.5f, 0.6f,
			"Palms up, full stretch at the bottom, squeeze at the top.",
			BICEPS, 1f, FOREARMS, .3f),
	HAMMER_CURL("Hammer Curl", StationType.DUMBBELLS, LoadKind.DUMBBELL, 10f, false, 0.5f, 0.6f,
			"Neutral grip. Builds the forearms and the outer arm.",
			FOREARMS, .8f, BICEPS, .7f),
	LATERAL_RAISE("Lateral Raise", StationType.DUMBBELLS, LoadKind.DUMBBELL, 6f, false, 0.95f, 0.6f,
			"Lead with the elbows and stop at shoulder height.",
			SHOULDERS, 1f),
	DUMBBELL_PRESS("Dumbbell Shoulder Press", StationType.DUMBBELLS, LoadKind.DUMBBELL, 11f, false, 0.3f, 1.0f,
			"Press both dumbbells overhead until the elbows lock.",
			SHOULDERS, 1f, TRICEPS, .5f),
	TRICEPS_PUSHDOWN("Triceps Pushdown", StationType.CABLE, LoadKind.STACK, 22.5f, false, 0.6f, 0.25f,
			"Elbows fixed at your sides, extend until the arms are straight.",
			TRICEPS, 1f),
	LAT_PULLDOWN("Lat Pulldown", StationType.LAT_MACHINE, LoadKind.STACK, 42.5f, false, 0.9f, 0.3f,
			"Pull the bar to the upper chest and control it back up.",
			BACK, 1f, BICEPS, .5f, FOREARMS, .2f);

	public enum LoadKind {
		BARBELL(20f, 500f, 2.5f),
		DUMBBELL(2f, 80f, 2f),
		BODYWEIGHT(0f, 150f, 2.5f),
		STACK(5f, 250f, 5f);

		public final float min, max, step;

		LoadKind(float min, float max, float step) {
			this.min = min;
			this.max = max;
			this.step = step;
		}
	}

	public static final Exercise[] ALL = values();

	public final String label;
	public final StationType station;
	public final LoadKind kind;
	/** One-rep max in kg of an untrained athlete. */
	public final float base;
	/** True when a rep starts from lockout (squat, bench), false when it starts from the stretched position. */
	public final boolean startTop;
	/** Range-of-motion fraction (0 bottom, 1 lockout) where the lift is hardest. */
	public final float sticking;
	public final float stability;
	public final String cue;
	public final float[] weights = new float[Muscle.COUNT];
	public final float weightSum;
	public final boolean competition;

	Exercise(String label, StationType station, LoadKind kind, float base, boolean startTop, float sticking,
			float stability, String cue, Object... muscles) {
		this.label = label;
		this.station = station;
		this.kind = kind;
		this.base = base;
		this.startTop = startTop;
		this.sticking = sticking;
		this.stability = stability;
		this.cue = cue;
		float sum = 0;
		for (int i = 0; i < muscles.length; i += 2) {
			float w = (Float) muscles[i + 1];
			weights[((Muscle) muscles[i]).ordinal()] = w;
			sum += w;
		}
		this.weightSum = sum;
		this.competition = label.equals("Back Squat") || label.equals("Bench Press") || label.equals("Deadlift");
	}

	/** Share of body mass moved in bodyweight lifts. */
	public float bodyweightShare() {
		if (kind != LoadKind.BODYWEIGHT) return 0f;
		return this == LEG_RAISE ? 0.35f : 0.95f;
	}

	/** Relative strength along the range of motion, 1.0 at the sticking point. */
	public float curve(float p) {
		float span = Math.max(sticking, 1f - sticking);
		float d = (p - sticking) / span;
		return 1f + 0.38f * d * d;
	}

	public float clampLoad(float load) {
		float stepped = Math.round(load / kind.step) * kind.step;
		return Math.max(kind.min, Math.min(kind.max, stepped));
	}

	public String describeLoad(float load) {
		String kg = fmt(load);
		return switch (kind) {
			case BARBELL, STACK -> kg + " kg";
			case DUMBBELL -> "2 x " + kg + " kg";
			case BODYWEIGHT -> load <= 0 ? "Bodyweight" : "Bodyweight + " + kg + " kg";
		};
	}

	public static String fmt(float kg) {
		if (Math.abs(kg - Math.round(kg)) < 0.01f) return Integer.toString(Math.round(kg));
		return String.format(java.util.Locale.ROOT, "%.2f", kg).replaceAll("0+$", "");
	}
}
