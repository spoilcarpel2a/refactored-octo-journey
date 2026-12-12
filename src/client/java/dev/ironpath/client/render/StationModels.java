package dev.ironpath.client.render;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

import dev.ironpath.client.render.Mesh.Mat;
import dev.ironpath.core.StationType;

/** Geometry of every piece of gym equipment, in rig pixels (about 5.9 cm). */
public final class StationModels {
	public static final float PLATE_RADIUS = 3.84f;
	private static final float[] PLATE_KG = {25f, 20f, 15f, 10f, 5f, 2.5f, 1.25f};
	private static final Mat[] PLATE_MAT = {Mat.PLATE_25, Mat.PLATE_20, Mat.PLATE_15, Mat.PLATE_10, Mat.PLATE_5, Mat.PLATE_2_5, Mat.PLATE_1_25};
	private static final float[] PLATE_R = {3.84f, 3.84f, 3.84f, 3.84f, 1.95f, 1.6f, 1.35f};
	private static final float[] PLATE_T = {0.95f, 0.8f, 0.68f, 0.56f, 0.45f, 0.36f, 0.3f};

	private static final Map<StationType, Mesh> FRAMES = new EnumMap<>(StationType.class);
	private static final Mesh[] COMPETITION = new Mesh[3];
	private static final Map<Integer, Mesh> BARBELLS = new HashMap<>();
	private static final Map<Integer, Mesh> DUMBBELLS = new HashMap<>();
	private static final Map<Integer, Mesh> STACK_FIXED = new HashMap<>();
	private static final Map<Integer, Mesh> STACK_MOVING = new HashMap<>();
	private static final Map<Integer, Mesh> BELT_PLATES = new HashMap<>();
	private static Mesh latBar, pushBar, chalkBowl, plateTree;

	public static final int STACK_PLATES = 16;
	public static final float STACK_PLATE_HEIGHT = 1.3f;

	private StationModels() { }

	public static Mesh frame(StationType type, int mode) {
		if (type == StationType.COMPETITION) {
			int m = Math.max(0, Math.min(2, mode));
			if (COMPETITION[m] == null) COMPETITION[m] = competition(m);
			return COMPETITION[m];
		}
		return FRAMES.computeIfAbsent(type, StationModels::build);
	}

	private static Mesh build(StationType type) {
		Mesh m = new Mesh();
		switch (type) {
			case RACK -> rack(m);
			case BENCH -> bench(m);
			case PLATFORM -> platform(m);
			case TOWER -> tower(m);
			case DUMBBELLS -> dumbbellRack(m);
			case CABLE -> cableTower(m, 4.5f, false);
			case LAT_MACHINE -> cableTower(m, -0.6f, true);
			default -> { }
		}
		return m;
	}

