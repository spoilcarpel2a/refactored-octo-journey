package dev.ironpath.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import dev.ironpath.core.AthleteData;
import dev.ironpath.core.Exercise;
import dev.ironpath.core.LiftSession;
import dev.ironpath.core.StationType;
import dev.ironpath.server.Dialogs;
import dev.ironpath.server.SessionManager;
import dev.ironpath.world.GymState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class GymNpc extends PathfinderMob {
	private static final EntityDataAccessor<Integer> PROFILE = SynchedEntityData.defineId(GymNpc.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> SITTING = SynchedEntityData.defineId(GymNpc.class, EntityDataSerializers.BOOLEAN);

	private BlockPos home = BlockPos.ZERO;
	private float homeYaw;
	private AthleteData stats;
	private UUID spotTarget;
	private int spotTicks;

	private LiftSession session;
	private BlockPos station;
	private Exercise exercise;
	private int setsLeft;
	private int targetReps;
	private int restTicks;
	private int cooldown = 100;
	private int travelTicks;
	private boolean lowering;
	private int pause;

	public GymNpc(EntityType<? extends GymNpc> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.28);
	}

	public void configure(int profile, BlockPos home, float yaw, boolean sitting) {
		entityData.set(PROFILE, profile);
		entityData.set(SITTING, sitting);
		this.home = home.immutable();
		this.homeYaw = yaw;
		this.stats = null;
		this.cooldown = 60 + random.nextInt(300);
		setCustomName(Component.literal(profile().name()));
		restrictTo(home, 16);
	}

	public NpcProfile profile() {
		int i = entityData.get(PROFILE);
		return NpcProfile.ALL[Math.max(0, Math.min(NpcProfile.ALL.length - 1, i))];
	}

	public int profileIndex() {
		return entityData.get(PROFILE);
	}

	public boolean isSitting() {
		return entityData.get(SITTING);
	}

	public AthleteData stats() {
		if (stats == null) stats = profile().stats();
		return stats;
	}

	public boolean isSpotting(Player player) {
		return spotTarget != null && spotTarget.equals(player.getUUID()) && distanceToSqr(player) < 36;
	}

	/** Returns false when the lifter is busy with a set of their own. */
	public boolean startSpotting(Player player) {
		if (session != null) return false;
		abandonStation();
		spotTarget = player.getUUID();
		spotTicks = 1800;
		return true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(PROFILE, 0);
		builder.define(SITTING, false);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7) {
			@Override
			public boolean canUse() {
				return mayWander() && super.canUse();
			}

			@Override
			public boolean canContinueToUse() {
				return mayWander() && super.canContinueToUse();
			}
		});
		goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 6f));
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
	}

	private boolean mayWander() {
		return profile().role() == NpcProfile.Role.LIFTER && session == null && station == null && spotTarget == null
				&& restTicks <= 0;
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel level)) return;
		if (isSitting()) {
			setPos(home.getX() + 0.5, getY(), home.getZ() + 0.5);
			setYRot(homeYaw);
			setYBodyRot(homeYaw);
			return;
		}
		if (profile().role() != NpcProfile.Role.LIFTER) {
			if (tickCount % 40 == 0 && distanceToSqr(Vec3.atBottomCenterOf(home)) > 2.25) {
				getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.8);
			} else if (getNavigation().isDone()) {
				setYBodyRot(homeYaw);
			}
			return;
		}
		if (spotTarget != null) {
			Player target = level.getPlayerByUUID(spotTarget);
			if (target == null || --spotTicks <= 0 || distanceToSqr(target) > 30 * 30) {
				spotTarget = null;
			} else {
				if (tickCount % 10 == 0) {
					if (distanceToSqr(target) > 6.25) getNavigation().moveTo(target, 1.0); else getNavigation().stop();
				}
				getLookControl().setLookAt(target, 30f, 30f);
			}
			return;
		}
		if (session != null) {
			drive();
			return;
		}
		if (restTicks > 0) {
			getNavigation().stop();
			if (--restTicks == 0) startSet(level);
			return;
		}
		if (cooldown > 0) {
			cooldown--;
			return;
		}
		if (station == null) {
			pickStation(level);
			return;
		}
		if (SessionManager.stationAt(level, station) == null || ++travelTicks > 500) {
			abandonStation();
			return;
		}
		Vec3 anchor = SessionManager.anchor(level, station, exercise);
		if (distanceToSqr(anchor) < 2.6) {
			startSet(level);
		} else if (travelTicks % 20 == 1) {
			getNavigation().moveTo(anchor.x, anchor.y, anchor.z, 0.8);
		}
	}

	private void pickStation(ServerLevel level) {
		List<BlockPos> free = new ArrayList<>();
		for (BlockPos p : GymState.get(level.getServer()).stations) {
			if (p.distSqr(home) > 60 * 60 || !level.isLoaded(p)) continue;
			StationType type = SessionManager.stationAt(level, p);
			if (type == null || type == StationType.COMPETITION || SessionManager.occupant(p) != null) continue;
			free.add(p);
		}
		if (free.isEmpty()) {
			cooldown = 200;
			return;
		}
		BlockPos pick = free.get(random.nextInt(free.size()));
		if (!SessionManager.reserve(pick, this)) return;
		station = pick;
		List<Exercise> options = SessionManager.stationAt(level, pick).exercises();
		exercise = options.get(random.nextInt(options.size()));
		setsLeft = 2 + random.nextInt(3);
		travelTicks = 0;
	}

	private void startSet(ServerLevel level) {
		if (station == null) return;
		AthleteData d = stats();
		d.sleepRecover();
		float fraction = 0.6f + random.nextFloat() * 0.22f;
		float load = d.loadForFraction(exercise, fraction);
		float real = d.movedLoad(exercise, load) / d.currentMax(exercise);
		targetReps = Math.max(2, Math.min(12, AthleteData.repsPossible(real) - 2 - random.nextInt(2)));
		getNavigation().stop();
		session = SessionManager.start(this, d, station, exercise, load, false);
		if (session == null) {
			abandonStation();
			return;
		}
		lowering = exercise.startTop;
		pause = 10;
	}

	private void drive() {
		LiftSession s = session;
		int in = 0;
		if (s.phase == LiftSession.Phase.LIFT) {
			if (pause > 0) {
				pause--;
			} else if (s.reps >= targetReps) {
				in |= s.atStart() ? LiftSession.IN_RACK : LiftSession.IN_DOWN;
			} else if (lowering) {
				in |= LiftSession.IN_DOWN;
				if (s.p <= 0.03f) {
					lowering = false;
					pause = exercise.startTop ? 2 : 8;
				}
			} else {
				in |= LiftSession.IN_UP;
				if (s.p >= 0.99f) {
					lowering = true;
					pause = exercise.startTop ? 8 : 3;
				}
			}
			if (s.balance > 0.1f) in |= LiftSession.IN_LEFT;
			else if (s.balance < -0.1f) in |= LiftSession.IN_RIGHT;
		}
		s.input = in;
	}

	public void onSessionEnd(LiftSession s) {
		session = null;
		setsLeft--;
		if (setsLeft > 0 && station != null) {
			restTicks = 140 + random.nextInt(160);
			Vec3 rest = restPosition();
			setPos(rest.x, rest.y, rest.z);
		} else {
			abandonStation();
		}
	}

	private Vec3 restPosition() {
		ServerLevel level = (ServerLevel) level();
		Vec3 a = SessionManager.anchor(level, station, exercise);
		Direction f = Direction.fromYRot(SessionManager.yaw(level, station));
		double shift = exercise.station == StationType.BENCH ? 1.25 : exercise.station == StationType.LAT_MACHINE ? -0.9 : 0;
		return a.add(f.getStepX() * shift, 0, f.getStepZ() * shift);
	}

	private void abandonStation() {
		SessionManager.release(this);
		station = null;
		restTicks = 0;
		cooldown = 200 + random.nextInt(500);
	}

	@Override
	public void remove(RemovalReason reason) {
		if (!level().isClientSide) SessionManager.abort(this);
		super.remove(reason);
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp) {
			getLookControl().setLookAt(player, 30f, 30f);
			Dialogs.open(sp, this);
		}
		return InteractionResult.sidedSuccess(level().isClientSide);
	}

	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity entity) { }

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("Profile", entityData.get(PROFILE));
		tag.putBoolean("Sitting", entityData.get(SITTING));
		tag.putLong("Home", home.asLong());
		tag.putFloat("HomeYaw", homeYaw);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		entityData.set(PROFILE, tag.getInt("Profile"));
		entityData.set(SITTING, tag.getBoolean("Sitting"));
		home = BlockPos.of(tag.getLong("Home"));
		homeYaw = tag.getFloat("HomeYaw");
		restrictTo(home, 16);
	}
}
