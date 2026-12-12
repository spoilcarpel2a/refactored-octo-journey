package dev.ironpath.world;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Where the gym stands in the overworld. */
public class GymState extends SavedData {
	public boolean built;
	public BlockPos origin = BlockPos.ZERO;
	public BlockPos spawn = BlockPos.ZERO;
	public BlockPos platform;
	public final List<BlockPos> stations = new ArrayList<>();

	public static GymState get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(
				new SavedData.Factory<>(GymState::new, GymState::load, null), "ironpath_gym");
	}

	private static GymState load(CompoundTag tag, HolderLookup.Provider registries) {
		GymState s = new GymState();
		s.built = tag.getBoolean("built");
		s.origin = BlockPos.of(tag.getLong("origin"));
		s.spawn = BlockPos.of(tag.getLong("spawn"));
		if (tag.contains("platform")) s.platform = BlockPos.of(tag.getLong("platform"));
		for (long l : tag.getLongArray("stations")) s.stations.add(BlockPos.of(l));
		return s;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putBoolean("built", built);
		tag.putLong("origin", origin.asLong());
		tag.putLong("spawn", spawn.asLong());
		if (platform != null) tag.putLong("platform", platform.asLong());
		tag.putLongArray("stations", stations.stream().mapToLong(BlockPos::asLong).toArray());
		return tag;
	}
}
