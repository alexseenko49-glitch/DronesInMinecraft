package com.drones.dronesinminecraft.client;

import com.drones.dronesinminecraft.client.control.DroneClientController;
import com.drones.dronesinminecraft.client.render.DroneEntityModel;
import com.drones.dronesinminecraft.client.render.DroneEntityRenderer;
import com.drones.dronesinminecraft.client.render.PvoEntityModel;
import com.drones.dronesinminecraft.client.render.PvoEntityRenderer;
import com.drones.dronesinminecraft.client.render.PvoShellModel;
import com.drones.dronesinminecraft.client.render.PvoShellRenderer;
import com.drones.dronesinminecraft.client.render.ShahedEntityModel;
import com.drones.dronesinminecraft.client.render.ShahedEntityRenderer;
import com.drones.dronesinminecraft.registry.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.minecraft.client.render.entity.EntityRendererFactories;

public class DronesInMinecraftClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityModelLayerRegistry.registerModelLayer(DroneEntityModel.LAYER, DroneEntityModel::getTexturedModelData);
		EntityModelLayerRegistry.registerModelLayer(ShahedEntityModel.LAYER, ShahedEntityModel::getTexturedModelData);
		EntityModelLayerRegistry.registerModelLayer(PvoEntityModel.LAYER, PvoEntityModel::getTexturedModelData);
		EntityModelLayerRegistry.registerModelLayer(PvoShellModel.LAYER, PvoShellModel::getTexturedModelData);
		EntityRendererFactories.register(ModEntities.DRONE, DroneEntityRenderer::new);
		EntityRendererFactories.register(ModEntities.SHAHED, ShahedEntityRenderer::new);
		EntityRendererFactories.register(ModEntities.PVO, PvoEntityRenderer::new);
		EntityRendererFactories.register(ModEntities.PVO_SHELL, PvoShellRenderer::new);
		DroneClientController.init();
	}
}
