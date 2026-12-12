package dev.ironpath.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ironpath.client.ClientState;
import dev.ironpath.client.render.GymRender;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While a player trains, the vanilla model is replaced by the articulated rig. */
@Mixin(PlayerRenderer.class)
public class PlayerRendererMixin {
	@Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"), cancellable = true)
	private void ironpath$renderLifting(AbstractClientPlayer player, float yaw, float partial, PoseStack ps,
			MultiBufferSource buffers, int light, CallbackInfo ci) {
		ClientState.Session s = ClientState.session(player);
		if (s == null) return;
		PlayerSkin skin = player.getSkin();
		GymRender.drawAthlete(player, s, partial, ps, buffers, skin.texture(), skin.model() == PlayerSkin.Model.SLIM);
		ci.cancel();
	}
}
