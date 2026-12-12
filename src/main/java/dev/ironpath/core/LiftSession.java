package dev.ironpath.core;

import java.util.ArrayList;
import java.util.List;

import dev.ironpath.IronPath;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * One set of one exercise, simulated on the server at 20 Hz.
 *
 * <p>The bar position {@link #p} runs from 0 (stretched position) to 1 (lockout). Bar speed follows a linear
 * load-velocity profile against the athlete's current capacity, and capacity drops with every rep so that the
 * number of reps to failure matches the Epley relation between load and one-rep max.
 */
public class LiftSession {
	public enum Phase { SETUP, LIFT, FAILING, RACKING, DONE }

	public static final int IN_UP = 1, IN_DOWN = 2, IN_LEFT = 4, IN_RIGHT = 8, IN_RACK = 16;
	public static final int CMD_NONE = 0, CMD_START = 1, CMD_PRESS = 2, CMD_RACK = 3, CMD_DOWN = 4;
	public static final float DEPTH = 0.06f;
	private static final float DT = 0.05f;
	private static final float VMAX = 2.3f;

	public final LivingEntity athlete;
	public final AthleteData data;
	public final ServerLevel level;
	public final BlockPos pos;
	public final Exercise ex;
	public final float selected;
	public final float load;
	public final float max;
	public final float fraction;
	public final boolean meet;
	public boolean spotted;
	public float xpBoost = 1f;
	public boolean chalked;

	public Phase phase = Phase.SETUP;
	public float fatigue;
	public float p;
	public float v;
	public float balance;
	private float balanceVel;
	public int reps;
	public int ticks;
	public int phaseTicks;
	public int input;
	public boolean failed;
	public String failReason = "";
	public int command;
	public boolean judged;
	public boolean goodLift;
	public int whiteLights;
	public final float[] gained = new float[Muscle.COUNT];
	public final List<String> faults = new ArrayList<>();
	private boolean majorFault;

	private boolean reachedBottom;
	private float minSinceTop = 1f;
	private int stall;
	private boolean assisted;
	private boolean ending;
	private boolean grunted;
	private float repFormSum;
	private int repFormTicks;
	private float formSum;
	private int formReps;

	private boolean startGiven, pressGiven, finalGiven, attemptOver;
	private int stillTicks, topTicks;
	private float peak;

	public LiftSession(LivingEntity athlete, AthleteData data, ServerLevel level, BlockPos pos, Exercise ex,
			float selected, boolean meet) {
		this.athlete = athlete;
		this.data = data;
		this.level = level;
		this.pos = pos;
		this.ex = ex;
		this.selected = selected;
		this.load = Math.max(1f, data.movedLoad(ex, selected));
		this.max = data.currentMax(ex);
		this.fraction = load / max;
		this.meet = meet;
		this.p = ex.startTop ? 1f : 0f;
		this.reachedBottom = !ex.startTop;
		this.fatigue = meet ? 0f : data.setFatigueAt(level.getGameTime());
	}

	public float formQuality() {
		return formReps == 0 ? 1f : formSum / formReps;
	}

	/** Estimated reps left in the tank at the current fatigue. */
	public float repsInReserve() {
		return ((1f - fatigue) * 1.03f - fraction) / (fraction / 30f);
	}

	public boolean atStart() {
		return ex.startTop ? p > 0.9f : p < 0.1f;
	}

	public void tick() {
		ticks++;
		phaseTicks++;
		switch (phase) {
			case SETUP -> {
				if (phaseTicks == 1) startSound();
				if (phaseTicks >= 12) setPhase(Phase.LIFT);
			}
			case LIFT -> lift();
			case FAILING -> {
				v += (-0.7f - v) * 0.3f;
				p = Math.max(0f, p + v * DT);
				if (p <= 0f) {
					if (v < -0.2f) sound(IronPath.SND_DROP, 0.9f, 0.9f);
					v = 0;
					if (phaseTicks > 30) setPhase(Phase.DONE);
				}
			}
			case RACKING -> {
				if (phaseTicks >= 10) setPhase(Phase.DONE);
			}
			default -> { }
		}
	}

	private void setPhase(Phase next) {
		phase = next;
		phaseTicks = 0;
		if (next == Phase.RACKING) {
			sound(ex.kind == Exercise.LoadKind.STACK ? IronPath.SND_STACK : IronPath.SND_RACK, 0.8f, 1f);
		}
		if (next == Phase.DONE && meet) judge();
	}

	private void startSound() {
		switch (ex.kind) {
			case BARBELL -> sound(IronPath.SND_UNRACK, 0.8f, 1f);
			case DUMBBELL -> sound(IronPath.SND_CLANK, 0.5f, 1.3f);
			default -> { }
		}
	}

	private void lift() {
		boolean up = (input & IN_UP) != 0;
		boolean down = (input & IN_DOWN) != 0;
		if (ending) {
			up = false;
			down = true;
		}
		if (assisted) {
			up = true;
			down = false;
		}
		if (meet) meetRules();
		if (phase != Phase.LIFT) return;

		float balancePenalty = Math.max(0f, Math.abs(balance) - 0.3f) / 0.7f;
		float capacity = max * (1f - fatigue) * ex.curve(p) * (1f - 0.3f * balancePenalty) * (spotted ? 1.03f : 1f);
		float ratio = load / capacity;
		float target;
		if (assisted) {
			target = 0.45f;
		} else if (up) {
			target = VMAX * (1.03f - ratio);
			if (target < 0) target = Math.max(-0.35f, target * 1.5f);
		} else if (down) {
			target = -0.85f;
		} else {
			target = ratio > 1.03f ? Math.max(-0.35f, VMAX * (1.03f - ratio) * 1.5f) : 0f;
		}
		v += (target - v) * 0.35f;
		float np = Mth.clamp(p + v * DT, 0f, 1f);
		if (np <= 0f && v < 0f) {
			if (p > 0f) bottomContact(-v);
			v = 0;
		}
		if (np >= 1f && v > 0f) v = 0;
		if (np > p) fatigue += fraction / 30f * 0.75f * (np - p);
		boolean resting = ex.startTop ? np >= 0.98f : np <= 0.02f;
		if (!resting) fatigue += fraction * 0.0002f;
		fatigue = Math.min(1f, fatigue);
		p = np;

		updateBalance(resting);
		repFormSum += 1f - Math.abs(balance);
		repFormTicks++;

		if (up && !assisted && v < 0.25f && fraction > 0.7f && !grunted && p > 0.05f && p < 0.9f) {
			grunted = true;
			sound(IronPath.SND_GRUNT, 0.9f, 0.9f + athlete.getRandom().nextFloat() * 0.2f);
		}

		if (p <= DEPTH) reachedBottom = true;
		minSinceTop = Math.min(minSinceTop, p);
		if (p >= 0.985f) {
			if (reachedBottom && !attemptOver) {
				if (!ex.startTop || minSinceTop <= DEPTH) completeRep();
			} else if (!reachedBottom && minSinceTop < 0.6f) {
				if (meet) {
					fault(ex == Exercise.BENCH_PRESS ? "Bar did not touch the chest" : "Not deep enough", true);
					attemptOver = true;
				} else {
					tell("No rep - go all the way down");
				}
			}
			if (minSinceTop < 0.9f) {
				reachedBottom = false;
				minSinceTop = 1f;
			}
		}

		if (up && !assisted && v < 0.03f && p < 0.97f) {
			stall++;
		} else {
			stall = Math.max(0, stall - 2);
		}
		if (stall > 40) {
			if (spotted && !meet) {
				assisted = true;
				stall = 0;
				tell("Your spotter helps you finish the rep");
			} else {
				fail(p <= 0.02f ? "The bar did not move" : "Missed the lift");
				return;
			}
		}
		if (ending && p <= 0.05f) {
			setPhase(Phase.RACKING);
			return;
		}
		if (meet && ticks > 1200) {
			fail("Time ran out");
			return;
		}

		if ((input & IN_RACK) != 0 && !assisted) {
			if (meet) {
				if (!finalGiven) fault("Racked before the command", true);
				if (ex == Exercise.DEADLIFT && p > 0.1f) fault("Dropped the bar", true);
				setPhase(Phase.RACKING);
			} else if (atStart()) {
				setPhase(Phase.RACKING);
			} else if (ex.startTop) {
				fail("Bailed out of the rep");
			} else {
				ending = true;
			}
		}
	}

	private void bottomContact(float speed) {
		if (ex == Exercise.DEADLIFT) {
			sound(IronPath.SND_DROP, Mth.clamp(0.25f + speed * 0.6f, 0.2f, 1f), 1f);
		} else if (ex.kind == Exercise.LoadKind.STACK) {
			sound(IronPath.SND_STACK, 0.6f, 1f);
		}
	}

	private void updateBalance(boolean resting) {
		if (ex.stability <= 0f) return;
		if (resting && Math.abs(v) < 0.01f) {
			balance *= 0.85f;
			balanceVel = 0;
			return;
		}
		float core = 1f - 0.5f * data.level(Muscle.CORE) / 100f;
		float amp = ex.stability * (0.002f + 0.011f * fraction * fraction + 0.012f * fatigue) * core * (chalked ? 0.7f : 1f);
		balanceVel += (athlete.getRandom().nextFloat() - 0.5f) * 2f * amp + balance * 0.008f * ex.stability;
		if ((input & IN_LEFT) != 0) balanceVel -= 0.02f;
		if ((input & IN_RIGHT) != 0) balanceVel += 0.02f;
		balanceVel *= 0.88f;
		balance += balanceVel;
		if (Math.abs(balance) >= 1f) {
			balance = Math.signum(balance);
			balanceVel = 0;
			if (ex.kind == Exercise.LoadKind.BARBELL && fraction > 0.6f && !assisted) fail("Lost balance");
		}
		if (meet && Math.abs(balance) > 0.85f) fault("Unsteady bar", false);
	}

	private void completeRep() {
		reps++;
		float form = repFormTicks == 0 ? 1f : repFormSum / repFormTicks;
		formSum += form;
		formReps++;
		repFormSum = 0;
		repFormTicks = 0;
		grunted = false;
		float proximity = Mth.clamp(1f - (repsInReserve() - 4f) / 8f, 0.3f, 1f);
		float intensity = Mth.clamp((fraction - 0.25f) / 0.45f, 0.05f, 1f) * (fraction >= 0.85f ? 1.15f : 1f);
		float xp = 12f * intensity * proximity * (0.6f + 0.5f * form) * xpBoost * (assisted ? 1.3f : 1f);
		grant(xp);
		data.totalReps++;
		if (athlete instanceof ServerPlayer sp) sp.causeFoodExhaustion(0.3f * Math.min(1.2f, fraction));
		if (ex.kind == Exercise.LoadKind.BARBELL) sound(IronPath.SND_RATTLE, 0.45f, 0.9f + athlete.getRandom().nextFloat() * 0.3f);
		sound(IronPath.SND_EXHALE, 0.5f, 0.9f + athlete.getRandom().nextFloat() * 0.2f);
		if (assisted) {
			assisted = false;
			if (ex.startTop) setPhase(Phase.RACKING); else ending = true;
		}
	}

	private void grant(float xp) {
		for (int i = 0; i < Muscle.COUNT; i++) {
			float w = ex.weights[i];
			if (w <= 0) continue;
			float g = xp * w * (1f - 0.8f * data.soreness[i]);
			data.xp[i] = Math.min(AthleteData.xpForLevel(AthleteData.MAX_LEVEL), data.xp[i] + g);
			gained[i] += g;
			data.soreness[i] = Math.min(1f, data.soreness[i] + 0.011f * w * (0.5f + Math.min(1f, fraction)));
		}
	}

	private void fail(String reason) {
		failed = true;
		failReason = reason;
		// A missed rep still trained the muscles that tried to move it.
		if (!meet) grant(6f * Mth.clamp((fraction - 0.25f) / 0.45f, 0.05f, 1f) * xpBoost);
		sound(IronPath.SND_FAIL, 0.9f, 1f);
		tell(reason);
		setPhase(Phase.FAILING);
	}

	// --- competition rules -------------------------------------------------------------------------------

	private void meetRules() {
		if (ex != Exercise.DEADLIFT && !startGiven) {
			if (phaseTicks >= 40) {
				startGiven = true;
				command(CMD_START);
			} else if (p < 0.93f) {
				fault("Started before the command", true);
			}
		}
		if (ex == Exercise.BENCH_PRESS && startGiven && !pressGiven) {
			if (p <= 0.03f && Math.abs(v) < 0.02f) {
				if (++stillTicks >= 12) {
					pressGiven = true;
					command(CMD_PRESS);
				}
			} else {
				stillTicks = 0;
				if (reachedBottom && p > 0.12f && reps == 0 && !attemptOver) fault("Pressed before the command", true);
			}
		}
		if (reps == 0 && reachedBottom && !attemptOver) {
			if (p <= DEPTH) peak = p;
			peak = Math.max(peak, p);
			if (p < peak - 0.06f) fault("Bar moved down during the lift", true);
		}
		if ((reps > 0 || attemptOver) && !finalGiven) {
			if (p >= 0.97f) {
				if (++topTicks >= 16) {
					finalGiven = true;
					command(ex == Exercise.DEADLIFT ? CMD_DOWN : CMD_RACK);
				}
			} else if (p < 0.93f) {
				fault(ex == Exercise.DEADLIFT ? "Lowered before the DOWN command" : "Lost lockout before the RACK command", true);
				finalGiven = true;
			}
		}
		if (finalGiven && ex == Exercise.DEADLIFT && p <= 0.02f) setPhase(Phase.RACKING);
	}

	private void command(int cmd) {
		command = cmd;
		SoundEvent s = switch (cmd) {
			case CMD_START -> ex == Exercise.SQUAT ? IronPath.SND_CMD_SQUAT : IronPath.SND_CMD_START;
			case CMD_PRESS -> IronPath.SND_CMD_PRESS;
			case CMD_RACK -> IronPath.SND_CMD_RACK;
			default -> IronPath.SND_CMD_DOWN;
		};
		sound(s, 1.4f, 1f);
	}

	private void fault(String reason, boolean major) {
		if (faults.contains(reason)) return;
		faults.add(reason);
		if (major) majorFault = true;
	}

	private void judge() {
		judged = true;
		if (failed || reps < 1) {
			goodLift = false;
			whiteLights = 0;
			if (failed && !faults.contains(failReason)) faults.add(failReason);
		} else if (majorFault) {
			goodLift = false;
			whiteLights = faults.size() == 1 && faults.get(0).equals("Not deep enough") ? 1 : 0;
		} else {
			goodLift = true;
			whiteLights = faults.isEmpty() ? 3 : 2;
		}
	}

	private void sound(SoundEvent event, float volume, float pitch) {
		IronPath.sound(level, pos, event, volume, pitch);
	}

	private void tell(String message) {
		if (athlete instanceof ServerPlayer sp) sp.displayClientMessage(Component.literal(message), true);
	}
}
