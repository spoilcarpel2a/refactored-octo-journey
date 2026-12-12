package dev.ironpath.block;

import com.mojang.serialization.MapCodec;
import dev.ironpath.IronPath;
import dev.ironpath.core.StationType;
import dev.ironpath.server.SessionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A training station. FACING is the direction the athlete faces while using it. */
public class StationBlock extends BaseEntityBlock {
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
	public final StationType type;

	public StationBlock(StationType type, Properties properties) {
		super(properties);
		this.type = type;
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return simpleCodec(p -> new StationBlock(type, p));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new StationBlockEntity(pos, state);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.ENTITYBLOCK_ANIMATED;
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

	/** World position of a cell given in station space (x to the athlete's left, z forward). */
	public static BlockPos cell(BlockPos origin, Direction facing, int x, int y, int z) {
		Direction left = facing.getCounterClockWise();
		return origin.relative(left, x).above(y).relative(facing, z);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		placeParts(level, pos, state);
	}

	public void placeParts(Level level, BlockPos pos, BlockState state) {
		if (level.isClientSide) return;
		Direction facing = state.getValue(FACING);
		int[] f = type.footprint;
		for (int x = f[0]; x <= f[1]; x++) {
			for (int y = f[2]; y <= f[3]; y++) {
				for (int z = f[4]; z <= f[5]; z++) {
					if (x == 0 && y == 0 && z == 0) continue;
					BlockPos p = cell(pos, facing, x, y, z);
					if (level.getBlockState(p).canBeReplaced()) {
						level.setBlock(p, IronPath.STATION_PART.defaultBlockState(), Block.UPDATE_ALL);
					}
				}
			}
		}
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
		if (!state.is(newState.getBlock()) && !level.isClientSide) {
			Direction facing = state.getValue(FACING);
			int[] f = type.footprint;
			for (int x = f[0]; x <= f[1]; x++) {
				for (int y = f[2]; y <= f[3]; y++) {
					for (int z = f[4]; z <= f[5]; z++) {
						BlockPos p = cell(pos, facing, x, y, z);
						if (level.getBlockState(p).is(IronPath.STATION_PART)) level.removeBlock(p, false);
					}
				}
			}
		}
		super.onRemove(state, level, pos, newState, moved);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer sp) SessionManager.interact(sp, pos);
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
