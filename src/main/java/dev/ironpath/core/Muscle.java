package dev.ironpath.core;

public enum Muscle {
	CHEST("Chest"),
	BACK("Back"),
	SHOULDERS("Shoulders"),
	BICEPS("Biceps"),
	TRICEPS("Triceps"),
	FOREARMS("Forearms"),
	CORE("Core"),
	QUADS("Quads"),
	HAMSTRINGS("Hamstrings"),
	GLUTES("Glutes");

	public static final Muscle[] ALL = values();
	public static final int COUNT = ALL.length;

	public final String label;

	Muscle(String label) {
		this.label = label;
	}
}
