package com.drones.dronesinminecraft;

import com.drones.dronesinminecraft.blast.MegaBlastManager;
import com.drones.dronesinminecraft.control.DroneControlManager;
import com.drones.dronesinminecraft.entity.PvoRegistry;
import com.drones.dronesinminecraft.network.ModNetworking;
import com.drones.dronesinminecraft.registry.ModChunkTickets;
import com.drones.dronesinminecraft.registry.ModComponents;
import com.drones.dronesinminecraft.registry.ModEntities;
import com.drones.dronesinminecraft.registry.ModItems;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DronesInMinecraft implements ModInitializer {
	public static final String MOD_ID = "dronesinminecraft";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModComponents.init();
		ModChunkTickets.init();
		ModEntities.init();
		ModItems.init();
		ModNetworking.init();
		DroneControlManager.init();
		com.drones.dronesinminecraft.registry.ModRadar.init();
		MegaBlastManager.init();
		PvoRegistry.init();
		LOGGER.info("Drones in Minecraft loaded");
	}
}
