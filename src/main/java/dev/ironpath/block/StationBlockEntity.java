package dev.ironpath.block;

import dev.ironpath.IronPath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class StationBlockEntity extends BlockEntity {
	/** Weight left on the bar by the last athlete. */
	public float load = 60f;
	/** Competition rack setup: 0 squat, 1 bench, 2 deadlift. */
	public int mode;

	public StationBlockEntity(BlockPos pos, BlockState state) {
		super(IronPath.STATION_BE, pos, state);
	}

	public void set(float load, int mode) {
		if (this.load == load && this.mode == mode) return;
		this.load = load;
		this.mode = mode;
		setChanged();
		if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putFloat("load", load);
		tag.putInt("mode", mode);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		if (tag.contains("load")) load = tag.getFloat("load");
		mode = tag.getInt("mode");
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
