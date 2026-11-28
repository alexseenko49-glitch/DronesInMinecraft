package com.drones.dronesinminecraft.registry;

import com.drones.dronesinminecraft.DronesInMinecraft;
import com.drones.dronesinminecraft.entity.DroneEntity;
import com.drones.dronesinminecraft.entity.PvoEntity;
import com.drones.dronesinminecraft.entity.PvoShellEntity;
import com.drones.dronesinminecraft.entity.ShahedEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public final class ModEntities {
	/** 0.5 x 0.25 block hitbox, tracked every tick so the remote camera is smooth. */
	public static final EntityType<DroneEntity> DRONE = register("drone",
		EntityType.Builder.<DroneEntity>create(DroneEntity::new, SpawnGroup.MISC)
			.dimensions(0.5F, 0.25F)
			.eyeHeight(0.125F)
			.maxTrackingRange(16)
			.trackingTickInterval(1));

	/** ~2.5 block wingspan, 0.8 tall. */
	public static final EntityType<ShahedEntity> SHAHED = register("shahed",
		EntityType.Builder.<ShahedEntity>create(ShahedEntity::new, SpawnGroup.MISC)
			.dimensions(2.5F, 0.8F)
			.eyeHeight(0.4F)
			.maxTrackingRange(16)
			.trackingTickInterval(1));

	/** Air-defence turret: 1.5 x 1.2, the rider sits on the turret. */
	public static final EntityType<PvoEntity> PVO = register("pvo",
		EntityType.Builder.<PvoEntity>create(PvoEntity::new, SpawnGroup.MISC)
			.dimensions(1.5F, 1.2F)
			.eyeHeight(1.0F)
			.passengerAttachments(0.55F)
			.maxTrackingRange(10)
			.trackingTickInterval(1));

	public static final EntityType<PvoShellEntity> PVO_SHELL = register("pvo_shell",
		EntityType.Builder.<PvoShellEntity>create(PvoShellEntity::new, SpawnGroup.MISC)
			.dropsNothing()
			.dimensions(0.25F, 0.25F)
			.maxTrackingRange(10)
			.trackingTickInterval(10));

	private ModEntities() {
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(DronesInMinecraft.MOD_ID, name));
		return Registry.register(Registries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void init() {
	}
}
