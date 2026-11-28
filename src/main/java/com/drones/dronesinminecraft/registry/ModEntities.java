package com.drones.dronesinminecraft.registry;

import com.drones.dronesinminecraft.DronesInMinecraft;
import com.drones.dronesinminecraft.entity.DroneEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public final class ModEntities {
	public static final RegistryKey<EntityType<?>> DRONE_KEY =
		RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(DronesInMinecraft.MOD_ID, "drone"));

	/** 0.5 x 0.25 block hitbox, tracked every tick so the remote camera is smooth. */
	public static final EntityType<DroneEntity> DRONE = Registry.register(
		Registries.ENTITY_TYPE,
		DRONE_KEY,
		EntityType.Builder.<DroneEntity>create(DroneEntity::new, SpawnGroup.MISC)
			.dimensions(0.5F, 0.25F)
			.eyeHeight(0.125F)
			.maxTrackingRange(16)
			.trackingTickInterval(1)
			.build(DRONE_KEY)
	);

	private ModEntities() {
	}

	public static void init() {
	}
}
