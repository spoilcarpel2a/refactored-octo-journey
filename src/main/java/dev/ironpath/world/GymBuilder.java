package dev.ironpath.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.ironpath.IronPath;
import dev.ironpath.block.LockerBlock;
import dev.ironpath.block.StationBlock;
import dev.ironpath.core.StationType;
import dev.ironpath.entity.GymNpc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/** Builds the gym the player starts in: a 45 x 31 hall with training floor, competition hall and locker room. */
public final class GymBuilder {
	private static final int W = 45, D = 31, H = 7;

	private final ServerLevel level;
	private final BlockPos o;
	private final GymState state;

	private GymBuilder(ServerLevel level, BlockPos origin, GymState state) {
		this.level = level;
		this.o = origin;
		this.state = state;
	}

	public static void ensureBuilt(MinecraftServer server) {
		GymState state = GymState.get(server);
		if (state.built) return;
		ServerLevel level = server.overworld();
		BlockPos spawn = level.getSharedSpawnPos();
		int ox = spawn.getX() - 5, oz = spawn.getZ() - 2;
		List<Integer> heights = new ArrayList<>();
		for (int x = 0; x < W; x += 4) {
			for (int z = 0; z < D; z += 4) {
				level.getChunk((ox + x) >> 4, (oz + z) >> 4);
				heights.add(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ox + x, oz + z));
			}
		}
		Collections.sort(heights);
		int oy = Math.max(level.getSeaLevel() + 1, heights.get(heights.size() * 6 / 10));
		oy = Math.min(oy, level.getMaxBuildHeight() - 20);
		build(level, new BlockPos(ox, oy, oz));
	}

	public static void build(ServerLevel level, BlockPos origin) {
		GymState state = GymState.get(level.getServer());
		for (GymNpc old : level.getEntitiesOfClass(GymNpc.class, new AABB(state.origin).inflate(80))) {
			if (state.built) old.discard();
		}
		state.stations.clear();
		state.origin = origin;
		GymBuilder b = new GymBuilder(level, origin, state);
		b.shell();
		b.rooms();
		b.equipment();
		b.people();
		state.spawn = origin.offset(5, 0, 2);
		state.built = true;
		state.setDirty();
		level.setDefaultSpawnPos(state.spawn, 0f);
		level.getGameRules().getRule(GameRules.RULE_SPAWN_RADIUS).set(0, level.getServer());
		IronPath.LOG.info("Iron Path Gym built at {}", origin);
	}

	private BlockPos at(int x, int y, int z) {
		return o.offset(x, y, z);
	}

	private void set(int x, int y, int z, BlockState s) {
		level.setBlock(at(x, y, z), s, Block.UPDATE_CLIENTS);
	}

	private void set(int x, int y, int z, Block b) {
		set(x, y, z, b.defaultBlockState());
	}

	private void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
		BlockState s = b.defaultBlockState();
		for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) set(x, y, z, s);
	}

	private Block wallBlock(int y) {
		return y == 0 ? Blocks.GRAY_CONCRETE : y == 5 ? Blocks.RED_CONCRETE : Blocks.WHITE_CONCRETE;
	}

	private void wall(int x0, int z0, int x1, int z1) {
		for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = 0; y < H; y++) set(x, y, z, wallBlock(y));
	}

	private void shell() {
		fill(-4, 0, -4, W + 3, H + 6, D + 3, Blocks.AIR);
		// Foundation down to solid ground so the hall never floats.
		for (int x = -1; x <= W; x++) {
			for (int z = -1; z <= D; z++) {
				for (int y = -2; y > -30; y--) {
					BlockPos p = at(x, y, z);
					BlockState s = level.getBlockState(p);
					if (!(s.isAir() || s.canBeReplaced() || !s.getFluidState().isEmpty())) break;
					level.setBlock(p, Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
				}
			}
		}
		fill(-4, -1, -4, W + 3, -1, D + 3, Blocks.STONE_BRICKS);
		fill(0, -1, 0, W - 1, -1, D - 1, IronPath.RUBBER_FLOOR);
		wall(-1, -1, W, -1);
		wall(-1, D, W, D);
		wall(-1, -1, -1, D);
		wall(W, -1, W, D);
		fill(-1, H, -1, W, H, D, Blocks.SMOOTH_STONE);
		for (int x = 2; x < W; x += 4) for (int z = 2; z < D; z += 4) set(x, H, z, Blocks.SEA_LANTERN);
		BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15);
		for (int x = 1; x < W; x += 3) {
			for (int z = 1; z < D; z += 3) {
				set(x, H - 1, z, light);
				set(x, 3, z, light);
			}
		}
		// Windows along the street side and the east wall.
		for (int x = 12; x <= 43; x++) {
			if ((x - 12) % 8 < 6) for (int y = 1; y <= 4; y++) set(x, y, -1, Blocks.LIGHT_BLUE_STAINED_GLASS);
		}
		for (int z = 2; z <= 16; z++) {
			if ((z - 2) % 8 < 6) for (int y = 2; y <= 4; y++) set(W, y, z, Blocks.LIGHT_BLUE_STAINED_GLASS);
		}
	}

	private void door(int x, int z, Direction facing, DoorHingeSide hinge) {
		BlockState s = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HINGE, hinge);
		set(x, 0, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		set(x, 1, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
	}

	private void rooms() {
		// West strip: reception, locker room, warm-up room.
		wall(10, 0, 10, D - 1);
		wall(0, 9, 9, 9);
		wall(0, 19, 9, 19);
		fill(10, 0, 2, 10, 3, 5, Blocks.AIR);
		fill(10, 0, 24, 10, 2, 26, Blocks.AIR);
		door(7, 9, Direction.SOUTH, DoorHingeSide.LEFT);
		door(7, 19, Direction.SOUTH, DoorHingeSide.LEFT);
		door(10, 14, Direction.EAST, DoorHingeSide.LEFT);
		door(4, -1, Direction.SOUTH, DoorHingeSide.LEFT);
		door(5, -1, Direction.SOUTH, DoorHingeSide.RIGHT);
		set(4, -1, -2, Blocks.POLISHED_ANDESITE);
		set(5, -1, -2, Blocks.POLISHED_ANDESITE);

		// Reception.
		fill(0, -1, 0, 9, -1, 8, Blocks.SMOOTH_STONE);
		for (int z = 0; z <= 3; z++) {
			set(4, 0, z, Blocks.RED_CARPET);
			set(5, 0, z, Blocks.RED_CARPET);
		}
		fill(1, 0, 6, 4, 0, 6, Blocks.SMOOTH_QUARTZ);
		set(0, 0, 0, Blocks.POTTED_FERN);
		set(9, 0, 0, Blocks.POTTED_FERN);
		set(9, 0, 8, Blocks.POTTED_BAMBOO);

		// Locker room with beds for a full recovery.
		fill(0, -1, 10, 9, -1, 18, Blocks.LIGHT_GRAY_CONCRETE);
		BlockState locker = IronPath.LOCKER.defaultBlockState().setValue(LockerBlock.FACING, Direction.EAST);
		for (int z = 10; z <= 18; z++) {
			set(0, 0, z, locker);
			set(0, 1, z, locker);
		}
		for (int z : new int[] {10, 12, 16, 18}) {
			BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST);
			set(8, 0, z, bed.setValue(BedBlock.PART, BedPart.FOOT));
			set(9, 0, z, bed.setValue(BedBlock.PART, BedPart.HEAD));
		}
		fill(4, 0, 12, 4, 0, 16, Blocks.SPRUCE_SLAB);

		// Competition hall behind the training floor.
		wall(11, 19, W - 1, 19);
		fill(31, 0, 19, 35, 4, 19, Blocks.AIR);
		fill(11, -1, 20, W - 1, -1, D - 1, Blocks.GRAY_CONCRETE);
		fill(24, 0, 24, 32, 0, 30, Blocks.SPRUCE_PLANKS);
		BlockState steps = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
		for (int x = 26; x <= 30; x++) set(x, 0, 23, steps);
		fill(23, 1, D, 33, 5, D, Blocks.BLACK_CONCRETE);
		for (int x : new int[] {25, 28, 31}) {
			set(x, 4, 30, Blocks.RED_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, Direction.NORTH));
		}
		for (int x = 25; x <= 31; x += 3) set(x, H, 26, Blocks.SEA_LANTERN);
		set(28, 0, 21, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
		set(22, 0, 27, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
		set(34, 0, 27, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
		// Bleachers on both sides of the platform.
		for (int z = 21; z <= 29; z++) {
			for (int tier = 0; tier < 3; tier++) {
				int wx = 14 - tier, ex = 42 + tier;
				for (int y = 0; y < tier; y++) {
					set(wx, y, z, Blocks.SMOOTH_STONE);
					set(ex, y, z, Blocks.SMOOTH_STONE);
				}
				set(wx, tier, z, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
				set(ex, tier, z, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
			}
		}
	}

	private void station(int x, int y, int z, StationType type, Direction facing) {
		StationBlock block = IronPath.STATIONS.get(type);
		BlockState s = block.defaultBlockState().setValue(StationBlock.FACING, facing);
		BlockPos p = at(x, y, z);
		level.setBlock(p, s, Block.UPDATE_ALL);
		block.placeParts(level, p, s);
		if (type == StationType.COMPETITION) state.platform = p; else state.stations.add(p);
	}

	private void equipment() {
		for (int x : new int[] {15, 21, 27}) station(x, 0, 3, StationType.PLATFORM, Direction.SOUTH);
		for (int x : new int[] {14, 19, 24, 29}) {
			station(x, 0, 9, StationType.BENCH, Direction.SOUTH);
			station(x, 0, 16, StationType.RACK, Direction.NORTH);
		}
		station(43, 0, 4, StationType.DUMBBELLS, Direction.EAST);
		station(43, 0, 9, StationType.DUMBBELLS, Direction.EAST);
		station(36, 0, 13, StationType.TOWER, Direction.SOUTH);
		station(40, 0, 13, StationType.TOWER, Direction.SOUTH);
		station(37, 0, 17, StationType.LAT_MACHINE, Direction.SOUTH);
		station(39, 0, 17, StationType.LAT_MACHINE, Direction.SOUTH);
		station(41, 0, 17, StationType.CABLE, Direction.SOUTH);
		station(43, 0, 17, StationType.CABLE, Direction.SOUTH);
		station(28, 1, 27, StationType.COMPETITION, Direction.NORTH);
		// Warm-up room next to the competition hall.
		station(3, 0, 27, StationType.RACK, Direction.NORTH);
		station(6, 0, 22, StationType.PLATFORM, Direction.SOUTH);

		for (int[] p : new int[][] {{12, 5}, {32, 14}, {22, 22}, {8, 29}, {34, 2}}) set(p[0], 0, p[1], IronPath.CHALK_BOWL);
		for (int[] p : new int[][] {{16, 17}, {21, 17}, {26, 17}, {18, 1}, {24, 1}, {17, 8}, {22, 8}, {27, 8}, {1, 29}}) {
			set(p[0], 0, p[1], IronPath.PLATE_TREE);
		}
	}

	private void npc(int profile, int x, int y, int z, Direction facing, boolean sitting) {
		GymNpc npc = IronPath.NPC.create(level);
		if (npc == null) return;
		BlockPos p = at(x, y, z);
		float yaw = facing.toYRot();
		npc.moveTo(p.getX() + 0.5, p.getY() + (sitting ? 0.5 : 0), p.getZ() + 0.5, yaw, 0f);
		npc.setYHeadRot(yaw);
		npc.setYBodyRot(yaw);
		npc.configure(profile, p, yaw, sitting);
		level.addFreshEntity(npc);
	}

	private void people() {
		npc(0, 22, 0, 12, Direction.NORTH, false);
		npc(1, 2, 0, 7, Direction.NORTH, false);
		npc(2, 28, 0, 21, Direction.SOUTH, true);
		npc(3, 22, 0, 27, Direction.EAST, true);
		npc(4, 34, 0, 27, Direction.WEST, true);
		int[][] homes = {{17, 6}, {26, 12}, {31, 6}, {20, 13}, {33, 10}, {28, 13}, {38, 7}};
		for (int i = 0; i < homes.length; i++) npc(5 + i, homes[i][0], 0, homes[i][1], Direction.SOUTH, false);
		npc(12, 14, 0, 24, Direction.EAST, true);
		npc(13, 13, 1, 27, Direction.EAST, true);
		npc(12, 42, 0, 25, Direction.WEST, true);
		npc(13, 43, 1, 23, Direction.WEST, true);
	}
}
