package dev.ironpath.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import dev.ironpath.IronPath;
import dev.ironpath.block.StationBlockEntity;
import dev.ironpath.core.AthleteData;
import dev.ironpath.core.Exercise;
import dev.ironpath.core.LiftSession;
import dev.ironpath.core.StationType;
import dev.ironpath.net.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Runs powerlifting meets: three attempts each in squat, bench press and deadlift, ranked by total. */
public final class MeetManager {
	public static final Exercise[] LIFTS = {Exercise.SQUAT, Exercise.BENCH_PRESS, Exercise.DEADLIFT};
	private static final float[] MEAN_TOTAL = {265f, 430f, 600f, 770f};
	private static final float[] SPREAD = {30f, 35f, 40f, 45f};
	private static final String[][] RIVALS = {
			{"Jax Moreno", "Tom Bell", "Sora Aoki", "Eli Frost", "Marek Novak", "Dan Pike", "Owen Reyes"},
			{"Priya Nair", "Hank Dalton", "Lena Vogel", "Cole Briggs", "Ivan Petrov", "Sam Okoye", "Rui Costa"},
			{"Dmitri Volkov", "Andre Santos", "Kenji Mori", "Lars Eriksen", "Felix Baum", "Noah Adeyemi", "Mateo Ruiz"},
			{"Big Ron Castell", "Yusuf Demir", "Bjorn Haugen", "Taini Whitecloud", "Viktor Sokolov", "Kwame Mensah", "Liu Wei"}};
	private static final Map<UUID, Meet> MEETS = new HashMap<>();

	private static final class Meet {
		int tier;
		BlockPos pos;
		int lift;
		int attempt;
		final float[] weights = new float[9];
		final int[] results = new int[9];
		boolean lifting;
		int delay;
	}

	private MeetManager() { }

	public static void clear() {
		MEETS.clear();
	}

	public static boolean inMeet(ServerPlayer player) {
		return MEETS.containsKey(player.getUUID());
	}

	public static void interact(ServerPlayer player, BlockPos pos) {
		Meet meet = MEETS.get(player.getUUID());
		if (meet != null) {
			if (!meet.lifting && meet.delay <= 0) sendState(player, meet);
			return;
		}
		openMenu(player, pos);
	}

	public static void openMenu(ServerPlayer player, BlockPos pos) {
		AthleteData d = IronPath.data(player);
		Net.syncSelf(player);
		CompoundTag tag = new CompoundTag();
		tag.putLong("pos", pos.asLong());
		tag.putInt("tier", d.tier);
		Net.send(player, "meet_menu", tag);
	}

	public static void start(ServerPlayer player, BlockPos pos, int tier) {
		AthleteData d = IronPath.data(player);
		if (MEETS.containsKey(player.getUUID()) || tier < 0 || tier > Math.min(3, d.tier)) return;
		if (SessionManager.stationAt(player.serverLevel(), pos) != StationType.COMPETITION) return;
		if (player.distanceToSqr(Vec3.atCenterOf(pos)) > 400) return;
		for (Meet other : MEETS.values()) {
			if (other.pos.equals(pos)) {
				player.displayClientMessage(Component.literal("Another meet is running on this platform"), true);
				return;
			}
		}
		Meet meet = new Meet();
		meet.tier = tier;
		meet.pos = pos.immutable();
		MEETS.put(player.getUUID(), meet);
		d.sleepRecoverSetOnly();
		player.sendSystemMessage(Component.literal(AthleteData.TIER_NAMES[tier] + " - three attempts each in squat, bench press and deadlift.")
				.withStyle(ChatFormatting.GOLD));
		sendState(player, meet);
	}

	private static float minimum(Meet meet) {
		if (meet.attempt == 0) return 20f;
		int prev = meet.lift * 3 + meet.attempt - 1;
		return meet.weights[prev] + (meet.results[prev] == 1 ? 2.5f : 0f);
	}

