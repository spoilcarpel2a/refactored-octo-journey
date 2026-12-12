package dev.ironpath.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.ironpath.IronPath;
import dev.ironpath.block.StationBlock;
import dev.ironpath.block.StationBlockEntity;
import dev.ironpath.core.AthleteData;
import dev.ironpath.core.Exercise;
import dev.ironpath.core.LiftSession;
import dev.ironpath.core.Muscle;
import dev.ironpath.core.StationType;
import dev.ironpath.entity.GymNpc;
import dev.ironpath.net.Net;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class SessionManager {
	/** Blocks per model pixel: the athlete rig and all equipment share this scale. */
	public static final float PIXEL = 0.9375f / 16f;
	private static final Map<Integer, LiftSession> SESSIONS = new HashMap<>();
	private static final Map<BlockPos, Integer> RESERVED = new HashMap<>();

	private SessionManager() { }

	public static void clear() {
		SESSIONS.clear();
		RESERVED.clear();
	}

	public static LiftSession of(Entity e) {
		return SESSIONS.get(e.getId());
	}

	public static Integer occupant(BlockPos pos) {
		for (LiftSession s : SESSIONS.values()) if (s.pos.equals(pos)) return s.athlete.getId();
		return RESERVED.get(pos);
	}

	public static boolean reserve(BlockPos pos, Entity e) {
		Integer who = occupant(pos);
		if (who != null && who != e.getId()) return false;
		RESERVED.put(pos.immutable(), e.getId());
		return true;
	}

	public static void release(Entity e) {
		RESERVED.values().removeIf(id -> id == e.getId());
	}

	public static StationType stationAt(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).getBlock() instanceof StationBlock sb ? sb.type : null;
	}

	public static Vec3 anchor(ServerLevel level, BlockPos pos, Exercise ex) {
		BlockState state = level.getBlockState(pos);
		Direction f = state.hasProperty(StationBlock.FACING) ? state.getValue(StationBlock.FACING) : Direction.SOUTH;
		float back = ex.station == StationType.DUMBBELLS ? -14f * PIXEL : 0f;
		return new Vec3(pos.getX() + 0.5 + f.getStepX() * back, pos.getY(), pos.getZ() + 0.5 + f.getStepZ() * back);
	}

	public static float yaw(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.hasProperty(StationBlock.FACING) ? state.getValue(StationBlock.FACING).toYRot() : 0f;
	}

	public static void interact(ServerPlayer player, BlockPos pos) {
		if (SESSIONS.containsKey(player.getId())) return;
		ServerLevel level = player.serverLevel();
		StationType type = stationAt(level, pos);
		if (type == null) return;
		Integer who = occupant(pos);
		if (who != null && who != player.getId()) {
			Entity e = level.getEntity(who);
			String name = e == null ? "Someone" : e.getName().getString();
			player.displayClientMessage(Component.literal(name + " is using this station"), true);
			return;
		}
		if (type == StationType.COMPETITION) {
			MeetManager.interact(player, pos);
			return;
		}
		Net.syncSelf(player);
		CompoundTag tag = new CompoundTag();
		tag.putLong("pos", pos.asLong());
		Net.send(player, "open_station", tag);
	}

	public static void startPlayer(ServerPlayer player, BlockPos pos, Exercise ex, float load) {
		if (player.distanceToSqr(Vec3.atCenterOf(pos)) > 64 || MeetManager.inMeet(player)) return;
		StationType type = stationAt(player.serverLevel(), pos);
		if (type == null || type == StationType.COMPETITION || !type.supports(ex)) return;
		if (start(player, IronPath.data(player), pos, ex, load, false) == null) {
			player.displayClientMessage(Component.literal("This station is in use right now"), true);
		}
	}

	public static LiftSession start(LivingEntity athlete, AthleteData data, BlockPos pos, Exercise ex, float load, boolean meet) {
		if (!(athlete.level() instanceof ServerLevel level) || SESSIONS.containsKey(athlete.getId())) return null;
		Integer who = occupant(pos);
		if (who != null && who != athlete.getId()) return null;
		long now = level.getGameTime();
		data.recover(now);
		float selected = ex.clampLoad(load);
		LiftSession s = new LiftSession(athlete, data, level, pos.immutable(), ex, selected, meet);
		s.chalked = data.chalkUntil > now;
		if (data.proteinUntil > now) s.xpBoost *= 1.25f;
		if (athlete instanceof ServerPlayer sp) {
			if (sp.getFoodData().getFoodLevel() <= 6) {
				s.xpBoost *= 0.7f;
				sp.displayClientMessage(Component.literal("You are running on empty - eat to grow"), true);
			}
			for (GymNpc npc : level.getEntitiesOfClass(GymNpc.class, sp.getBoundingBox().inflate(5))) {
				if (npc.isSpotting(sp)) s.spotted = true;
			}
			sp.stopRiding();
			Vec3 a = anchor(level, pos, ex);
			sp.teleportTo(level, a.x, a.y, a.z, yaw(level, pos), 0f);
		}
		if (ex.kind == Exercise.LoadKind.BARBELL && level.getBlockEntity(pos) instanceof StationBlockEntity be) {
			be.set(selected, be.mode);
		}
		SESSIONS.put(athlete.getId(), s);
		return s;
	}

	public static void input(ServerPlayer player, int flags) {
		LiftSession s = SESSIONS.get(player.getId());
		if (s != null) s.input = flags;
	}

	public static void abort(Entity e) {
		LiftSession s = SESSIONS.remove(e.getId());
		if (s != null) broadcastEnd(s);
		release(e);
	}

	public static void tick(MinecraftServer server) {
		if (SESSIONS.isEmpty()) return;
		List<LiftSession> done = new ArrayList<>();
		for (LiftSession s : new ArrayList<>(SESSIONS.values())) {
			LivingEntity a = s.athlete;
			if (!a.isAlive() || a.isRemoved() || a.level() != s.level || stationAt(s.level, s.pos) == null) {
				SESSIONS.remove(a.getId());
				broadcastEnd(s);
				if (a instanceof ServerPlayer sp) MeetManager.cancel(sp, true);
				continue;
			}
			Vec3 anchor = anchor(s.level, s.pos, s.ex);
			if (a instanceof ServerPlayer sp) {
				if (sp.position().distanceToSqr(anchor) > 0.01) sp.teleportTo(anchor.x, anchor.y, anchor.z);
			} else {
				a.setPos(anchor);
				a.setDeltaMovement(Vec3.ZERO);
				float yaw = yaw(s.level, s.pos);
				a.setYRot(yaw);
				a.setYBodyRot(yaw);
				a.setYHeadRot(yaw);
			}
			s.tick();
			Net.SessionState packet = Net.SessionState.of(s);
			for (ServerPlayer viewer : s.level.players()) {
				if (viewer.distanceToSqr(anchor) < 80 * 80) ServerPlayNetworking.send(viewer, packet);
			}
			if (s.phase == LiftSession.Phase.DONE) done.add(s);
		}
		for (LiftSession s : done) {
			SESSIONS.remove(s.athlete.getId());
			broadcastEnd(s);
			finish(s);
		}
	}

	private static void broadcastEnd(LiftSession s) {
		CompoundTag tag = new CompoundTag();
		tag.putInt("id", s.athlete.getId());
		for (ServerPlayer viewer : s.level.players()) Net.send(viewer, "session_end", tag);
	}

	private static void finish(LiftSession s) {
		if (s.athlete instanceof GymNpc npc) {
			npc.onSessionEnd(s);
			return;
		}
		if (!(s.athlete instanceof ServerPlayer player)) return;
		AthleteData d = s.data;
		long now = s.level.getGameTime();
		int i = s.ex.ordinal();
		if (!s.meet) {
			d.setFatigue = s.fatigue;
			d.setTick = now;
			d.lastLoad[i] = s.selected;
		}
		boolean record = false;
		if (s.reps >= 1 && (!s.meet || s.goodLift)) {
			float e1rm = s.reps == 1 ? s.load : s.load * (1f + s.reps / 30f);
			if (e1rm > d.bestE1rm[i] + 0.01f) {
				record = d.bestE1rm[i] > 0;
				d.bestE1rm[i] = e1rm;
			}
			d.bestSingle[i] = Math.max(d.bestSingle[i], s.selected);
		}
		if (!s.meet) {
			MutableComponent line = Component.literal(s.ex.label + ": ").withStyle(ChatFormatting.GOLD)
					.append(Component.literal(s.reps + (s.reps == 1 ? " rep" : " reps") + " @ " + s.ex.describeLoad(s.selected)
							+ (s.failed ? " (" + s.failReason.toLowerCase() + ")" : "")
							+ ", form " + Math.round(s.formQuality() * 100) + "%").withStyle(ChatFormatting.WHITE));
			if (record) line.append(Component.literal("  New record!").withStyle(ChatFormatting.GREEN));
			player.sendSystemMessage(line);
			grant(player, "first_set");
			if (s.ex == Exercise.BENCH_PRESS && s.reps >= 1 && s.selected >= 100f) grant(player, "bench_100");
			if (s.ex == Exercise.DEADLIFT && s.reps >= 1 && s.selected >= 200f) grant(player, "deadlift_200");
			programProgress(player, d, s);
		}
		for (Muscle m : Muscle.ALL) {
			float g = s.gained[m.ordinal()];
			if (g <= 0) continue;
			int before = (int) AthleteData.levelForXp(d.xp[m.ordinal()] - g);
			int after = (int) d.level(m);
			if (after > before) {
				player.sendSystemMessage(Component.literal(m.label + " reached level " + after).withStyle(ChatFormatting.AQUA));
				s.level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.2f);
			}
		}
		Net.syncSelf(player);
		if (s.meet) MeetManager.onResult(player, s);
	}

	private static void programProgress(ServerPlayer player, AthleteData d, LiftSession s) {
		long day = s.level.getDayTime() / 24000L;
		if (!d.hasProgram(day)) return;
		for (int k = 0; k < 3; k++) {
			if (d.programExercise[k] != s.ex.ordinal() || d.programDone[k] >= d.programSets[k]) continue;
			if (s.reps >= d.programReps[k] && s.fraction >= 0.5f) {
				d.programDone[k]++;
				player.sendSystemMessage(Component.literal("Program: " + s.ex.label + " set " + d.programDone[k] + "/"
						+ d.programSets[k] + " done").withStyle(ChatFormatting.YELLOW));
				if (d.programComplete()) {
					player.sendSystemMessage(Component.literal("Program complete. Report to Coach Viktor.").withStyle(ChatFormatting.GREEN));
				}
			}
			break;
		}
	}

	public static void grant(ServerPlayer player, String name) {
		AdvancementHolder holder = player.server.getAdvancements().get(IronPath.id(name));
		if (holder != null) player.getAdvancements().award(holder, "done");
	}
}
