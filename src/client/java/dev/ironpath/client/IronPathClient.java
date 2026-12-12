package dev.ironpath.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ironpath.IronPath;
import dev.ironpath.block.DecorBlock;
import dev.ironpath.block.StationBlock;
import dev.ironpath.client.gui.DialogScreen;
import dev.ironpath.client.gui.Hud;
import dev.ironpath.client.gui.LogScreen;
import dev.ironpath.client.gui.MeetScreens;
import dev.ironpath.client.gui.StationScreen;
import dev.ironpath.client.render.GymRender;
import dev.ironpath.client.render.NpcRenderer;
import dev.ironpath.client.render.StationModels;
import dev.ironpath.core.AthleteData;
import dev.ironpath.core.LiftSession;
import dev.ironpath.net.Net;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

public class IronPathClient implements ClientModInitializer {
	private static KeyMapping logKey;
	private static int lastInput = -1;
	private static int inputAge;
	private static boolean wasLifting;
	private static CameraType savedCamera = CameraType.FIRST_PERSON;

	@Override
	public void onInitializeClient() {
		BlockEntityRenderers.register(IronPath.STATION_BE, ctx -> new GymRender.Station());
		BlockEntityRenderers.register(IronPath.DECOR_BE, ctx -> new GymRender.Decor());
		EntityRendererRegistry.register(IronPath.NPC, NpcRenderer::new);
		logKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.ironpath.log", InputConstants.KEY_G, "key.categories.ironpath"));

		for (StationBlock block : IronPath.STATIONS.values()) {
			BuiltinItemRendererRegistry.INSTANCE.register(block, (stack, mode, ps, buffers, light, overlay) -> {
				ps.pushPose();
				GymRender.enterStation(ps, 0);
				GymRender.drawStation(block.type, 0, 100f, null, 0f, ps, buffers, light);
				ps.popPose();
			});
		}
		for (DecorBlock block : new DecorBlock[] {IronPath.CHALK_BOWL, IronPath.PLATE_TREE}) {
			BuiltinItemRendererRegistry.INSTANCE.register(block, (stack, mode, ps, buffers, light, overlay) -> {
				ps.pushPose();
				GymRender.enterStation(ps, 0);
				(block.kind == DecorBlock.Kind.CHALK_BOWL ? StationModels.chalkBowl() : StationModels.plateTree()).render(ps, buffers, light);
				ps.popPose();
			});
		}

		ClientPlayNetworking.registerGlobalReceiver(Net.SessionState.TYPE, (payload, ctx) ->
				ctx.client().execute(() -> ClientState.onState(payload)));
		ClientPlayNetworking.registerGlobalReceiver(Net.ToClient.TYPE, (payload, ctx) ->
				ctx.client().execute(() -> handle(ctx.client(), payload.kind(), payload.tag() == null ? new CompoundTag() : payload.tag())));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientState.reset());
		ClientTickEvents.END_CLIENT_TICK.register(IronPathClient::tick);
		HudRenderCallback.EVENT.register((g, delta) -> Hud.render(g, delta.getGameTimeDeltaPartialTick(false)));
		if (System.getProperty("ironpath.autotest") != null) AutoTest.init();
	}

	private static void handle(Minecraft mc, String kind, CompoundTag tag) {
		switch (kind) {
			case "athlete" -> ClientState.data = AthleteData.fromNbt(tag);
			case "physique" -> {
				int[] bits = tag.getIntArray("levels");
				float[] levels = new float[dev.ironpath.core.Muscle.COUNT];
				for (int i = 0; i < Math.min(bits.length, levels.length); i++) levels[i] = Float.intBitsToFloat(bits[i]);
				ClientState.PHYSIQUES.put(tag.getInt("id"), levels);
			}
			case "session_end" -> ClientState.SESSIONS.remove(tag.getInt("id"));
			case "open_station" -> {
				if (mc.level != null) mc.setScreen(new StationScreen(BlockPos.of(tag.getLong("pos"))));
			}
			case "open_log" -> mc.setScreen(new LogScreen());
			case "dialog" -> mc.setScreen(new DialogScreen(tag));
			case "dialog_close" -> {
				if (mc.screen instanceof DialogScreen) mc.setScreen(null);
			}
			case "meet_menu" -> mc.setScreen(new MeetScreens.Menu(tag));
			case "meet_state" -> mc.setScreen(new MeetScreens.Attempt(tag));
			case "meet_results" -> mc.setScreen(new MeetScreens.Results(tag));
			case "meet_verdict" -> {
				ClientState.verdictTicks = 70;
				ClientState.verdictWhite = tag.getInt("white");
				ClientState.verdictGood = tag.getBoolean("good");
			}
			default -> { }
		}
	}

	private static void tick(Minecraft mc) {
		ClientState.tick();
		if (mc.player == null) return;
		while (logKey.consumeClick()) {
			if (mc.screen == null) mc.setScreen(new LogScreen());
		}
		boolean lifting = ClientState.local() != null;
		if (lifting != wasLifting) {
			if (lifting) {
				savedCamera = mc.options.getCameraType();
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			} else {
				mc.options.setCameraType(savedCamera);
				lastInput = -1;
			}
			wasLifting = lifting;
		}
		if (!lifting) return;
		int flags = 0;
		if (mc.screen == null) {
			if (mc.options.keyJump.isDown()) flags |= LiftSession.IN_UP;
			if (mc.options.keyDown.isDown()) flags |= LiftSession.IN_DOWN;
			if (mc.options.keyLeft.isDown()) flags |= LiftSession.IN_LEFT;
			if (mc.options.keyRight.isDown()) flags |= LiftSession.IN_RIGHT;
			if (mc.options.keyShift.isDown()) flags |= LiftSession.IN_RACK;
		}
		flags |= AutoTest.inputOverride;
		if (flags != lastInput || ++inputAge >= 5) {
			lastInput = flags;
			inputAge = 0;
			ClientPlayNetworking.send(new Net.Input(flags));
		}
	}
}
