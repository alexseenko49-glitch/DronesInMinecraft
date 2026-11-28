package com.drones.dronesinminecraft.network;

import com.drones.dronesinminecraft.control.DroneControlManager;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class ModNetworking {
	private ModNetworking() {
	}

	public static void init() {
		PayloadTypeRegistry.playC2S().register(DroneInputPayload.ID, DroneInputPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(StopControlPayload.ID, StopControlPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ControlStatePayload.ID, ControlStatePayload.CODEC);

		// Fabric runs these handlers on the server thread.
		ServerPlayNetworking.registerGlobalReceiver(DroneInputPayload.ID,
			(payload, context) -> DroneControlManager.handleInput(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(StopControlPayload.ID,
			(payload, context) -> DroneControlManager.stopControl(context.player(), null, false));
	}
}
