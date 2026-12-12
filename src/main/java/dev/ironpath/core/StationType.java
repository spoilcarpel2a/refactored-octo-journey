package dev.ironpath.core;

import java.util.ArrayList;
import java.util.List;

public enum StationType {
	RACK("power_rack", new int[] {-1, 1, 0, 2, 0, 0}),
	BENCH("bench_press", new int[] {-1, 1, 0, 1, -1, 0}),
	PLATFORM("deadlift_platform", new int[] {-1, 1, 0, 0, 0, 0}),
	TOWER("power_tower", new int[] {0, 0, 0, 2, -1, 0}),
	DUMBBELLS("dumbbell_rack", new int[] {-1, 1, 0, 1, 0, 0}),
	CABLE("cable_tower", new int[] {0, 0, 0, 2, 0, 0}),
	LAT_MACHINE("lat_machine", new int[] {0, 0, 0, 2, 0, 0}),
	COMPETITION("competition_rack", new int[] {-1, 1, 0, 1, 0, 0});

	public final String id;
	/** Extra cells that forward clicks to the station: minX, maxX, minY, maxY, minZ, maxZ in station space. */
	public final int[] footprint;

	StationType(String id, int[] footprint) {
		this.id = id;
		this.footprint = footprint;
	}

	public List<Exercise> exercises() {
		List<Exercise> list = new ArrayList<>();
		for (Exercise e : Exercise.ALL) {
			if (e.station == this || (this == COMPETITION && e.competition)) {
				list.add(e);
			}
		}
		return list;
	}

	public boolean supports(Exercise e) {
		return e.station == this || (this == COMPETITION && e.competition);
	}
}
