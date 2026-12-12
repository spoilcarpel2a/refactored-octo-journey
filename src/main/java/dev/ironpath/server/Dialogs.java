package dev.ironpath.server;

import java.util.ArrayList;
import java.util.List;

import dev.ironpath.IronPath;
import dev.ironpath.core.AthleteData;
import dev.ironpath.core.Exercise;
import dev.ironpath.core.Muscle;
import dev.ironpath.entity.GymNpc;
import dev.ironpath.entity.NpcProfile;
import dev.ironpath.net.Net;
import dev.ironpath.world.GymState;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** Conversations with gym staff and lifters. The server owns all text and effects. */
public final class Dialogs {
	private static final String[] TECHNIQUE = {
			"Squat: hold SPACE to stand, S to descend. The rep only counts when you sink below the depth line, so do not turn around early.",
			"Bench: lower with S until the bar rests on your chest. In a meet you wait there for PRESS. In training, a short pause builds honest strength.",
			"Deadlift: the bar is slowest just off the floor. Keep holding SPACE through the sticking point and it speeds up toward lockout.",
			"Watch the stability marker. A drifting bar leaks force, so tap A and D to keep it centred. A strong core and chalk both calm it down.",
			"Growth comes from hard reps. The last few reps before failure count the most, and sets far from failure do very little.",
			"Every muscle gets sore as you train it, and sore muscles grow slowly. Rotate lifts, then sleep in the locker room to reset.",
			"Rest between sets. Your strength reserve refills in about a minute and a half. Rushing only makes the next set shorter."};

	private Dialogs() { }

	public static void open(ServerPlayer player, GymNpc npc) {
		NpcProfile p = npc.profile();
		switch (p.role()) {
			case COACH -> say(player, npc, "I'm Viktor. I turn people into lifters. What do you need?",
					"assess", "Assess my physique", "program", "Give me today's program", "technique", "Technique advice",
					"meet", "How do meets work?", "bye", "Goodbye");
			case RECEPTION -> say(player, npc, "Welcome to Iron Path Gym! Racks and benches are straight ahead, the competition "
							+ "hall is at the back, and the locker room has beds if you need to recover.",
					"shake", "Daily protein shake", "tour", "What should I do first?", "bye", "Thanks");
			case JUDGE -> say(player, npc, "Three attempts per lift. Squat, bench press, deadlift. Best of each makes your total.",
					"enter", "Enter a meet", "rules", "Explain the commands", "record", "My record", "bye", "Goodbye");
			case LIFTER -> say(player, npc, pick(npc, p.lines()),
					"chat", "Keep talking", "spot", "Can you spot me?", "lifts", "What do you lift?", "bye", "See you");
			default -> say(player, npc, pick(npc, p.lines()), "bye", "Enjoy the show");
		}
	}

