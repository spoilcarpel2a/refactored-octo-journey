package dev.ironpath.block;

import dev.ironpath.server.SessionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Invisible filler that lets players click anywhere on a station that is larger than one block. */
public class StationPartBlock extends Block {
	public StationPartBlock(Properties properties) {
		super(properties);
	}

	/** Finds the station whose footprint covers this cell. */
	public static BlockPos findStation(BlockGetter level, BlockPos pos) {
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, -2, -1), pos.offset(1, 0, 1))) {
			BlockState s = level.getBlockState(p);
			if (!(s.getBlock() instanceof StationBlock station)) continue;
			Direction facing = s.getValue(StationBlock.FACING);
			int[] f = station.type.footprint;
			for (int x = f[0]; x <= f[1]; x++) {
				for (int y = f[2]; y <= f[3]; y++) {
					for (int z = f[4]; z <= f[5]; z++) {
						if (StationBlock.cell(p, facing, x, y, z).equals(pos)) return p.immutable();
					}
				}
			}
		}
		return null;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return Shapes.block();
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
		return true;
	}

	@Override
	protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
		return 1f;
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return true;
	}

	@Override
	protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
		return findStation(level, pos) == null ? Blocks.AIR.defaultBlockState() : state;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer sp) {
			BlockPos station = findStation(level, pos);
			if (station != null) SessionManager.interact(sp, station);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		BlockPos station = findStation(level, pos);
		if (station != null && !level.isClientSide) level.destroyBlock(station, !player.isCreative(), player);
		return super.playerWillDestroy(level, pos, state, player);
	}
}
