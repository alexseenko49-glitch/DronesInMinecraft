package com.drones.dronesinminecraft.client.radar;

import com.drones.dronesinminecraft.radar.RadarContactsPayload;
import com.drones.dronesinminecraft.registry.ModRadar;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.minecraft.client.render.entity.EntityRendererFactories;

/** Client side of the radar feature: screen renderer and the contacts receiver. */
public final class RadarClient {
	private RadarClient() {
	}

	public static void init() {
		EntityModelLayerRegistry.registerModelLayer(RadarScreenModel.LAYER, RadarScreenModel::getTexturedModelData);
		EntityRendererFactories.register(ModRadar.RADAR_SCREEN, RadarScreenRenderer::new);

		ClientPlayNetworking.registerGlobalReceiver(RadarContactsPayload.ID, (payload, context) -> {
			long time = context.client().world != null ? context.client().world.getTime() : 0L;
			RadarContactStore.put(payload, time);
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> RadarContactStore.clear());
	}
}