	private static void sendState(ServerPlayer player, Meet meet) {
		AthleteData d = IronPath.data(player);
		Exercise ex = LIFTS[meet.lift];
		float min = minimum(meet);
		float suggested;
		if (meet.attempt == 0) {
			suggested = (float) Math.floor(d.currentMax(ex) * 0.88f / 2.5f) * 2.5f;
		} else {
			int prev = meet.lift * 3 + meet.attempt - 1;
			suggested = meet.results[prev] == 1
					? (float) Math.round(meet.weights[prev] * 1.045f / 2.5f) * 2.5f : meet.weights[prev];
		}
		CompoundTag tag = new CompoundTag();
		tag.putInt("tier", meet.tier);
		tag.putInt("lift", meet.lift);
		tag.putInt("attempt", meet.attempt);
		tag.putFloat("min", min);
		tag.putFloat("suggested", Math.max(min, Math.max(20f, suggested)));
		tag.putFloat("max", d.currentMax(ex));
		tag.putIntArray("results", meet.results);
		int[] bits = new int[9];
		for (int i = 0; i < 9; i++) bits[i] = Float.floatToIntBits(meet.weights[i]);
		tag.putIntArray("weights", bits);
		Net.send(player, "meet_state", tag);
	}

	public static void attempt(ServerPlayer player, float load) {
		Meet meet = MEETS.get(player.getUUID());
		if (meet == null || meet.lifting || meet.delay > 0) return;
		ServerLevel level = player.serverLevel();
		Exercise ex = LIFTS[meet.lift];
		float weight = Math.max(minimum(meet), ex.clampLoad(load));
		if (level.getBlockEntity(meet.pos) instanceof StationBlockEntity be) be.set(weight, meet.lift);
		LiftSession s = SessionManager.start(player, IronPath.data(player), meet.pos, ex, weight, true);
		if (s == null) {
			player.displayClientMessage(Component.literal("The platform is not free yet"), true);
			sendState(player, meet);
			return;
		}
		meet.weights[meet.lift * 3 + meet.attempt] = weight;
		meet.lifting = true;
		player.sendSystemMessage(Component.literal("The bar is loaded: " + ex.label + ", attempt " + (meet.attempt + 1) + ", "
				+ Exercise.fmt(weight) + " kg").withStyle(ChatFormatting.YELLOW));
	}

	public static void onResult(ServerPlayer player, LiftSession s) {
		Meet meet = MEETS.get(player.getUUID());
		if (meet == null) return;
		meet.lifting = false;
		meet.results[meet.lift * 3 + meet.attempt] = s.goodLift ? 1 : 2;
		ServerLevel level = player.serverLevel();
		MutableComponent lights = Component.empty();
		for (int i = 0; i < 3; i++) {
			lights.append(Component.literal("\u25CF ").withStyle(i < s.whiteLights ? ChatFormatting.WHITE : ChatFormatting.RED));
		}
		lights.append(Component.literal(s.goodLift ? "Good lift! " + Exercise.fmt(s.selected) + " kg" : "No lift")
				.withStyle(s.goodLift ? ChatFormatting.GREEN : ChatFormatting.RED));
		if (!s.faults.isEmpty()) lights.append(Component.literal(" - " + String.join(", ", s.faults)).withStyle(ChatFormatting.GRAY));
		player.sendSystemMessage(lights);
		IronPath.sound(level, meet.pos, s.goodLift ? IronPath.SND_BELL : IronPath.SND_BUZZER, 1.2f, 1f);
		IronPath.sound(level, meet.pos, s.goodLift ? IronPath.SND_GOOD_LIFT : IronPath.SND_NO_LIFT, 1.4f, 1f);
		IronPath.sound(level, meet.pos, s.goodLift ? IronPath.SND_CHEER : IronPath.SND_AWW, 1.2f, 1f);
		CompoundTag verdict = new CompoundTag();
		verdict.putInt("white", s.whiteLights);
		verdict.putBoolean("good", s.goodLift);
		Net.send(player, "meet_verdict", verdict);
		meet.delay = 70;
	}

	public static void tick(MinecraftServer server) {
		if (MEETS.isEmpty()) return;
		for (Map.Entry<UUID, Meet> e : new ArrayList<>(MEETS.entrySet())) {
			ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
			Meet meet = e.getValue();
			if (player == null || player.distanceToSqr(Vec3.atCenterOf(meet.pos)) > 48 * 48) {
				MEETS.remove(e.getKey());
				if (player != null) player.sendSystemMessage(Component.literal("You left the venue and withdrew from the meet."));
				continue;
			}
			if (meet.delay > 0 && --meet.delay == 0) advance(player, meet);
		}
	}

	private static void advance(ServerPlayer player, Meet meet) {
		meet.attempt++;
		if (meet.attempt >= 3) {
			meet.attempt = 0;
			meet.lift++;
		}
		if (meet.lift >= 3) {
			finish(player, meet);
		} else {
			sendState(player, meet);
		}
	}