	private static void rack(Mesh m) {
		float u = 0.9f;
		for (int s = -1; s <= 1; s += 2) {
			float x = 10.5f * s;
			m.box(Mat.FRAME, x - u, 0, 6 - u, x + u, 40, 6 + u);
			m.box(Mat.FRAME, x - u, 0, -12 - u, x + u, 40, -12 + u);
			m.box(Mat.FRAME, x - u, 0, -14, x + u, 1.4f, 8);
			m.box(Mat.FRAME, x - u, 38.6f, -12 + u, x + u, 40, 6 - u);
			// J-hooks
			m.box(Mat.STEEL, x - 0.7f, 20.7f, 4.1f, x + 0.7f, 21.35f, 6 - u);
			m.box(Mat.STEEL, x - 0.7f, 21.35f, 4.1f, x + 0.7f, 22.5f, 4.45f);
			m.box(Mat.FRAME_RED, x - 1.0f, 19.6f, 6 - u - 0.25f, x + 1.0f, 22.2f, 6 - u);
			// Safety bars
			m.box(Mat.STEEL, x - 0.55f, 12.5f, -12 + u, x + 0.55f, 13.6f, 6 - u);
			m.box(Mat.FRAME_RED, x - 1.0f, 12.2f, 6 - u - 0.3f, x + 1.0f, 13.9f, 6 - u);
			m.box(Mat.FRAME_RED, x - 1.0f, 12.2f, -12 + u, x + 1.0f, 13.9f, -12 + u + 0.3f);
			// Plate storage on the rear uprights
			m.cylX(Mat.CHROME, x + s * 2.6f, 9f, -12, 0.45f, 3.6f);
			m.cylX(Mat.CHROME, x + s * 2.6f, 20f, -12, 0.45f, 3.6f);
			plate(m, 0, x + s * 1.6f, 9f, -12);
			plate(m, 1, x + s * 2.6f, 9f, -12);
			plate(m, 3, x + s * 1.5f, 20f, -12);
			plate(m, 4, x + s * 2.2f, 20f, -12);
		}
		m.box(Mat.FRAME, -10.5f + u, 38.6f, 6 - u, 10.5f - u, 40, 6 + u);
		m.box(Mat.FRAME, -10.5f + u, 38.6f, -12 - u, 10.5f - u, 40, -12 + u);
		m.box(Mat.FRAME, -10.5f + u, 0, -12 - u, 10.5f - u, 1.4f, -12 + u);
		m.cylX(Mat.CHROME, 0, 37.2f, 6, 0.5f, 21 - 2 * u);
		m.box(Mat.FRAME_RED, -4, 38.3f, 6 - u - 0.2f, 4, 40.3f, 6 - u);
	}

	private static void bench(Mesh m) {
		float u = 0.9f;
		m.box(Mat.PAD, -2.6f, 5.8f, -16.5f, 2.6f, 7.0f, 6.5f);
		m.box(Mat.FRAME_RED, -2.7f, 5.5f, -16.6f, 2.7f, 5.8f, 6.6f);
		m.box(Mat.FRAME, -0.8f, 4.3f, -16, 0.8f, 5.5f, 6);
		m.box(Mat.FRAME, -4, 0, 4.0f, 4, 1.2f, 5.6f);
		m.box(Mat.FRAME, -0.8f, 1.2f, 4.0f, 0.8f, 4.3f, 5.6f);
		m.box(Mat.FRAME, -10.5f, 0, -10.1f, 10.5f, 1.4f, -8.3f);
		m.box(Mat.FRAME, -10.5f, 4.3f, -9.8f, 10.5f, 5.5f, -8.6f);
		for (int s = -1; s <= 1; s += 2) {
			float x = 10.5f * s;
			m.box(Mat.FRAME, x - u, 0, -10.1f, x + u, 19.5f, -8.3f);
			m.box(Mat.FRAME, x - u, 0, -13.5f, x + u, 1.2f, -4.5f);
			m.box(Mat.STEEL, x - 0.7f, 16.2f, -8.3f, x + 0.7f, 16.9f, -6.9f);
			m.box(Mat.STEEL, x - 0.7f, 16.9f, -7.25f, x + 0.7f, 18.0f, -6.9f);
			m.box(Mat.FRAME_RED, x - 1.0f, 15.2f, -8.3f, x + 1.0f, 17.6f, -8.05f);
		}
	}

	private static void platform(Mesh m) {
		m.box(Mat.WOOD, -8, 0, -9, 8, 0.3f, 9);
		m.box(Mat.RUBBER, -21, 0, -9, -8, 0.3f, 9);
		m.box(Mat.RUBBER, 8, 0, -9, 21, 0.3f, 9);
		m.box(Mat.FRAME, -21.4f, 0, -9.4f, 21.4f, 0.36f, -9);
		m.box(Mat.FRAME, -21.4f, 0, 9, 21.4f, 0.36f, 9.4f);
		m.box(Mat.FRAME, -21.4f, 0, -9, -21, 0.36f, 9);
		m.box(Mat.FRAME, 21, 0, -9, 21.4f, 0.36f, 9);
		m.box(Mat.FRAME_RED, -3, 0.3f, -8.6f, 3, 0.32f, -7.6f);
	}

