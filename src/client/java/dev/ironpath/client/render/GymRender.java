package dev.ironpath.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.ironpath.block.DecorBlock;
import dev.ironpath.block.DecorBlockEntity;
import dev.ironpath.block.StationBlock;
import dev.ironpath.block.StationBlockEntity;
import dev.ironpath.client.ClientState;
import dev.ironpath.client.anim.AthleteRig;
import dev.ironpath.client.anim.Pose;
import dev.ironpath.core.Exercise;
import dev.ironpath.core.StationType;
import dev.ironpath.server.SessionManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;

/** Draws stations, the weights that move with the athlete, and the athlete rig itself. */
public final class GymRender {
	public static final float S = SessionManager.PIXEL;

	private GymRender() { }

	public static int light(Level level, BlockPos pos) {
		return level == null ? 0xF000F0 : LevelRenderer.getLightColor(level, pos.above());
	}

	/** Moves from a block's corner into station space. */
	public static void enterStation(PoseStack ps, float yaw) {
		ps.translate(0.5f, 0f, 0.5f);
		ps.mulPose(Axis.YP.rotationDegrees(-yaw));
		ps.scale(S, S, S);
	}

	/** Draws an athlete who is mid-set. The pose stack must be at the entity's render origin. */
	public static void drawAthlete(Entity e, ClientState.Session s, float partial, PoseStack ps, MultiBufferSource buffers,
			ResourceLocation skin, boolean slim) {
		double x = Mth.lerp(partial, e.xo, e.getX()), y = Mth.lerp(partial, e.yo, e.getY()), z = Mth.lerp(partial, e.zo, e.getZ());
		ps.pushPose();
		ps.translate(s.pos.getX() - x, s.pos.getY() - y, s.pos.getZ() - z);
		enterStation(ps, s.yaw());
		AthleteRig.draw(ps, buffers, skin, slim, s.bones(partial), s.physique(partial), light(e.level(), s.pos), true);
		ps.popPose();
	}

	public static void drawStation(StationType type, int mode, float idleLoad, ClientState.Session s, float partial,
			PoseStack ps, MultiBufferSource buffers, int light) {
		StationModels.frame(type, mode).render(ps, buffers, light);
		Exercise ex = s == null ? null : s.ex;
		Pose pose = s == null ? null : s.pose(partial);
		switch (type) {
			case RACK, BENCH, PLATFORM, COMPETITION -> {
				float[] rack = StationModels.rackPosition(type, mode);
				ps.pushPose();
				if (pose != null && pose.hasBar) {
					ps.translate(pose.bar.x, pose.bar.y, pose.bar.z);
					ps.mulPose(Axis.ZP.rotation(pose.barRoll));
					StationModels.barbell(s.selected).render(ps, buffers, light);
				} else {
					ps.translate(0, rack[0], rack[1]);
					StationModels.barbell(idleLoad).render(ps, buffers, light);
				}
				ps.popPose();
			}
			case DUMBBELLS -> {
				if (s == null) break;
				AthleteRig.Bones b = s.bones(partial);
				for (int i = 0; i < 2; i++) {
					ps.pushPose();
					ps.mulPose(new Matrix4f(b.forearm[i]));
					ps.translate(0, -AthleteRig.FOREARM, 0);
					if (pose.dumbbellAlongForearm) ps.mulPose(Axis.YP.rotationDegrees(90));
					StationModels.dumbbell(s.selected).render(ps, buffers, light);
					ps.popPose();
				}
			}
			case CABLE, LAT_MACHINE -> {
				float pulleyZ = type == StationType.CABLE ? 4.5f : -0.6f;
				float bx = 0, by = type == StationType.CABLE ? 24f : 27f, bz = pulleyZ, roll = 0, travel = 0;
				float kg = s == null ? 40f : s.selected;
				if (pose != null) {
					bx = pose.bar.x;
					by = pose.bar.y;
					bz = pose.bar.z;
					roll = pose.barRoll;
					travel = s.p(partial) * 8.5f;
				}
				int selected = StationModels.selectedPlates(kg);
				StationModels.stack(selected, false).render(ps, buffers, light);
				ps.pushPose();
				ps.translate(0, travel, 0);
				StationModels.stack(selected, true).render(ps, buffers, light);
				ps.popPose();
				ps.pushPose();
				ps.translate(bx, by, bz);
				ps.mulPose(Axis.ZP.rotation(roll));
				(type == StationType.CABLE ? StationModels.pushBar() : StationModels.latBar()).render(ps, buffers, light);
				ps.popPose();
				Mesh cable = new Mesh();
				cable.beam(Mesh.Mat.CABLE, bx, by + 1.4f, bz, 0, 38.6f, pulleyZ, 0.16f);
				cable.beam(Mesh.Mat.CABLE, 0, 40.9f, pulleyZ, 0, 41.6f, 8f, 0.16f);
				cable.beam(Mesh.Mat.CABLE, 0, 39.2f, 8f, 0, StationModels.stackTop() + travel, 8f, 0.16f);
				cable.render(ps, buffers, light);
			}
			case TOWER -> {
				if (s == null || s.selected <= 0 || ex == Exercise.LEG_RAISE) break;
				ps.pushPose();
				ps.mulPose(new Matrix4f(s.bones(partial).pelvis));
				ps.translate(-1f, -5.2f, 0.4f);
				StationModels.beltPlates(s.selected).render(ps, buffers, light);
				ps.popPose();
			}
			default -> { }
		}
	}

	public static final class Station implements BlockEntityRenderer<StationBlockEntity> {
		@Override
		public void render(StationBlockEntity be, float partial, PoseStack ps, MultiBufferSource buffers, int packedLight, int overlay) {
			BlockState state = be.getBlockState();
			if (!(state.getBlock() instanceof StationBlock block)) return;
			Direction facing = state.getValue(StationBlock.FACING);
			ps.pushPose();
			enterStation(ps, facing.toYRot());
			drawStation(block.type, be.mode, be.load, ClientState.at(be.getBlockPos()), partial, ps, buffers,
					light(be.getLevel(), be.getBlockPos()));
			ps.popPose();
		}

		@Override
		public boolean shouldRenderOffScreen(StationBlockEntity be) {
			return true;
		}

		@Override
		public int getViewDistance() {
			return 96;
		}
	}

	public static final class Decor implements BlockEntityRenderer<DecorBlockEntity> {
		@Override
		public void render(DecorBlockEntity be, float partial, PoseStack ps, MultiBufferSource buffers, int packedLight, int overlay) {
			if (!(be.getBlockState().getBlock() instanceof DecorBlock block)) return;
			ps.pushPose();
			enterStation(ps, 0);
			(block.kind == DecorBlock.Kind.CHALK_BOWL ? StationModels.chalkBowl() : StationModels.plateTree())
					.render(ps, buffers, light(be.getLevel(), be.getBlockPos().below()));
			ps.popPose();
		}
	}

}
