package com.drones.dronesinminecraft.client;

import com.drones.dronesinminecraft.client.control.DroneClientController;
import com.drones.dronesinminecraft.client.render.DroneEntityModel;
import com.drones.dronesinminecraft.client.render.DroneEntityRenderer;
import com.drones.dronesinminecraft.client.render.PalianytsiaModel;
import com.drones.dronesinminecraft.client.render.PalianytsiaRenderer;
import com.drones.dronesinminecraft.client.render.Palyanyk2Model;
import com.drones.dronesinminecraft.client.render.Palyanyk2Renderer;
import com.drones.dronesinminecraft.client.render.PalyanykBombModel;
import com.drones.dronesinminecraft.client.render.PalyanykBombRenderer;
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
		EntityModelLayerRegistry.registerModelLayer(PalianytsiaModel.LAYER, PalianytsiaModel::getTexturedModelData);
		EntityModelLayerRegistry.registerModelLayer(Palyanyk2Model.LAYER, Palyanyk2Model::getTexturedModelData);
		EntityModelLayerRegistry.registerModelLayer(PalyanykBombModel.LAYER, PalyanykBombModel::getTexturedModelData);
		EntityRendererFactories.register(ModEntities.DRONE, DroneEntityRenderer::new);
		EntityRendererFactories.register(ModEntities.SHAHED, context -> new ShahedEntityRenderer<>(context, ShahedEntityRenderer.TEXTURE));
		EntityRendererFactories.register(ModEntities.AUTONOMOUS_SHAHED,
			context -> new ShahedEntityRenderer<>(context, ShahedEntityRenderer.AUTONOMOUS_TEXTURE));
		EntityRendererFactories.register(ModEntities.PALIANYTSIA, PalianytsiaRenderer::new);
		EntityRendererFactories.register(ModEntities.PALYANYK_2, Palyanyk2Renderer::new);
		EntityRendererFactories.register(ModEntities.PALYANYK_BOMB, PalyanykBombRenderer::new);
		EntityRendererFactories.register(ModEntities.PVO, PvoEntityRenderer::new);
		EntityRendererFactories.register(ModEntities.PVO_SHELL, PvoShellRenderer::new);
		DroneClientController.init();
		com.drones.dronesinminecraft.client.radar.RadarClient.init();
	}
}
