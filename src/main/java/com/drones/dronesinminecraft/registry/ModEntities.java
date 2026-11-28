package com.drones.dronesinminecraft.registry;

import com.drones.dronesinminecraft.DronesInMinecraft;
import com.drones.dronesinminecraft.entity.AutonomousShahedEntity;
import com.drones.dronesinminecraft.entity.DroneEntity;
import com.drones.dronesinminecraft.entity.PalianytsiaEntity;
import com.drones.dronesinminecraft.entity.Palyanyk2Entity;
import com.drones.dronesinminecraft.entity.PalyanykBombEntity;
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

	/** Same airframe as the Shahed. */
	public static final EntityType<AutonomousShahedEntity> AUTONOMOUS_SHAHED = register("autonomous_shahed",
		EntityType.Builder.<AutonomousShahedEntity>create(AutonomousShahedEntity::new, SpawnGroup.MISC)
			.dimensions(2.5F, 0.8F)
			.eyeHeight(0.4F)
			.maxTrackingRange(16)
			.trackingTickInterval(1));

	/** Cruise missile: 2.5 blocks long, 1 block wingspan. */
	public static final EntityType<PalianytsiaEntity> PALIANYTSIA = register("palianytsia",
		EntityType.Builder.<PalianytsiaEntity>create(PalianytsiaEntity::new, SpawnGroup.MISC)
			.dimensions(1.0F, 0.5F)
			.eyeHeight(0.25F)
			.maxTrackingRange(16)
			.trackingTickInterval(1));

	/** Plane: square 3 block hitbox (the wingspan), the nose / tail stick out and are checked separately. */
	public static final EntityType<Palyanyk2Entity> PALYANYK_2 = register("palyanyk_2",
		EntityType.Builder.<Palyanyk2Entity>create(Palyanyk2Entity::new, SpawnGroup.MISC)
			.dimensions(3.0F, 1.4F)
			.eyeHeight(1.0F)
			.maxTrackingRange(16)
			.trackingTickInterval(1));

	public static final EntityType<PalyanykBombEntity> PALYANYK_BOMB = register("palyanyk_bomb",
		EntityType.Builder.<PalyanykBombEntity>create(PalyanykBombEntity::new, SpawnGroup.MISC)
			.dropsNothing()
			.dimensions(0.4F, 0.4F)
			.maxTrackingRange(10)
			.trackingTickInterval(1));

	private ModEntities() {
	}

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(DronesInMinecraft.MOD_ID, name));
		return Registry.register(Registries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void init() {
	}
}
