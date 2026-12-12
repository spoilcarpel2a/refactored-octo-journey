package dev.ironpath.net;

import dev.ironpath.IronPath;
import dev.ironpath.core.AthleteData;
import dev.ironpath.core.Exercise;
import dev.ironpath.core.LiftSession;
import dev.ironpath.entity.GymNpc;
import dev.ironpath.server.Dialogs;
import dev.ironpath.server.MeetManager;
import dev.ironpath.server.SessionManager;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

public final class Net {
	private Net() { }

	/** Per-tick state of a running set, sent to everyone near the station. */
	public record SessionState(int entityId, int exercise, BlockPos pos, float selected, float load, float max, float p,
			float v, float balance, float fatigue, int reps, int phase, int command, boolean meet, float reserve)
			implements CustomPacketPayload {
		public static final Type<SessionState> TYPE = new Type<>(IronPath.id("session"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SessionState> CODEC = CustomPacketPayload.codec(SessionState::write, SessionState::new);

		public SessionState(FriendlyByteBuf b) {
			this(b.readVarInt(), b.readByte(), b.readBlockPos(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(),
					b.readFloat(), b.readFloat(), b.readFloat(), b.readVarInt(), b.readByte(), b.readByte(), b.readBoolean(), b.readFloat());
		}

		public static SessionState of(LiftSession s) {
			return new SessionState(s.athlete.getId(), s.ex.ordinal(), s.pos, s.selected, s.load, s.max, s.p, s.v, s.balance,
					s.fatigue, s.reps, s.phase.ordinal(), s.command, s.meet, s.repsInReserve());
		}

		private void write(FriendlyByteBuf b) {
			b.writeVarInt(entityId);
			b.writeByte(exercise);
			b.writeBlockPos(pos);
			b.writeFloat(selected);
			b.writeFloat(load);
			b.writeFloat(max);
			b.writeFloat(p);
			b.writeFloat(v);
			b.writeFloat(balance);
			b.writeFloat(fatigue);
			b.writeVarInt(reps);
			b.writeByte(phase);
			b.writeByte(command);
			b.writeBoolean(meet);
			b.writeFloat(reserve);
		}

		@Override
		public Type<SessionState> type() {
			return TYPE;
		}
	}

	public record ToClient(String kind, CompoundTag tag) implements CustomPacketPayload {
		public static final Type<ToClient> TYPE = new Type<>(IronPath.id("to_client"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ToClient> CODEC = CustomPacketPayload.codec(
				(p, b) -> { b.writeUtf(p.kind); b.writeNbt(p.tag); }, b -> new ToClient(b.readUtf(), b.readNbt()));

		@Override
		public Type<ToClient> type() {
			return TYPE;
		}
	}

	public record ToServer(String kind, CompoundTag tag) implements CustomPacketPayload {
		public static final Type<ToServer> TYPE = new Type<>(IronPath.id("to_server"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ToServer> CODEC = CustomPacketPayload.codec(
				(p, b) -> { b.writeUtf(p.kind); b.writeNbt(p.tag); }, b -> new ToServer(b.readUtf(), b.readNbt()));

		@Override
		public Type<ToServer> type() {
			return TYPE;
		}
	}

	public record Input(int flags) implements CustomPacketPayload {
		public static final Type<Input> TYPE = new Type<>(IronPath.id("input"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Input> CODEC = CustomPacketPayload.codec(
				(p, b) -> b.writeByte(p.flags), b -> new Input(b.readByte()));

		@Override
		public Type<Input> type() {
			return TYPE;
		}
	}

	public static void registerCommon() {
		PayloadTypeRegistry.playS2C().register(SessionState.TYPE, SessionState.CODEC);
		PayloadTypeRegistry.playS2C().register(ToClient.TYPE, ToClient.CODEC);
		PayloadTypeRegistry.playC2S().register(ToServer.TYPE, ToServer.CODEC);
		PayloadTypeRegistry.playC2S().register(Input.TYPE, Input.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(Input.TYPE, (payload, ctx) ->
				ctx.server().execute(() -> SessionManager.input(ctx.player(), payload.flags())));
		ServerPlayNetworking.registerGlobalReceiver(ToServer.TYPE, (payload, ctx) ->
				ctx.server().execute(() -> handle(ctx.player(), payload.kind(), payload.tag() == null ? new CompoundTag() : payload.tag())));
	}

	private static void handle(ServerPlayer player, String kind, CompoundTag tag) {
		switch (kind) {
			case "start_set" -> {
				int ex = tag.getInt("ex");
				if (ex < 0 || ex >= Exercise.ALL.length) return;
				SessionManager.startPlayer(player, BlockPos.of(tag.getLong("pos")), Exercise.ALL[ex], tag.getFloat("load"));
			}
			case "npc" -> {
				Entity e = player.level().getEntity(tag.getInt("id"));
				if (e instanceof GymNpc npc && npc.distanceToSqr(player) < 64) Dialogs.option(player, npc, tag.getString("opt"));
			}
			case "meet_start" -> MeetManager.start(player, BlockPos.of(tag.getLong("pos")), tag.getInt("tier"));
			case "meet_attempt" -> MeetManager.attempt(player, tag.getFloat("load"));
			case "meet_cancel" -> MeetManager.cancel(player, true);
			default -> { }
		}
	}

	public static void send(ServerPlayer player, String kind, CompoundTag tag) {
		ServerPlayNetworking.send(player, new ToClient(kind, tag));
	}

	public static void syncSelf(ServerPlayer player) {
		AthleteData d = IronPath.data(player);
		d.recover(player.level().getGameTime());
		send(player, "athlete", d.toNbt());
	}

	public static void syncAll(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			syncSelf(p);
			float[] levels = IronPath.data(p).levels();
			int[] bits = new int[levels.length];
			for (int i = 0; i < bits.length; i++) bits[i] = Float.floatToIntBits(levels[i]);
			CompoundTag tag = new CompoundTag();
			tag.putInt("id", p.getId());
			tag.putIntArray("levels", bits);
			for (ServerPlayer other : p.serverLevel().players()) {
				if (other != p) send(other, "physique", tag);
			}
		}
	}
}
