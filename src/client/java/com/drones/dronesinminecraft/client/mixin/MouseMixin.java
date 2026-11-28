package com.drones.dronesinminecraft.client.mixin;

import com.drones.dronesinminecraft.client.control.DroneClientController;
import com.drones.dronesinminecraft.client.control.HeavyLook;
import com.drones.dronesinminecraft.entity.Palyanyk2Entity;
import com.drones.dronesinminecraft.entity.PvoEntity;
import com.drones.dronesinminecraft.entity.RemoteControlledEntity;
import com.drones.dronesinminecraft.entity.ShahedEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Mouse;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mouse look rotates the piloted craft instead of the player. Shahed and turret turning is "heavy":
 * reduced sensitivity and a maximum turn rate (see {@link HeavyLook}); so is steering the Palyanyk-2 plane.
 * {@code updateMouse} runs every frame (also without mouse movement), so the backlog drains smoothly.
 */
@Mixin(Mouse.class)
public abstract class MouseMixin {
	/** {@code Entity.changeLookDirection} turns 0.15 degrees per unit. */
	@Unique
	private static final float DEGREES_PER_UNIT = 0.15F;

	@Unique
	private double dronesinminecraft$frameTime;

	@Inject(method = "updateMouse", at = @At("HEAD"))
	private void dronesinminecraft$captureFrameTime(double timeDelta, CallbackInfo ci) {
		this.dronesinminecraft$frameTime = timeDelta;
	}

	@WrapOperation(
		method = "updateMouse",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V")
	)
	private void dronesinminecraft$rotateCraft(ClientPlayerEntity player, double dx, double dy, Operation<Void> original) {
		RemoteControlledEntity craft = DroneClientController.getDrone();
		if (DroneClientController.isControlling()) {
			if (craft instanceof ShahedEntity) {
				HeavyLook look = DroneClientController.SHAHED_LOOK;
				look.update((float) dx * DEGREES_PER_UNIT, (float) dy * DEGREES_PER_UNIT, this.dronesinminecraft$frameTime);
				craft.rotateLocally(look.yawStep, look.pitchStep);
			} else if (craft != null) {
				craft.rotateLocally((float) dx * DEGREES_PER_UNIT, (float) dy * DEGREES_PER_UNIT);
			}
			return;
		}
		if (player.getVehicle() instanceof Palyanyk2Entity) {
			HeavyLook look = DroneClientController.PLANE_LOOK;
			look.update((float) dx * DEGREES_PER_UNIT, (float) dy * DEGREES_PER_UNIT, this.dronesinminecraft$frameTime);
			// the plane follows the pilot's look: keep it inside the plane's pitch range
			float pitch = player.getPitch();
			float pitchStep = MathHelper.clamp(pitch + look.pitchStep, Palyanyk2Entity.MIN_PITCH, Palyanyk2Entity.MAX_PITCH) - pitch;
			original.call(player, (double) (look.yawStep / DEGREES_PER_UNIT), (double) (pitchStep / DEGREES_PER_UNIT));
			return;
		}
		if (player.getVehicle() instanceof PvoEntity) {
			HeavyLook look = DroneClientController.PVO_LOOK;
			look.update((float) dx * DEGREES_PER_UNIT, (float) dy * DEGREES_PER_UNIT, this.dronesinminecraft$frameTime);
			// keep the view inside the barrel elevation range
			float pitch = player.getPitch();
			float pitchStep = MathHelper.clamp(pitch + look.pitchStep, PvoEntity.MIN_PITCH, PvoEntity.MAX_PITCH) - pitch;
			original.call(player, (double) (look.yawStep / DEGREES_PER_UNIT), (double) (pitchStep / DEGREES_PER_UNIT));
			return;
		}
		original.call(player, dx, dy);
	}
}