	private static void tower(Mesh m) {
		float u = 0.9f;
		for (int s = -1; s <= 1; s += 2) {
			float x = 9f * s;
			m.box(Mat.FRAME, x - u, 0, -u, x + u, 37, u);
			m.box(Mat.FRAME, x - u, 0, -10, x + u, 1.2f, 11);
			// Arms carrying the pull-up bar
			m.box(Mat.FRAME, x - 0.7f, 34.3f, -5.6f, x + 0.7f, 35.7f, -u);
			m.beam(Mat.FRAME, x, 29f, -u, x, 34.3f, -4.6f, 0.5f);
			// Dip handles
			m.box(Mat.FRAME, Math.min(x, 7f * s) - 0.5f, 19.4f, -0.6f, Math.max(x, 7f * s) + 0.5f, 20.5f, 0.6f);
			m.cylZ(Mat.CHROME, 7f * s, 20f, 5f, 0.5f, 10f);
			m.cylZ(Mat.GRIP, 7f * s, 20f, 5.2f, 0.62f, 4.2f);
			m.beam(Mat.FRAME, x, 14f, u, 7f * s, 19.6f, 6f, 0.45f);
			m.cylX(Mat.GRIP, 8f * s, 35f, -5f, 0.6f, 4f);
			m.cylX(Mat.GRIP, 4.6f * s, 35f, -5f, 0.6f, 2.6f);
		}
		m.cylX(Mat.CHROME, 0, 35f, -5f, 0.45f, 22f);
		m.box(Mat.FRAME_RED, -9 + u, 35.6f, -u, 9 - u, 37, u);
		m.box(Mat.FRAME, -9 + u, 0, 9.6f, 9 - u, 1.2f, 11);
		m.box(Mat.PAD, -3.2f, 23.5f, -0.5f, 3.2f, 31f, 1.0f);
		m.box(Mat.FRAME, -9 + u, 26.4f, -0.5f, 9 - u, 27.8f, 0.5f);
	}

	private static void dumbbellRack(Mesh m) {
		for (int s = -1; s <= 1; s += 2) {
			float x = 15.5f * s;
			m.box(Mat.FRAME, x - 0.8f, 0, 1.5f, x + 0.8f, 1.2f, 10f);
			m.beam(Mat.FRAME, x, 1.2f, 9f, x, 15.5f, 7.5f, 0.8f);
			m.beam(Mat.FRAME, x, 4.6f, 8.6f, x, 3.2f, 2.2f, 0.6f);
			m.beam(Mat.FRAME, x, 11.6f, 8.0f, x, 10.2f, 3.2f, 0.6f);
		}
		// Two tilted shelves made of rails
		for (int tier = 0; tier < 2; tier++) {
			float y = tier == 0 ? 3.6f : 10.6f, z = tier == 0 ? 2.6f : 3.6f;
			m.box(Mat.FRAME, -15.5f, y - 0.4f, z, 15.5f, y + 0.4f, z + 0.8f);
			m.box(Mat.FRAME, -15.5f, y + 0.5f, z + 3.4f, 15.5f, y + 1.3f, z + 4.2f);
			m.box(Mat.FRAME_RED, -15.5f, y - 0.5f, z - 0.15f, 15.5f, y + 0.5f, z);
			for (int i = 0; i < 5; i++) {
				float kg = tier == 0 ? 26 + i * 10 : 4 + i * 4;
				float x = -12f + i * 6f;
				m.push().move(x, y + 1.0f + dumbbellRadius(kg), z + 2.1f).rotY(90).rotX(-12);
				addDumbbell(m, kg);
				m.pop();
			}
		}
	}

