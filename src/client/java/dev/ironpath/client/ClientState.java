package dev.ironpath.client;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import dev.ironpath.block.StationBlock;
import dev.ironpath.block.StationBlockEntity;
import dev.ironpath.client.anim.AthleteRig;
import dev.ironpath.client.anim.Physique;
import dev.ironpath.client.anim.Pose;
import dev.ironpath.client.anim.Poses;
import dev.ironpath.client.render.StationModels;
import dev.ironpath.core.AthleteData;
import dev.ironpath.core.Exercise;
import dev.ironpath.core.LiftSession;
import dev.ironpath.core.StationType;
import dev.ironpath.entity.GymNpc;
import dev.ironpath.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Client-side mirror of what the server tells us: our own stats, other athletes' builds and running sets. */
public final class ClientState {
	public static AthleteData data = new AthleteData();
	public static final Map<Integer, float[]> PHYSIQUES = new HashMap<>();
	public static final Map<Integer, Session> SESSIONS = new HashMap<>();
	public static int verdictTicks, verdictWhite;
	public static boolean verdictGood;
	private static final Map<Integer, Physique> NPC_PHYSIQUES = new HashMap<>();

	private ClientState() { }

	public static final class Session {
		public int entityId;
		public Exercise ex;
		public BlockPos pos;
		public float selected, load, max, p, prevP, v, balance, prevBalance, fatigue, reserve;
		public int reps, phase, command, age, phaseAge, silentTicks;
		public boolean meet;
		private long frameStamp = -1;
		private float framePartial;
		private Pose pose;
		private AthleteRig.Bones bones;
		private Physique physique;

		void update(Net.SessionState s) {
			boolean fresh = ex == null;
			entityId = s.entityId();
			ex = Exercise.ALL[Mth.clamp(s.exercise(), 0, Exercise.ALL.length - 1)];
			pos = s.pos();
			selected = s.selected();
			load = s.load();
			max = s.max();
			prevP = fresh ? s.p() : p;
			p = s.p();
			v = s.v();
			prevBalance = fresh ? s.balance() : balance;
			balance = s.balance();
			fatigue = s.fatigue();
			reserve = s.reserve();
			reps = s.reps();
			if (phase != s.phase()) phaseAge = 0;
			phase = s.phase();
			command = s.command();
			meet = s.meet();
			silentTicks = 0;
		}

		public float p(float partial) {
			return Mth.lerp(partial, prevP, p);
		}

		public float yaw() {
			Level level = Minecraft.getInstance().level;
			if (level == null) return 0;
			BlockState state = level.getBlockState(pos);
			return state.hasProperty(StationBlock.FACING) ? state.getValue(StationBlock.FACING).toYRot() : 0f;
		}

		public StationType station() {
			Level level = Minecraft.getInstance().level;
			if (level != null && level.getBlockState(pos).getBlock() instanceof StationBlock sb) return sb.type;
			return ex.station;
		}

		/** How far the bar has travelled from the hooks into the athlete's hands (0 racked, 1 in position). */
		public float carry(float partial) {
			if (phase == LiftSession.Phase.SETUP.ordinal()) return Mth.clamp((phaseAge + partial) / 12f, 0f, 1f);
			if (phase == LiftSession.Phase.RACKING.ordinal() || phase == LiftSession.Phase.DONE.ordinal()) {
				return 1f - Mth.clamp((phaseAge + partial) / 10f, 0f, 1f);
			}
			return 1f;
		}

		private void compute(float partial) {
			Minecraft mc = Minecraft.getInstance();
			long stamp = mc.level == null ? 0 : mc.level.getGameTime();
			if (pose != null && stamp == frameStamp && partial == framePartial) return;
			frameStamp = stamp;
			framePartial = partial;
			Entity e = mc.level == null ? null : mc.level.getEntity(entityId);
			physique = physiqueOf(e);
			float time = age + partial;
			float strain = phase == LiftSession.Phase.LIFT.ordinal() && load / Math.max(1f, max) > 0.7f
					? Mth.clamp(1f - Math.abs(v) * 2.5f, 0f, 1f) * (p > 0.03f && p < 0.97f ? 1f : 0f) : 0f;
			pose = Poses.exercise(ex, p(partial), physique, Mth.lerp(partial, prevBalance, balance), strain, time);
			float carry = carry(partial);
			if (carry < 1f && pose.hasBar && ex.kind == Exercise.LoadKind.BARBELL) {
				int mode = mc.level != null && mc.level.getBlockEntity(pos) instanceof StationBlockEntity be ? be.mode : 0;
				float[] rack = StationModels.rackPosition(station(), mode);
				if (rack != null) {
					float t = carry * carry * (3f - 2f * carry);
					float dy = (rack[0] - pose.bar.y) * (1f - t), dz = (rack[1] - pose.bar.z) * (1f - t);
					pose.bar.add(0, dy, dz);
					pose.handL.add(0, dy, dz);
					pose.handR.add(0, dy, dz);
					pose.barRoll *= t;
				}
			}
			bones = AthleteRig.solve(pose, physique);
		}

		public Pose pose(float partial) {
			compute(partial);
			return pose;
		}

		public AthleteRig.Bones bones(float partial) {
			compute(partial);
			return bones;
		}

		public Physique physique(float partial) {
			compute(partial);
			return physique;
		}
	}

	public static Physique physiqueOf(Entity e) {
		Minecraft mc = Minecraft.getInstance();
		if (e instanceof GymNpc npc) {
			return NPC_PHYSIQUES.computeIfAbsent(npc.profileIndex(), k -> Physique.of(npc.profile().stats().levels()));
		}
		if (e instanceof Player) {
			if (e == mc.player) return Physique.of(data.levels());
			float[] levels = PHYSIQUES.get(e.getId());
			if (levels != null) return Physique.of(levels);
		}
		return Physique.BASE;
	}

	public static Session session(Entity e) {
		return e == null ? null : SESSIONS.get(e.getId());
	}

	public static Session local() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player == null ? null : SESSIONS.get(mc.player.getId());
	}

	public static Session at(BlockPos pos) {
		for (Session s : SESSIONS.values()) if (s.pos.equals(pos)) return s;
		return null;
	}

	public static void onState(Net.SessionState s) {
		SESSIONS.computeIfAbsent(s.entityId(), k -> new Session()).update(s);
	}

	public static void tick() {
		if (verdictTicks > 0) verdictTicks--;
		Iterator<Session> it = SESSIONS.values().iterator();
		while (it.hasNext()) {
			Session s = it.next();
			s.age++;
			s.phaseAge++;
			if (++s.silentTicks > 15) it.remove();
		}
	}

	public static void reset() {
		SESSIONS.clear();
		PHYSIQUES.clear();
		data = new AthleteData();
	}
}