	public static void option(ServerPlayer player, GymNpc npc, String opt) {
		AthleteData d = IronPath.data(player);
		NpcProfile p = npc.profile();
		long day = player.level().getDayTime() / 24000L;
		switch (opt) {
			case "assess" -> say(player, npc, assess(d), "program", "Give me today's program", "bye", "Thanks, coach");
			case "program" -> say(player, npc, program(player, d, day), "technique", "Technique advice", "bye", "On it");
			case "technique" -> say(player, npc, TECHNIQUE[player.getRandom().nextInt(TECHNIQUE.length)],
					"technique", "Another tip", "bye", "Got it");
			case "meet" -> say(player, npc, "Walk to the platform in the competition hall and talk to the head judge. You start in the "
							+ AthleteData.TIER_NAMES[0] + ". A top-three total qualifies you for the next level, up to the World Championship. "
							+ "Open with a weight you could triple. A missed opener can cost you the whole meet.",
					"assess", "Am I ready?", "bye", "Understood");
			case "shake" -> {
				if (d.shakeDay == day) {
					say(player, npc, "You already had today's shake. Come back tomorrow!", "bye", "Okay");
				} else {
					d.shakeDay = day;
					ItemStack stack = new ItemStack(IronPath.PROTEIN_SHAKE);
					if (!player.getInventory().add(stack)) player.drop(stack, false);
					say(player, npc, "Here you go, one vanilla shake. Drink it before you train: growth is 25% faster for five minutes.",
							"bye", "Thanks");
				}
			}
			case "tour" -> say(player, npc, "Grab the training log from your inventory to see your levels. Start with squats, bench "
					+ "and deadlifts at a weight you can move for eight reps. Coach Viktor on the main floor writes a daily program, "
					+ "and the chalk bowls are free.", "shake", "Daily protein shake", "bye", "Thanks");
			case "enter" -> {
				GymState state = GymState.get(player.server);
				BlockPos platform = state.platform;
				if (platform == null || SessionManager.stationAt(player.serverLevel(), platform) == null) {
					say(player, npc, "The competition rack is missing. Without it there is no meet.", "bye", "Oh");
				} else {
					close(player);
					MeetManager.interact(player, platform);
				}
			}
			case "rules" -> say(player, npc, "Squat: wait for SQUAT, break parallel, stand up, wait for RACK. "
					+ "Bench: wait for START, hold the bar still on the chest until PRESS, lock out, wait for RACK. "
					+ "Deadlift: stand tall and hold until DOWN, then lower the bar under control. "
					+ "Move early or let the bar dip on the way up and you get red lights.", "enter", "Enter a meet", "bye", "Clear");
			case "record" -> say(player, npc, d.bestTotal > 0
					? "Your best total is " + Exercise.fmt(d.bestTotal) + " kg at " + Math.round(d.bodyMass()) + " kg body weight, "
							+ Math.round(AthleteData.dots(d.bestTotal, d.bodyMass())) + " DOTS. Medals: " + d.medals + "."
					: "You have no total on the books yet.", "enter", "Enter a meet", "bye", "Goodbye");
			case "chat" -> say(player, npc, pick(npc, p.lines()), "chat", "Keep talking", "spot", "Can you spot me?", "bye", "See you");
			case "spot" -> {
				if (npc.startSpotting(player)) {
					say(player, npc, "Sure. I'll stay close for a while. If a rep stalls I'll help you finish it.", "bye", "Thanks");
				} else {
					say(player, npc, "Let me finish this set first.", "bye", "No problem");
				}
			}
			case "lifts" -> {
				AthleteData s = npc.stats();
				say(player, npc, "Squat " + r(s.freshMax(Exercise.SQUAT)) + ", bench " + r(s.freshMax(Exercise.BENCH_PRESS))
						+ ", deadlift " + r(s.freshMax(Exercise.DEADLIFT)) + ". You're at " + r(d.freshMax(Exercise.SQUAT)) + ", "
						+ r(d.freshMax(Exercise.BENCH_PRESS)) + " and " + r(d.freshMax(Exercise.DEADLIFT)) + " by my guess.",
						"chat", "Keep talking", "bye", "Respect");
			}
			default -> close(player);
		}
		Net.syncSelf(player);
	}

	private static String r(float kg) {
		return Exercise.fmt(Math.round(kg / 2.5f) * 2.5f) + " kg";
	}

	private static String pick(GymNpc npc, String[] lines) {
		if (lines.length == 0) return "...";
		return lines[npc.getRandom().nextInt(lines.length)];
	}

