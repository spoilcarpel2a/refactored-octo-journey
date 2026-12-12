package dev.ironpath.block;

import com.mojang.serialization.MapCodec;
import dev.ironpath.IronPath;
import dev.ironpath.core.AthleteData;
import dev.ironpath.net.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class DecorBlock extends BaseEntityBlock {
	public enum Kind { CHALK_BOWL, PLATE_TREE }

	private static final VoxelShape BOWL = box(3, 0, 3, 13, 14, 13);
	private static final VoxelShape TREE = box(3, 0, 3, 13, 16, 13);
	public final Kind kind;

	public DecorBlock(Kind kind, Properties properties) {
		super(properties);
		this.kind = kind;
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return simpleCodec(p -> new DecorBlock(kind, p));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new DecorBlockEntity(pos, state);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.ENTITYBLOCK_ANIMATED;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return kind == Kind.CHALK_BOWL ? BOWL : TREE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (kind != Kind.CHALK_BOWL) return InteractionResult.PASS;
		if (player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
			AthleteData d = IronPath.data(sp);
			d.chalkUntil = level.getGameTime() + 3600;
			IronPath.sound(sl, pos, IronPath.SND_CHALK, 0.9f, 1f);
			sl.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 12, 0.15, 0.1, 0.15, 0.01);
			sp.displayClientMessage(Component.literal("Hands chalked: steadier bar for 3 minutes"), true);
			Net.syncSelf(sp);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
