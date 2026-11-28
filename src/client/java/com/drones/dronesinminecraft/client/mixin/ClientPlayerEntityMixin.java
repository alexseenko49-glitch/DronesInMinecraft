package com.drones.dronesinminecraft.client.mixin;

import com.drones.dronesinminecraft.client.control.DroneClientController;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Freezes the pilot's own body while they fly a drone / Shahed, and right after, until the chunk under
 * the body is loaded again. While the camera is far away the server stops sending the body's chunks;
 * without this the client kept applying gravity there and the player fell into the void.
 */
@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void dronesinminecraft$freezeBody(CallbackInfo ci) {
		ClientPlayerEntity self = (ClientPlayerEntity) (Object) this;
		if (DroneClientController.shouldFreezeBody(self)) {
			self.setVelocity(Vec3d.ZERO);
			self.fallDistance = 0.0;
			ci.cancel();
		}
	}
}