	public static void cancel(ServerPlayer player, boolean notify) {
		Meet meet = MEETS.remove(player.getUUID());
		if (meet != null && notify) player.sendSystemMessage(Component.literal("You withdrew from the meet."));
	}

	private static float best(Meet meet, int lift) {
		float best = 0;
		for (int a = 0; a < 3; a++) if (meet.results[lift * 3 + a] == 1) best = Math.max(best, meet.weights[lift * 3 + a]);
		return best;
	}

	private record Row(String name, float mass, float squat, float bench, float deadlift, boolean you) {
		float total() {
			return squat <= 0 || bench <= 0 || deadlift <= 0 ? 0 : squat + bench + deadlift;
		}
	}

	private static float round(float kg) {
		return Math.round(kg / 2.5f) * 2.5f;
	}

	private static void finish(ServerPlayer player, Meet meet) {
		MEETS.remove(player.getUUID());
		AthleteData d = IronPath.data(player);
		ServerLevel level = player.serverLevel();
		Random r = new Random(level.getSeed() * 31 + meet.tier * 1009L + d.meets * 7919L);
		List<Row> rows = new ArrayList<>();
		for (String name : RIVALS[meet.tier]) {
			float total = MEAN_TOTAL[meet.tier] + SPREAD[meet.tier] * (float) Math.max(-1.8, Math.min(1.6, r.nextGaussian()));
			float sq = 0.36f + (r.nextFloat() - 0.5f) * 0.04f;
			float bp = 0.24f + (r.nextFloat() - 0.5f) * 0.04f;
			rows.add(new Row(name, 66f + r.nextFloat() * 50f, round(total * sq), round(total * bp), round(total * (1f - sq - bp)), false));
		}
		Row you = new Row(player.getName().getString(), d.bodyMass(), best(meet, 0), best(meet, 1), best(meet, 2), true);
		rows.add(you);
		rows.sort((a, b) -> a.total() != b.total() ? Float.compare(b.total(), a.total()) : Float.compare(a.mass(), b.mass()));
		int place = rows.indexOf(you) + 1;
		boolean bombed = you.total() <= 0;
		d.meets++;
		if (!bombed) d.bestTotal = Math.max(d.bestTotal, you.total());

		ListTag list = new ListTag();
		for (Row row : rows) {
			CompoundTag t = new CompoundTag();
			t.putString("name", row.name());
			t.putFloat("mass", row.mass());
			t.putFloat("s", row.squat());
			t.putFloat("b", row.bench());
			t.putFloat("d", row.deadlift());
			t.putFloat("total", row.total());
			t.putFloat("dots", AthleteData.dots(row.total(), row.mass()));
			t.putBoolean("you", row.you());
			list.add(t);
		}
		CompoundTag tag = new CompoundTag();
		tag.put("rows", list);
		tag.putInt("tier", meet.tier);
		tag.putInt("place", bombed ? 0 : place);
		String note;
		if (bombed) {
			note = "No valid lift in one discipline: no total. Open lighter next time.";
		} else if (place <= 3) {
			Item medal = place == 1 ? IronPath.MEDAL_GOLD : place == 2 ? IronPath.MEDAL_SILVER : IronPath.MEDAL_BRONZE;
			ItemStack stack = new ItemStack(medal);
			if (!player.getInventory().add(stack)) player.drop(stack, false);
			d.medals++;
			SessionManager.grant(player, "podium");
			IronPath.sound(level, meet.pos, IronPath.SND_CHEER, 1.6f, 1f);
			if (meet.tier == 3 && place == 1) {
				d.champion = true;
				ItemStack trophy = new ItemStack(IronPath.TROPHY);
				if (!player.getInventory().add(trophy)) player.drop(trophy, false);
				SessionManager.grant(player, "world_champion");
				level.playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
				level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1.5, player.getZ(), 200, 1.5, 1.5, 1.5, 0.4);
				note = "World Champion! The strongest lifter on the planet.";
			} else if (meet.tier < 3 && d.tier <= meet.tier) {
				d.tier = meet.tier + 1;
				note = "Podium finish. You qualified for the " + AthleteData.TIER_NAMES[d.tier] + ".";
			} else {
				note = meet.tier == 3 ? "On the world podium. Only gold makes you champion." : "Podium finish.";
			}
		} else {
			note = "Finish in the top three to qualify for the next level.";
		}
		tag.putString("note", note);
		Net.syncSelf(player);
		Net.send(player, "meet_results", tag);
	}
}
