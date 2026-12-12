package dev.ironpath.client.mixin;

import dev.ironpath.client.ClientState;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Brings the third-person camera closer during a set so the movement fills the screen. */
@Mixin(Camera.class)
public class CameraMixin {
	@ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
	private float ironpath$closeUp(float distance) {
		return ClientState.local() != null ? distance * 0.7f : distance;
	}
}