	private static void cableTower(Mesh m, float pulleyZ, boolean seat) {
		m.box(Mat.FRAME, -5, 0, seat ? -8 : -6, 5, 0.8f, 10.5f);
		for (int s = -1; s <= 1; s += 2) {
			m.box(Mat.FRAME, 4f * s - 0.8f, 0.8f, 7.2f, 4f * s + 0.8f, 42, 8.8f);
			m.cylY(Mat.CHROME, 2.1f * s, 21.5f, 8f, 0.25f, 39f);
		}
		m.box(Mat.FRAME_RED, -4.8f, 40.6f, 7.2f, 4.8f, 42, 8.8f);
		m.box(Mat.FRAME, -0.8f, 40.6f, pulleyZ - 1.6f, 0.8f, 42, 7.2f);
		m.cylX(Mat.STEEL, 0, 39.8f, pulleyZ, 1.3f, 0.6f);
		m.cylX(Mat.STEEL, 0, 40.4f, 8f, 1.3f, 0.6f);
		m.beam(Mat.FRAME, 0, 30f, 7.4f, 0, 40.8f, pulleyZ + 1.5f, 0.5f);
		if (seat) {
			m.box(Mat.PAD, -3.4f, 6.3f, -6.8f, 3.4f, 7.5f, 0.2f);
			m.box(Mat.FRAME, -0.8f, 0.8f, -4f, 0.8f, 6.3f, -2.4f);
			m.box(Mat.FRAME, -0.7f, 0.8f, 5.2f, 0.7f, 14.3f, 6.6f);
			m.box(Mat.FRAME, -0.6f, 13.2f, 2f, 0.6f, 14.3f, 5.2f);
			m.cylX(Mat.PAD, 0, 13.7f, 2f, 1.25f, 10.5f);
		}
	}

	private static Mesh competition(int mode) {
		Mesh m = new Mesh();
		if (mode == 1) {
			bench(m);
		} else if (mode == 0) {
			m.box(Mat.FRAME, -13, 0, 4.5f, 13, 1.0f, 8f);
			for (int s = -1; s <= 1; s += 2) {
				float x = 10.5f * s;
				m.box(Mat.FRAME, x - 1.4f, 0, -1, x + 1.4f, 1.0f, 9.5f);
				m.box(Mat.FRAME_RED, x - 1.0f, 1.0f, 5.1f, x + 1.0f, 15f, 6.9f);
				m.box(Mat.STEEL, x - 0.75f, 15f, 5.3f, x + 0.75f, 22.6f, 6.7f);
				m.box(Mat.STEEL, x - 0.7f, 20.7f, 4.1f, x + 0.7f, 21.35f, 5.3f);
				m.box(Mat.STEEL, x - 0.7f, 21.35f, 4.1f, x + 0.7f, 22.5f, 4.45f);
			}
		}
		return m;
	}

	public static float[] rackPosition(StationType type, int mode) {
		return switch (type) {
			case RACK -> new float[] {21.75f, 4.95f};
			case BENCH -> new float[] {17.3f, -7.8f};
			case PLATFORM -> new float[] {PLATE_RADIUS + 0.3f, 3.6f};
			case COMPETITION -> mode == 0 ? new float[] {21.75f, 4.95f} : mode == 1 ? new float[] {17.3f, -7.8f}
					: new float[] {PLATE_RADIUS, 3.6f};
			default -> null;
		};
	}

	private static void plate(Mesh m, int index, float x, float y, float z) {
		m.cylX(PLATE_MAT[index], x, y, z, PLATE_R[index], PLATE_T[index], 20, true);
	}

