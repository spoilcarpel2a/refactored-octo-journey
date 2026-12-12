package dev.ironpath.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.ironpath.IronPath;
import dev.ironpath.client.ClientState;
import dev.ironpath.client.anim.AthleteRig;
import dev.ironpath.client.anim.Pose;
import dev.ironpath.client.anim.Poses;
import dev.ironpath.entity.GymNpc;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class NpcRenderer extends EntityRenderer<GymNpc> {
	public NpcRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		shadowRadius = 0.4f;
	}

	@Override
	public ResourceLocation getTextureLocation(GymNpc npc) {
		return IronPath.id("textures/entity/npc/" + npc.profile().skin() + ".png");
	}

	@Override
	public boolean shouldRender(GymNpc npc, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
		return ClientState.session(npc) != null || super.shouldRender(npc, frustum, x, y, z);
	}

	@Override
	public void render(GymNpc npc, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light) {
		ClientState.Session s = ClientState.session(npc);
		ResourceLocation skin = getTextureLocation(npc);
		if (s != null) {
			GymRender.drawAthlete(npc, s, partial, ps, buffers, skin, false);
		} else {
			float body = Mth.rotLerp(partial, npc.yBodyRotO, npc.yBodyRot);
			float headYaw = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(partial, npc.yHeadRotO, npc.yHeadRot) - body), -70f, 70f);
			float headPitch = Mth.lerp(partial, npc.xRotO, npc.getXRot());
			float time = npc.tickCount + partial;
			Pose pose = npc.isSitting()
					? Poses.sitting(time, -headYaw * Mth.DEG_TO_RAD, headPitch * Mth.DEG_TO_RAD)
					: Poses.standing(time, npc.walkAnimation.position(partial), npc.walkAnimation.speed(partial),
							-headYaw * Mth.DEG_TO_RAD, headPitch * Mth.DEG_TO_RAD);
			ps.pushPose();
			ps.mulPose(Axis.YP.rotationDegrees(-body));
			ps.scale(GymRender.S, GymRender.S, GymRender.S);
			AthleteRig.draw(ps, buffers, skin, false, AthleteRig.solve(pose, ClientState.physiqueOf(npc)),
					ClientState.physiqueOf(npc), light, true);
			ps.popPose();
		}
		super.render(npc, yaw, partial, ps, buffers, light);
	}
}
