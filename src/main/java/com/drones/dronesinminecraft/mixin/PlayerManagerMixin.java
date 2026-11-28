package com.drones.dronesinminecraft.mixin;

import com.drones.dronesinminecraft.control.DroneControlManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerManager;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sounds and other "nearby" packets around a piloted craft also reach its pilot. */
@Mixin(PlayerManager.class)
public abstract class PlayerManagerMixin {
	@Shadow
	@Final
	private MinecraftServer server;

	@Inject(method = "sendToAround", at = @At("TAIL"))
	private void dronesinminecraft$forwardToPilots(PlayerEntity player, double x, double y, double z, double distance,
												   RegistryKey<World> worldKey, Packet<?> packet, CallbackInfo ci) {
		DroneControlManager.forwardToPilots(this.server, player, x, y, z, distance, worldKey, packet);
	}
}
