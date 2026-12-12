package dev.ironpath.block;

import dev.ironpath.IronPath;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class DecorBlockEntity extends BlockEntity {
	public DecorBlockEntity(BlockPos pos, BlockState state) {
		super(IronPath.DECOR_BE, pos, state);
	}
}
