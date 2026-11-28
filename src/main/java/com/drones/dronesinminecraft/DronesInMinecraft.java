package com.drones.dronesinminecraft;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DronesInMinecraft implements ModInitializer {
	public static final String MOD_ID = "dronesinminecraft";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("Drones in Minecraft loaded");
	}
}
