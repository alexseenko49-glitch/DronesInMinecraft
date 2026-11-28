package com.drones.dronesinminecraft.mixin;

import com.drones.dronesinminecraft.control.DroneControlManager;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ChunkDataSender;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Chunks nearest to the piloted craft are sent first. */
@Mixin(ChunkDataSender.class)
public abstract class ChunkDataSenderMixin {
	@WrapOperation(
		method = "sendChunkBatches",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;getChunkPos()Lnet/minecraft/util/math/ChunkPos;")
	)
	private ChunkPos dronesinminecraft$sortAroundCraft(ServerPlayerEntity player, Operation<ChunkPos> original) {
		Entity target = DroneControlManager.getWatchTarget(player);
		return target != null ? target.getChunkPos() : original.call(player);
	}
}
