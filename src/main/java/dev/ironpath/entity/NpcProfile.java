package dev.ironpath.entity;

import dev.ironpath.core.AthleteData;
import dev.ironpath.core.Muscle;

public record NpcProfile(String name, Role role, String skin, float level, float upper, float lower, String[] lines) {
	public enum Role { COACH, RECEPTION, JUDGE, LIFTER, SPECTATOR }

	public static final NpcProfile[] ALL = {
			new NpcProfile("Coach Viktor", Role.COACH, "coach", 55, 1f, 1f, new String[0]),
			new NpcProfile("Mia", Role.RECEPTION, "reception", 18, 0.9f, 1.1f, new String[0]),
			new NpcProfile("Head Judge Okafor", Role.JUDGE, "judge_a", 30, 1f, 1f, new String[0]),
			new NpcProfile("Judge Lindqvist", Role.JUDGE, "judge_b", 22, 1f, 1f, new String[0]),
			new NpcProfile("Judge Tanaka", Role.JUDGE, "judge_c", 25, 1f, 1f, new String[0]),
			new NpcProfile("Big Ron", Role.LIFTER, "lifter_ron", 86, 1.08f, 1f, new String[] {
					"Light weight, baby. Well, light for me.",
					"Twenty years under the bar. The secret is showing up when you don't feel like it.",
					"Your first hundred kilo bench stays with you forever."}),
			new NpcProfile("Lena", Role.LIFTER, "lifter_lena", 46, 0.9f, 1.18f, new String[] {
					"Squats are honest. The bar either comes up or it doesn't.",
					"I pause every bench rep on the chest. The judges will make you do it anyway.",
					"Sleep is when you actually grow. Training just asks the question."}),
			new NpcProfile("Dmitri", Role.LIFTER, "lifter_dmitri", 66, 1f, 1.05f, new String[] {
					"Deadlift: bar over the middle of the foot, then push the floor away.",
					"If the bar slows down in the middle, that is your sticking point. Train it.",
					"Leave two reps in the tank most days. Save the grinders for the platform."}),
			new NpcProfile("Jax", Role.LIFTER, "lifter_jax", 17, 1.1f, 0.8f, new String[] {
					"I only started last month. Everyone here was a beginner once, right?",
					"Coach says I skip leg day too much. He is not wrong.",
					"Did you see Big Ron pull? The whole floor shook."}),
			new NpcProfile("Sora", Role.LIFTER, "lifter_sora", 36, 1f, 1f, new String[] {
					"Chalk helps more than you would think. The bowl is free.",
					"Pull-ups first, ego later.",
					"I log every set. What gets measured gets stronger."}),
			new NpcProfile("Hank", Role.LIFTER, "lifter_hank", 52, 1.12f, 0.85f, new String[] {
					"Back in my day we had one rusty bar and we shared it.",
					"Don't rush between heavy sets. Two minutes, minimum.",
					"Protein, sleep, patience. In that order? No. All three at once."}),
			new NpcProfile("Priya", Role.LIFTER, "lifter_priya", 41, 0.86f, 1.2f, new String[] {
					"The regional meet was my first podium. Openers should feel easy.",
					"Sore muscles grow slower. Rotate what you train.",
					"Keep the bar steady. A wobbling bar leaks strength."}),
			new NpcProfile("Spectator", Role.SPECTATOR, "spectator_a", 8, 1f, 1f, new String[] {
					"I am just here for the heavy deadlifts.",
					"Three white lights. That is all anyone wants to see."}),
			new NpcProfile("Spectator", Role.SPECTATOR, "spectator_b", 12, 1f, 1f, new String[] {
					"My brother competes at nationals. I carry the snacks.",
					"When the head judge says rack, you rack. Not before."})};

	public AthleteData stats() {
		AthleteData d = new AthleteData();
		for (Muscle m : Muscle.ALL) {
			float f = switch (m) {
				case QUADS, HAMSTRINGS, GLUTES -> lower;
				case CORE -> 1f;
				default -> upper;
			};
			d.setLevel(m, level * f);
		}
		return d;
	}
}