	/** Olympic barbell along X loaded to the given total weight. */
	public static Mesh barbell(float totalKg) {
		int key = Math.round(totalKg * 4);
		return BARBELLS.computeIfAbsent(key, k -> {
			Mesh m = new Mesh();
			m.cylX(Mat.CHROME, 0, 0, 0, 0.38f, 22.8f);
			float perSide = Math.max(0, (totalKg - 20f) / 2f);
			int[] counts = new int[PLATE_KG.length];
			float thickness = 0;
			for (int i = 0; i < PLATE_KG.length; i++) {
				while (perSide >= PLATE_KG[i] - 0.001f) {
					perSide -= PLATE_KG[i];
					counts[i]++;
					thickness += PLATE_T[i] + 0.06f;
				}
			}
			float squeeze = thickness > 5.9f ? 5.9f / thickness : 1f;
			for (int s = -1; s <= 1; s += 2) {
				m.cylX(Mat.STEEL, 11.65f * s, 0, 0, 1.0f, 0.5f);
				m.cylX(Mat.STEEL, 15.4f * s, 0, 0, 0.62f, 7f);
				float x = 11.95f;
				for (int i = 0; i < PLATE_KG.length; i++) {
					for (int c = 0; c < counts[i]; c++) {
						float t = PLATE_T[i] * squeeze;
						m.cylX(PLATE_MAT[i], (x + t / 2f) * s, 0, 0, PLATE_R[i], t, 20, true);
						x += t + 0.06f * squeeze;
					}
				}
				if (thickness > 0) m.cylX(Mat.FRAME_RED, (x + 0.35f) * s, 0, 0, 0.95f, 0.7f);
			}
			return m;
		});
	}

	private static float dumbbellRadius(float kg) {
		return 0.85f + 0.023f * kg;
	}

	private static void addDumbbell(Mesh m, float kg) {
		float r = dumbbellRadius(kg), len = 0.8f + 0.02f * kg;
		m.cylX(Mat.CHROME, 0, 0, 0, 0.32f, 2.7f);
		for (int s = -1; s <= 1; s += 2) {
			m.cylX(Mat.DUMBBELL, (1.3f + len / 2f) * s, 0, 0, r, len, 6, false);
		}
	}

	/** Hex dumbbell with its handle along X. */
	public static Mesh dumbbell(float kg) {
		return DUMBBELLS.computeIfAbsent(Math.round(kg), k -> {
			Mesh m = new Mesh();
			addDumbbell(m, kg);
			return m;
		});
	}

	public static int selectedPlates(float kg) {
		return Math.max(1, Math.min(STACK_PLATES, Math.round(kg / 250f * STACK_PLATES + 0.4f)));
	}

	/** Weight stack: {@code moving} is the part above the selector pin. */
	public static Mesh stack(int selected, boolean moving) {
		return (moving ? STACK_MOVING : STACK_FIXED).computeIfAbsent(selected, k -> {
			Mesh m = new Mesh();
			int from = moving ? STACK_PLATES - selected : 0, to = moving ? STACK_PLATES : STACK_PLATES - selected;
			for (int i = from; i < to; i++) {
				float y = 1.4f + i * STACK_PLATE_HEIGHT;
				m.box(Mat.STACK, -3f, y, 6.7f, 3f, y + STACK_PLATE_HEIGHT - 0.12f, 9.3f);
			}
			if (moving) {
				float top = 1.4f + STACK_PLATES * STACK_PLATE_HEIGHT;
				m.box(Mat.STEEL, -1f, top, 7.4f, 1f, top + 1.2f, 8.6f);
				m.cylX(Mat.FRAME_RED, 0, 1.4f + (STACK_PLATES - selected + 0.5f) * STACK_PLATE_HEIGHT, 6.4f, 0.3f, 1.6f);
			}
			return m;
		});
	}

	public static float stackTop() {
		return 1.4f + STACK_PLATES * STACK_PLATE_HEIGHT + 1.2f;
	}

	public static Mesh latBar() {
		if (latBar == null) {
			latBar = new Mesh();
			latBar.cylX(Mat.CHROME, 0, 0, 0, 0.32f, 15f);
			for (int s = -1; s <= 1; s += 2) {
				latBar.beam(Mat.CHROME, 7.4f * s, 0, 0, 10.8f * s, -1.3f, 0, 0.3f);
				latBar.cylX(Mat.GRIP, 9f * s, -0.6f, 0, 0.5f, 2.6f);
			}
			latBar.box(Mat.STEEL, -0.5f, 0, -0.5f, 0.5f, 1.4f, 0.5f);
		}
		return latBar;
	}

