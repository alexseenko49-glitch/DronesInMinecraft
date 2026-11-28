package com.drones.dronesinminecraft.entity;

import net.minecraft.server.world.ServerWorld;

/**
 * Anything the air-defence turret ({@link PvoEntity}) can engage and its flak shells ({@link PvoShellEntity})
 * can hit with their proximity fuse: every {@link RemoteControlledEntity} (drone, Shahed, Autonomous Shahed,
 * Palianytsia) and the Palyanyk-2 plane.
 *
 * <p>Implementations must be {@link net.minecraft.entity.Entity entities}.
 */
public interface AirTarget {
	/** Turret target priority: lower is engaged first (Shahed-type 0, plane 1, drone 2). */
	int PRIORITY_SHAHED = 0;
	int PRIORITY_PLANE = 1;
	int PRIORITY_DRONE = 2;

	/** True while it is a threat worth shooting at (flying, not parked on the ground). */
	boolean isAirThreat();

	/** False once it has been destroyed (the shell then ignores it). */
	boolean isAirTargetIntact();

	int getAirTargetPriority();

	/** Server: hit by one flak shell (direct hit or proximity fuse). */
	void onFlakHit(ServerWorld world, PvoShellEntity shell);
}
