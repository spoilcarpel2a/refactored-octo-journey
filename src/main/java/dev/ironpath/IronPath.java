package dev.ironpath;

import java.util.EnumMap;
import java.util.Map;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.ironpath.block.DecorBlock;
import dev.ironpath.block.DecorBlockEntity;
import dev.ironpath.block.LockerBlock;
import dev.ironpath.block.StationBlock;
import dev.ironpath.block.StationBlockEntity;
import dev.ironpath.block.StationPartBlock;
import dev.ironpath.core.AthleteData;
import dev.ironpath.core.Muscle;
import dev.ironpath.core.StationType;
import dev.ironpath.entity.GymNpc;
import dev.ironpath.item.ProteinShakeItem;
import dev.ironpath.item.TrainingLogItem;
import dev.ironpath.net.Net;
import dev.ironpath.server.MeetManager;
import dev.ironpath.server.SessionManager;
import dev.ironpath.world.GymBuilder;
import dev.ironpath.world.GymState;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class IronPath implements ModInitializer {
	public static final String MOD = "ironpath";
	public static final Logger LOG = LoggerFactory.getLogger("Iron Path");

	public static final Map<StationType, StationBlock> STATIONS = new EnumMap<>(StationType.class);
	public static Block STATION_PART;
	public static Block RUBBER_FLOOR;
	public static Block LOCKER;
	public static DecorBlock CHALK_BOWL;
	public static DecorBlock PLATE_TREE;
	public static BlockEntityType<StationBlockEntity> STATION_BE;
	public static BlockEntityType<DecorBlockEntity> DECOR_BE;
	public static EntityType<GymNpc> NPC;
	public static Item PROTEIN_SHAKE, TRAINING_LOG, MEDAL_BRONZE, MEDAL_SILVER, MEDAL_GOLD, TROPHY;
	public static AttachmentType<AthleteData> ATHLETE;

	public static SoundEvent SND_CLANK, SND_RATTLE, SND_RACK, SND_UNRACK, SND_DROP, SND_GRUNT, SND_EXHALE, SND_FAIL,
			SND_CHALK, SND_STACK, SND_CHEER, SND_AWW, SND_BELL, SND_BUZZER, SND_CMD_SQUAT, SND_CMD_START,
			SND_CMD_PRESS, SND_CMD_RACK, SND_CMD_DOWN, SND_GOOD_LIFT, SND_NO_LIFT;

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD, path);
	}

	@Override
	public void onInitialize() {
		registerSounds();
		registerBlocks();
		registerItems();
		NPC = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("gym_npc"),
				EntityType.Builder.of(GymNpc::new, MobCategory.MISC).sized(0.6f, 1.8f).clientTrackingRange(10).build("gym_npc"));
		FabricDefaultAttributeRegistry.register(NPC, GymNpc.createAttributes());
		ATHLETE = AttachmentRegistry.<AthleteData>builder()
				.persistent(net.minecraft.nbt.CompoundTag.CODEC.xmap(AthleteData::fromNbt, AthleteData::toNbt))
				.copyOnDeath()
				.initializer(AthleteData::new)
				.buildAndRegister(id("athlete"));
		Net.registerCommon();
		registerEvents();
	}

	public static AthleteData data(ServerPlayer player) {
		return player.getAttachedOrCreate(ATHLETE);
	}

	public static void sound(ServerLevel level, BlockPos pos, SoundEvent event, float volume, float pitch) {
		level.playSound(null, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, event, SoundSource.PLAYERS, volume, pitch);
	}

	private static SoundEvent snd(String name) {
		ResourceLocation rl = id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, rl, SoundEvent.createVariableRangeEvent(rl));
	}

	private static void registerSounds() {
		SND_CLANK = snd("plate_clank");
		SND_RATTLE = snd("plate_rattle");
		SND_RACK = snd("bar_rack");
		SND_UNRACK = snd("bar_unrack");
		SND_DROP = snd("bar_drop");
		SND_GRUNT = snd("grunt");
		SND_EXHALE = snd("exhale");
		SND_FAIL = snd("fail");
		SND_CHALK = snd("chalk");
		SND_STACK = snd("stack_clack");
		SND_CHEER = snd("crowd_cheer");
		SND_AWW = snd("crowd_aww");
		SND_BELL = snd("good_lift_bell");
		SND_BUZZER = snd("no_lift_buzzer");
		SND_CMD_SQUAT = snd("cmd_squat");
		SND_CMD_START = snd("cmd_start");
		SND_CMD_PRESS = snd("cmd_press");
		SND_CMD_RACK = snd("cmd_rack");
		SND_CMD_DOWN = snd("cmd_down");
		SND_GOOD_LIFT = snd("voice_good_lift");
		SND_NO_LIFT = snd("voice_no_lift");
	}

	private static BlockBehaviour.Properties equipment() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5f, 6f).sound(SoundType.METAL)
				.noOcclusion().noCollission().pushReaction(PushReaction.BLOCK)
				.isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false);
	}

	private static <T extends Block> T block(String name, T block, boolean item) {
		Registry.register(BuiltInRegistries.BLOCK, id(name), block);
		if (item) Registry.register(BuiltInRegistries.ITEM, id(name), new BlockItem(block, new Item.Properties()));
		return block;
	}

	private static void registerBlocks() {
		for (StationType type : StationType.values()) {
			STATIONS.put(type, block(type.id, new StationBlock(type, equipment()), true));
		}
		STATION_PART = block("station_part", new StationPartBlock(equipment().noLootTable()), false);
		RUBBER_FLOOR = block("rubber_floor", new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
				.strength(1.5f, 6f).sound(SoundType.WOOL)), true);
		LOCKER = block("locker", new LockerBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
				.strength(2.5f, 6f).sound(SoundType.METAL)), true);
		CHALK_BOWL = block("chalk_bowl", new DecorBlock(DecorBlock.Kind.CHALK_BOWL, BlockBehaviour.Properties.of()
				.mapColor(MapColor.METAL).strength(1.5f).sound(SoundType.METAL).noOcclusion()), true);
		PLATE_TREE = block("plate_tree", new DecorBlock(DecorBlock.Kind.PLATE_TREE, BlockBehaviour.Properties.of()
				.mapColor(MapColor.METAL).strength(2f).sound(SoundType.METAL).noOcclusion()), true);
		STATION_BE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("station"),
				BlockEntityType.Builder.of(StationBlockEntity::new, STATIONS.values().toArray(new Block[0])).build(null));
		DECOR_BE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("decor"),
				BlockEntityType.Builder.of(DecorBlockEntity::new, CHALK_BOWL, PLATE_TREE).build(null));
	}

	private static Item item(String name, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, id(name), item);
	}

	private static void registerItems() {
		PROTEIN_SHAKE = item("protein_shake", new ProteinShakeItem(new Item.Properties().stacksTo(16)));
		TRAINING_LOG = item("training_log", new TrainingLogItem(new Item.Properties().stacksTo(1)));
		MEDAL_BRONZE = item("medal_bronze", new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
		MEDAL_SILVER = item("medal_silver", new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
		MEDAL_GOLD = item("medal_gold", new Item(new Item.Properties().rarity(Rarity.RARE)));
		TROPHY = item("champion_trophy", new Item(new Item.Properties().rarity(Rarity.EPIC).stacksTo(1)));
		CreativeModeTab tab = FabricItemGroup.builder()
				.title(Component.translatable("itemGroup.ironpath"))
				.icon(() -> new ItemStack(STATIONS.get(StationType.RACK)))
				.displayItems((params, out) -> {
					for (StationBlock b : STATIONS.values()) out.accept(b);
					out.accept(CHALK_BOWL);
					out.accept(PLATE_TREE);
					out.accept(LOCKER);
					out.accept(RUBBER_FLOOR);
					out.accept(PROTEIN_SHAKE);
					out.accept(TRAINING_LOG);
					out.accept(MEDAL_BRONZE);
					out.accept(MEDAL_SILVER);
					out.accept(MEDAL_GOLD);
					out.accept(TROPHY);
				}).build();
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("main"), tab);
	}

	private static void registerEvents() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			try {
				GymBuilder.ensureBuilt(server);
			} catch (RuntimeException e) {
				LOG.error("Could not build the gym", e);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SessionManager.clear();
			MeetManager.clear();
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> welcome(handler.player, server));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			SessionManager.abort(handler.player);
			MeetManager.cancel(handler.player, false);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			SessionManager.tick(server);
			MeetManager.tick(server);
			if (server.getTickCount() % 40 == 0) Net.syncAll(server);
		});
		EntitySleepEvents.STOP_SLEEPING.register((entity, pos) -> {
			if (entity instanceof ServerPlayer sp && sp.getSleepTimer() >= 100) {
				data(sp).sleepRecover();
				sp.displayClientMessage(Component.literal("A full night of sleep: your muscles are fully recovered."), false);
				Net.syncSelf(sp);
			}
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> dispatcher.register(
				Commands.literal("ironpath")
						.then(Commands.literal("gym").requires(s -> s.hasPermission(2)).executes(ctx -> {
							ServerPlayer p = ctx.getSource().getPlayerOrException();
							GymBuilder.build(p.serverLevel(), p.blockPosition().offset(-5, 0, -2));
							ctx.getSource().sendSuccess(() -> Component.literal("Built a gym here."), true);
							return 1;
						}))
						.then(Commands.literal("home").executes(ctx -> {
							ServerPlayer p = ctx.getSource().getPlayerOrException();
							GymState state = GymState.get(p.server);
							if (!state.built) return 0;
							teleportToGym(p, state);
							return 1;
						}))
						.then(Commands.literal("level").requires(s -> s.hasPermission(2))
								.then(Commands.argument("muscle", StringArgumentType.word())
										.then(Commands.argument("value", FloatArgumentType.floatArg(0, 100)).executes(ctx -> {
											ServerPlayer p = ctx.getSource().getPlayerOrException();
											String name = StringArgumentType.getString(ctx, "muscle");
											float value = FloatArgumentType.getFloat(ctx, "value");
											AthleteData d = data(p);
											for (Muscle m : Muscle.ALL) {
												if (name.equalsIgnoreCase("all") || m.name().equalsIgnoreCase(name)) d.setLevel(m, value);
											}
											Net.syncSelf(p);
											ctx.getSource().sendSuccess(() -> Component.literal("Set " + name + " to level " + value), true);
											return 1;
										}))))
						.then(Commands.literal("recover").requires(s -> s.hasPermission(2)).executes(ctx -> {
							ServerPlayer p = ctx.getSource().getPlayerOrException();
							data(p).sleepRecover();
							Net.syncSelf(p);
							return 1;
						}))));
	}

	public static void teleportToGym(ServerPlayer player, GymState state) {
		ServerLevel overworld = player.server.overworld();
		BlockPos s = state.spawn;
		player.teleportTo(overworld, s.getX() + 0.5, s.getY(), s.getZ() + 0.5, 0f, 0f);
	}

	private static void welcome(ServerPlayer player, MinecraftServer server) {
		AthleteData d = data(player);
		GymState state = GymState.get(server);
		if (!d.welcomed && state.built) {
			d.welcomed = true;
			teleportToGym(player, state);
			player.setRespawnPosition(ServerLevel.OVERWORLD, state.spawn, 0f, true, false);
			player.getInventory().add(new ItemStack(TRAINING_LOG));
			player.getInventory().add(new ItemStack(PROTEIN_SHAKE, 3));
			player.sendSystemMessage(Component.literal("Welcome to Iron Path Gym. ").withStyle(net.minecraft.ChatFormatting.GOLD)
					.append(Component.literal("Right-click any station to train, talk to Coach Viktor for a program, "
							+ "and step onto the competition platform when you are ready.").withStyle(net.minecraft.ChatFormatting.WHITE)));
		}
		Net.syncSelf(player);
	}
}
