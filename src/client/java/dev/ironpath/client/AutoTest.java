package dev.ironpath.client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import dev.ironpath.IronPath;
import dev.ironpath.client.gui.PanelScreen;
import dev.ironpath.core.Exercise;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * Development aid, enabled with -Dironpath.autotest=script.txt: creates a world and plays back a script of
 * commands, inputs and screenshots so the mod can be checked without a person at the keyboard.
 */
public final class AutoTest {
	public static int inputOverride;
	private static final List<String> SCRIPT = new ArrayList<>();
	private static int line, wait = 100, menuTicks;
	private static boolean worldRequested;
	private static BlockPos origin = BlockPos.ZERO;

	private AutoTest() { }

	static void init() {
		try {
			SCRIPT.addAll(Files.readAllLines(Path.of(System.getProperty("ironpath.autotest"))));
		} catch (Exception e) {
			IronPath.LOG.error("Cannot read autotest script", e);
			return;
		}
		ClientTickEvents.END_CLIENT_TICK.register(AutoTest::tick);
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null) {
			if (!worldRequested && mc.screen != null && mc.getOverlay() == null && ++menuTicks > 40) {
				worldRequested = true;
				LevelSettings settings = new LevelSettings("autotest", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
						new GameRules(), WorldDataConfiguration.DEFAULT);
				mc.createWorldOpenFlows().createFreshLevel("autotest" + System.currentTimeMillis(), settings,
						new WorldOptions(20240229L, false, false), WorldPresets::createNormalWorldDimensions, mc.screen);
			}
			return;
		}
		if (mc.player == null) return;
		if (wait > 0) {
			wait--;
			return;
		}
		while (line < SCRIPT.size() && wait == 0) {
			String raw = SCRIPT.get(line++).trim();
			if (raw.isEmpty() || raw.startsWith("#")) continue;
			String[] a = raw.split("\\s+");
			try {
				run(mc, raw, a);
			} catch (RuntimeException e) {
				IronPath.LOG.error("autotest line failed: {}", raw, e);
			}
		}
	}

	private static void run(Minecraft mc, String raw, String[] a) {
		switch (a[0]) {
			case "wait" -> wait = Integer.parseInt(a[1]);
			case "cmd" -> mc.player.connection.sendCommand(raw.substring(4));
			case "mark" -> origin = mc.player.blockPosition().offset(-5, 0, -2);
			case "tp" -> mc.player.connection.sendCommand("tp @s " + (origin.getX() + Float.parseFloat(a[1])) + " "
					+ (origin.getY() + Float.parseFloat(a[2])) + " " + (origin.getZ() + Float.parseFloat(a[3])) + " " + a[4] + " " + a[5]);
			case "look" -> {
				mc.player.setYRot(Float.parseFloat(a[1]));
				mc.player.setXRot(Float.parseFloat(a[2]));
			}
			case "start" -> {
				CompoundTag tag = new CompoundTag();
				tag.putLong("pos", origin.offset(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3])).asLong());
				tag.putInt("ex", Exercise.valueOf(a[4]).ordinal());
				tag.putFloat("load", Float.parseFloat(a[5]));
				PanelScreen.send("start_set", tag);
			}
			case "send" -> {
				CompoundTag tag = new CompoundTag();
				for (int i = 2; i + 1 < a.length; i += 2) {
					if (a[i].equals("pos")) {
						String[] p = a[i + 1].split(",");
						tag.putLong("pos", origin.offset(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])).asLong());
					} else if (a[i + 1].contains(".")) {
						tag.putFloat(a[i], Float.parseFloat(a[i + 1]));
					} else {
						tag.putInt(a[i], Integer.parseInt(a[i + 1]));
					}
				}
				PanelScreen.send(a[1], tag);
			}
			case "input" -> inputOverride = Integer.parseInt(a[1]);
			case "fake" -> {
				// Client-only preview of an exercise position: fake <x> <y> <z> <EXERCISE> <p> <load>
				// Shown on the nearest gym NPC when there is one, otherwise on the player.
				net.minecraft.world.entity.Entity who = mc.player;
				for (dev.ironpath.entity.GymNpc npc : mc.level.getEntitiesOfClass(dev.ironpath.entity.GymNpc.class, mc.player.getBoundingBox().inflate(48))) {
					who = npc;
				}
				ClientState.SESSIONS.clear();
				ClientState.Session s = ClientState.SESSIONS.computeIfAbsent(who.getId(), k -> new ClientState.Session());
				s.entityId = who.getId();
				s.ex = Exercise.valueOf(a[4]);
				s.pos = origin.offset(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]));
				s.p = s.prevP = Float.parseFloat(a[5]);
				s.selected = Float.parseFloat(a[6]);
				s.load = ClientState.data.movedLoad(s.ex, s.selected);
				s.max = ClientState.data.currentMax(s.ex);
				s.phase = 1;
				s.reserve = 6;
				s.silentTicks = -1000000;
			}
			case "unfake" -> ClientState.SESSIONS.clear();
			case "use" -> {
				if (mc.hitResult != null) mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
			}
			case "interact" -> {
				if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult ehr) {
					mc.gameMode.interact(mc.player, ehr.getEntity(), net.minecraft.world.InteractionHand.MAIN_HAND);
				} else if (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult bhr) {
					mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND, bhr);
				}
			}
			case "log" -> mc.setScreen(new dev.ironpath.client.gui.LogScreen());
			case "close" -> mc.setScreen(null);
			case "camera" -> mc.options.setCameraType(net.minecraft.client.CameraType.values()[Integer.parseInt(a[1])]);
			case "hud" -> mc.options.hideGui = a[1].equals("off");
			case "shot" -> Screenshot.grab(mc.gameDirectory, a[1] + ".png", mc.getMainRenderTarget(), c -> { });
			case "quit" -> mc.stop();
			default -> IronPath.LOG.warn("autotest: unknown line {}", raw);
		}
	}
}
