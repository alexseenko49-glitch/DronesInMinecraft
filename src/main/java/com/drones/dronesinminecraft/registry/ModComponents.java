package com.drones.dronesinminecraft.registry;

import com.drones.dronesinminecraft.DronesInMinecraft;
import net.minecraft.component.ComponentType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;

import java.util.UUID;

/**
 * Custom item data components.
 */
public final class ModComponents {
	/** UUID of the drone a remote is linked to. Saved with the item and synced to clients (for the tooltip). */
	public static final ComponentType<UUID> LINKED_DRONE = Registry.register(
		Registries.DATA_COMPONENT_TYPE,
		Identifier.of(DronesInMinecraft.MOD_ID, "linked_drone"),
		ComponentType.<UUID>builder().codec(Uuids.INT_STREAM_CODEC).packetCodec(Uuids.PACKET_CODEC).build()
	);

	private ModComponents() {
	}

	public static void init() {
		// Class loading registers the components.
	}
}
