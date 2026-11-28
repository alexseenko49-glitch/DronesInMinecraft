package com.drones.dronesinminecraft.mixin;

import com.drones.dronesinminecraft.control.DroneControlManager;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerChunkLoadingManager;
import net.minecraft.util.math.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The centre of a player's chunk filter (which chunks are sent to the client, and the
 * {@code ChunkRenderDistanceCenterS2CPacket}) follows the craft the player is piloting.
 * This runs every tick for every player, so it is restored by itself when control ends.
 */
@Mixin(ServerChunkLoadingManager.class)
public abstract class ServerChunkLoadingManagerMixin {
	@WrapOperation(
		method = "sendWatchPackets(Lnet/minecraft/server/network/ServerPlayerEntity;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;getChunkPos()Lnet/minecraft/util/math/ChunkPos;")
	)
	private ChunkPos dronesinminecraft$watchCraft(ServerPlayerEntity player, Operation<ChunkPos> original) {
		Entity target = DroneControlManager.getWatchTarget(player);
		return target != null ? target.getChunkPos() : original.call(player);
	}
}
