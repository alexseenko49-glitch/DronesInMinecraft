package com.drones.dronesinminecraft.entity;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Last known positions of every air-defence turret seen this server session, per dimension.
 *
 * <p>Lets an {@link AutonomousShahedEntity} find the nearest turret within 1000 blocks even when the turret's
 * chunks are not loaded (no player near it): it flies to the remembered position, and its own chunk ticket
 * loads the turret once close. Turrets register themselves while they tick; they are removed when destroyed /
 * picked up (not when merely unloaded), or when a Shahed arrives at a remembered spot and finds nothing.
 */
public final class PvoRegistry {
	private static final Map<RegistryKey<World>, Map<UUID, Vec3d>> TURRETS = new HashMap<>();

	private PvoRegistry() {
	}

	public static void init() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> TURRETS.clear());
	}

	public static void update(World world, UUID uuid, Vec3d pos) {
		TURRETS.computeIfAbsent(world.getRegistryKey(), key -> new HashMap<>()).put(uuid, pos);
	}

	public static void remove(World world, UUID uuid) {
		Map<UUID, Vec3d> turrets = TURRETS.get(world.getRegistryKey());
		if (turrets != null) {
			turrets.remove(uuid);
		}
	}

	/** The nearest known turret within {@code range} of {@code from}, or null. */
	@Nullable
	public static Map.Entry<UUID, Vec3d> findNearest(World world, Vec3d from, double range) {
		Map<UUID, Vec3d> turrets = TURRETS.get(world.getRegistryKey());
		if (turrets == null) {
			return null;
		}
		Map.Entry<UUID, Vec3d> best = null;
		double bestSq = range * range;
		for (Map.Entry<UUID, Vec3d> entry : turrets.entrySet()) {
			double distanceSq = entry.getValue().squaredDistanceTo(from);
			if (distanceSq < bestSq) {
				bestSq = distanceSq;
				best = entry;
			}
		}
		return best;
	}
}
