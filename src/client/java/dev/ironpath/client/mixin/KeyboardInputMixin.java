package dev.ironpath.client.mixin;

import dev.ironpath.client.ClientState;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Movement keys drive the lift instead of the player while a set is running. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends Input {
	@Inject(method = "tick", at = @At("TAIL"))
	private void ironpath$holdStill(boolean slow, float factor, CallbackInfo ci) {
		if (ClientState.local() == null) return;
		up = down = left = right = jumping = shiftKeyDown = false;
		forwardImpulse = 0;
		leftImpulse = 0;
	}
}
