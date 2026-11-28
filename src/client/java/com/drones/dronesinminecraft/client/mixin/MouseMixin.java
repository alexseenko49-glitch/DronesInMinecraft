package com.drones.dronesinminecraft.client.mixin;

import com.drones.dronesinminecraft.client.control.DroneClientController;
import com.drones.dronesinminecraft.entity.DroneEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Mouse;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Mouse look rotates the piloted drone instead of the player.
 */
@Mixin(Mouse.class)
public abstract class MouseMixin {
	@WrapOperation(
		method = "updateMouse",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V")
	)
	private void dronesinminecraft$rotateDrone(ClientPlayerEntity player, double dx, double dy, Operation<Void> original) {
		DroneEntity drone = DroneClientController.getDrone();
		if (DroneClientController.isControlling() && drone != null) {
			drone.changeLookDirection(dx, dy);
		} else {
			original.call(player, dx, dy);
		}
	}
}