	private static String assess(AthleteData d) {
		Muscle weak = Muscle.CHEST, strong = Muscle.CHEST;
		for (Muscle m : Muscle.ALL) {
			if (d.level(m) < d.level(weak)) weak = m;
			if (d.level(m) > d.level(strong)) strong = m;
		}
		Exercise fix = Exercise.SQUAT;
		float bestShare = 0;
		for (Exercise e : Exercise.ALL) {
			float share = e.weights[weak.ordinal()] / e.weightSum;
			if (share > bestShare) {
				bestShare = share;
				fix = e;
			}
		}
		float total = d.freshMax(Exercise.SQUAT) + d.freshMax(Exercise.BENCH_PRESS) + d.freshMax(Exercise.DEADLIFT);
		int tier = Math.min(3, d.tier);
		float[] podium = {270f, 440f, 615f, 790f};
		String ready = total >= podium[tier]
				? "With a total near " + r(total) + " you can fight for the podium at the " + AthleteData.TIER_NAMES[tier] + "."
				: "You would total about " + r(total) + ". The " + AthleteData.TIER_NAMES[tier] + " podium takes roughly " + r(podium[tier]) + ".";
		return "You weigh " + Math.round(d.bodyMass()) + " kg. Strongest: " + strong.label.toLowerCase() + " (level "
				+ (int) d.level(strong) + "). Lagging: " + weak.label.toLowerCase() + " (level " + (int) d.level(weak)
				+ "), so do more " + fix.label.toLowerCase() + ". " + ready;
	}

	private static String program(ServerPlayer player, AthleteData d, long day) {
		if (d.hasProgram(day)) {
			if (d.programComplete()) {
				if (d.programRewarded) return "You finished today's work. Eat, sleep, come back tomorrow.";
				d.programRewarded = true;
				for (int k = 0; k < 3; k++) {
					Exercise e = Exercise.ALL[d.programExercise[k]];
					for (int i = 0; i < Muscle.COUNT; i++) d.xp[i] = Math.min(AthleteData.xpForLevel(100), d.xp[i] + 25f * e.weights[i]);
				}
				ItemStack stack = new ItemStack(IronPath.PROTEIN_SHAKE, 2);
				if (!player.getInventory().add(stack)) player.drop(stack, false);
				return "Every set done. That is how you get strong. Take these shakes, the session earned you extra growth.";
			}
			return "Today's program: " + describe(d) + ". Sets count when you hit the reps with a real working weight.";
		}
		RandomSource r = player.getRandom();
		Muscle weak = Muscle.CHEST;
		for (Muscle m : Muscle.ALL) if (d.level(m) < d.level(weak)) weak = m;
		List<Exercise> pool = new ArrayList<>(List.of(Exercise.ALL));
		Exercise main = MeetManager.LIFTS[(int) (day % 3)];
		pool.remove(main);
		Exercise accessory = pool.get(0);
		float best = -1;
		for (Exercise e : pool) {
			float share = e.weights[weak.ordinal()] / e.weightSum + r.nextFloat() * 0.2f;
			if (share > best) {
				best = share;
				accessory = e;
			}
		}
		pool.remove(accessory);
		Exercise extra = pool.get(r.nextInt(pool.size()));
		Exercise[] plan = {main, accessory, extra};
		int[] reps = {5, 8, 10};
		for (int k = 0; k < 3; k++) {
			d.programExercise[k] = plan[k].ordinal();
			d.programSets[k] = 3;
			d.programReps[k] = reps[k];
			d.programDone[k] = 0;
		}
		d.programDay = day;
		d.programRewarded = false;
		return "Here is today's work: " + describe(d) + ". Pick loads that make the last rep hard, then come back to me.";
	}

	private static String describe(AthleteData d) {
		StringBuilder sb = new StringBuilder();
		for (int k = 0; k < 3; k++) {
			if (k > 0) sb.append("; ");
			sb.append(Exercise.ALL[d.programExercise[k]].label).append(' ').append(d.programSets[k]).append("x").append(d.programReps[k])
					.append(" (").append(d.programDone[k]).append('/').append(d.programSets[k]).append(')');
		}
		return sb.toString();
	}

	private static void say(ServerPlayer player, GymNpc npc, String text, String... options) {
		CompoundTag tag = new CompoundTag();
		tag.putInt("id", npc.getId());
		tag.putString("name", npc.profile().name());
		tag.putString("text", text);
		ListTag list = new ListTag();
		for (String s : options) list.add(StringTag.valueOf(s));
		tag.put("options", list);
		Net.send(player, "dialog", tag);
	}

	private static void close(ServerPlayer player) {
		Net.send(player, "dialog_close", new CompoundTag());
	}
}
