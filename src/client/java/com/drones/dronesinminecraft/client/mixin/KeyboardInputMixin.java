package com.drones.dronesinminecraft.client.mixin;

import com.drones.dronesinminecraft.client.control.DroneClientController;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While piloting a drone the movement keys steer the drone, so the player's own body must not move.
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends Input {
	@Inject(method = "tick", at = @At("TAIL"))
	private void dronesinminecraft$freezeWhileControlling(CallbackInfo ci) {
		if (DroneClientController.isControlling()) {
			this.playerInput = PlayerInput.DEFAULT;
			this.movementVector = Vec2f.ZERO;
		}
	}
}