	public static Mesh pushBar() {
		if (pushBar == null) {
			pushBar = new Mesh();
			pushBar.cylX(Mat.CHROME, 0, 0, 0, 0.32f, 9f);
			pushBar.cylX(Mat.GRIP, 3.5f, 0, 0, 0.45f, 2.4f);
			pushBar.cylX(Mat.GRIP, -3.5f, 0, 0, 0.45f, 2.4f);
			pushBar.box(Mat.STEEL, -0.5f, 0, -0.5f, 0.5f, 1.4f, 0.5f);
		}
		return pushBar;
	}

	/** Plates hanging from a dip belt for weighted pull-ups and dips. */
	public static Mesh beltPlates(float kg) {
		return BELT_PLATES.computeIfAbsent(Math.round(kg * 4), k -> {
			Mesh m = new Mesh();
			float left = kg;
			float x = 0;
			for (int i = 0; i < PLATE_KG.length && x < 4f; i++) {
				while (left >= PLATE_KG[i] - 0.001f && x < 4f) {
					left -= PLATE_KG[i];
					m.cylX(PLATE_MAT[i], x, 0, 0, PLATE_R[i], PLATE_T[i], 20, true);
					x += PLATE_T[i] + 0.06f;
				}
			}
			m.beam(Mat.CABLE, x / 2f, 0, 0, x / 2f, 4.5f, 0, 0.2f);
			return m;
		});
	}

	public static Mesh chalkBowl() {
		if (chalkBowl == null) {
			chalkBowl = new Mesh();
			chalkBowl.cylY(Mat.FRAME, 0, 0.4f, 0, 4.2f, 0.8f);
			chalkBowl.cylY(Mat.FRAME, 0, 6.4f, 0, 0.7f, 11.2f);
			chalkBowl.cylY(Mat.STEEL, 0, 13f, 0, 5f, 2.4f);
			chalkBowl.cylY(Mat.CHALK, 0, 14.05f, 0, 4.5f, 0.4f);
			chalkBowl.box(Mat.CHALK, -1.6f, 14.2f, -0.8f, 0.6f, 15.4f, 1.2f);
			chalkBowl.box(Mat.CHALK, 0.9f, 14.2f, -1.9f, 2.6f, 15.1f, -0.2f);
		}
		return chalkBowl;
	}

	public static Mesh plateTree() {
		if (plateTree == null) {
			Mesh m = plateTree = new Mesh();
			m.box(Mat.FRAME, -5, 0, -0.9f, 5, 1.0f, 0.9f);
			m.box(Mat.FRAME, -0.9f, 0, -5, 0.9f, 1.0f, 5);
			m.box(Mat.FRAME, -0.9f, 1.0f, -0.9f, 0.9f, 21.5f, 0.9f);
			m.box(Mat.FRAME_RED, -1.0f, 20.7f, -1.0f, 1.0f, 21.7f, 1.0f);
			int[][] horns = {{0, 0}, {1, 2}, {4, 5}};
			float[] heights = {4.6f, 12.6f, 18.6f};
			for (int row = 0; row < 3; row++) {
				float y = heights[row];
				for (int s = -1; s <= 1; s += 2) {
					m.cylX(Mat.CHROME, 2.9f * s, y, 0, 0.45f, 4f);
					int a = horns[row][0], b = horns[row][1];
					m.cylX(PLATE_MAT[a], 1.5f * s, y, 0, PLATE_R[a], PLATE_T[a], 20, true);
					m.cylX(PLATE_MAT[b], (1.5f + PLATE_T[a] + 0.1f) * s, y, 0, PLATE_R[b], PLATE_T[b], 20, true);
				}
			}
		}
		return plateTree;
	}
}
