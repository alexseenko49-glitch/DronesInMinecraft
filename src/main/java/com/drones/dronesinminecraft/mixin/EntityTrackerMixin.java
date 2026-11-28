package com.drones.dronesinminecraft.mixin;

import com.drones.dronesinminecraft.control.DroneControlManager;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Entity tracking distance is measured from the piloted craft instead of the pilot's body, so the
 * craft itself and everything around it stays visible to the pilot at any range.
 */
@Mixin(targets = "net.minecraft.server.world.ServerChunkLoadingManager$EntityTracker")
public abstract class EntityTrackerMixin {
	@WrapOperation(
		method = "updateTrackedStatus(Lnet/minecraft/server/network/ServerPlayerEntity;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;getEntityPos()Lnet/minecraft/util/math/Vec3d;")
	)
	private Vec3d dronesinminecraft$trackFromCraft(ServerPlayerEntity player, Operation<Vec3d> original) {
		Entity target = DroneControlManager.getWatchTarget(player);
		return target != null ? target.getEntityPos() : original.call(player);
	}
}
