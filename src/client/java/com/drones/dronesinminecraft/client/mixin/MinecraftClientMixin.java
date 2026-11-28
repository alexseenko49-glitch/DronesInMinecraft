package com.drones.dronesinminecraft.client.mixin;

import com.drones.dronesinminecraft.client.control.DroneClientController;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * While piloting, the crosshair belongs to the drone camera: block breaking, item use and picking
 * are disabled (they would act from the player's far-away body). Attack = detonate the drone.
 * In an air-defence turret attack fires the guns instead of hitting things; in the Palyanyk-2 it drops a bomb.
 */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
	@Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
	private void dronesinminecraft$detonate(CallbackInfoReturnable<Boolean> cir) {
		if (DroneClientController.isControlling()) {
			DroneClientController.requestDetonate();
			cir.setReturnValue(false);
		} else if (DroneClientController.isInPlane()) {
			DroneClientController.requestBomb();
			cir.setReturnValue(false);
		} else if (DroneClientController.isOnTurret()) {
			// firing is handled every tick while attack is held (DroneClientController.tickTurret)
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
	private void dronesinminecraft$blockItemUse(CallbackInfo ci) {
		if (DroneClientController.isControlling() || DroneClientController.isOnTurret() || DroneClientController.isInPlane()) {
			ci.cancel();
		}
	}

	@Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
	private void dronesinminecraft$blockBreaking(boolean breaking, CallbackInfo ci) {
		if (DroneClientController.isControlling() || DroneClientController.isOnTurret() || DroneClientController.isInPlane()) {
			ci.cancel();
		}
	}

	@Inject(method = "doItemPick", at = @At("HEAD"), cancellable = true)
	private void dronesinminecraft$blockPick(CallbackInfo ci) {
		if (DroneClientController.isControlling() || DroneClientController.isOnTurret() || DroneClientController.isInPlane()) {
			ci.cancel();
		}
	}
}
