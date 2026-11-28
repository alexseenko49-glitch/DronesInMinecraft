package com.drones.dronesinminecraft.network;

import com.drones.dronesinminecraft.control.DroneControlManager;
import com.drones.dronesinminecraft.entity.Palyanyk2Entity;
import com.drones.dronesinminecraft.entity.PvoEntity;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;

public final class ModNetworking {
	private ModNetworking() {
	}

	public static void init() {
		PayloadTypeRegistry.playC2S().register(DroneInputPayload.ID, DroneInputPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(StopControlPayload.ID, StopControlPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(PvoActionPayload.ID, PvoActionPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(PlaneActionPayload.ID, PlaneActionPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ControlStatePayload.ID, ControlStatePayload.CODEC);

		// Fabric runs these handlers on the server thread.
		ServerPlayNetworking.registerGlobalReceiver(DroneInputPayload.ID,
			(payload, context) -> DroneControlManager.handleInput(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(StopControlPayload.ID,
			(payload, context) -> DroneControlManager.stopControl(context.player(), null, false));
		ServerPlayNetworking.registerGlobalReceiver(PvoActionPayload.ID,
			(payload, context) -> handlePvoAction(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(PlaneActionPayload.ID,
			(payload, context) -> handlePlaneAction(context.player(), payload));
	}

	private static void handlePlaneAction(ServerPlayerEntity player, PlaneActionPayload payload) {
		if (!(player.getVehicle() instanceof Palyanyk2Entity plane)) {
			return;
		}
		if (payload.action() == PlaneActionPayload.EXIT) {
			player.stopRiding();
		} else if (payload.action() == PlaneActionPayload.BOMB) {
			plane.dropBomb(player);
		}
	}

	private static void handlePvoAction(ServerPlayerEntity player, PvoActionPayload payload) {
		if (!(player.getVehicle() instanceof PvoEntity turret)) {
			return;
		}
		if (payload.action() == PvoActionPayload.EXIT) {
			player.stopRiding();
		} else if (payload.action() == PvoActionPayload.FIRE) {
			turret.fireManual(player, payload.yaw(), payload.pitch());
		}
	}
}
