package dev.ironpath.client.mixin;

import dev.ironpath.client.ClientState;
import dev.ironpath.client.anim.Physique;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Muscle growth on the ordinary player model: limbs and torso thicken with the trained muscles. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin<T extends LivingEntity> extends HumanoidModel<T> {
	@Shadow @Final public ModelPart leftSleeve;
	@Shadow @Final public ModelPart rightSleeve;
	@Shadow @Final public ModelPart leftPants;
	@Shadow @Final public ModelPart rightPants;
	@Shadow @Final public ModelPart jacket;

	private PlayerModelMixin(ModelPart root) {
		super(root);
	}

	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void ironpath$physique(T entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch, CallbackInfo ci) {
		Physique ph = entity instanceof Player ? ClientState.physiqueOf(entity) : Physique.BASE;
		float arm = (Math.max(ph.arm, ph.deltoid) + ph.arm + ph.forearm) / 3f;
		float bodyX = (ph.chestWidth * 2f + ph.waistWidth) / 3f;
		float bodyZ = (ph.chestDepth * 2f + ph.waistDepth) / 3f;
		float leg = (ph.thigh * 2f + ph.shin) / 3f;
		rightArm.xScale = rightArm.zScale = arm;
		leftArm.xScale = leftArm.zScale = arm;
		body.xScale = bodyX;
		body.zScale = bodyZ;
		rightLeg.xScale = rightLeg.zScale = leg;
		leftLeg.xScale = leftLeg.zScale = leg;
		// Keep limbs attached to the wider torso instead of sinking into it.
		rightArm.x = -4f * bodyX - arm;
		leftArm.x = 4f * bodyX + arm;
		rightLeg.x = -(2f * leg - 0.1f);
		leftLeg.x = 2f * leg - 0.1f;
		leftSleeve.copyFrom(leftArm);
		rightSleeve.copyFrom(rightArm);
		leftPants.copyFrom(leftLeg);
		rightPants.copyFrom(rightLeg);
		jacket.copyFrom(body);
	}
}
