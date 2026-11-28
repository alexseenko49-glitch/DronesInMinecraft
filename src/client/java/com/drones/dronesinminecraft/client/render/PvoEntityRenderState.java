package com.drones.dronesinminecraft.client.render;

import net.minecraft.client.render.entity.state.EntityRenderState;

public class PvoEntityRenderState extends EntityRenderState {
	/** Turret yaw / barrel pitch in degrees (MC convention, positive pitch = down). */
	public float turretYaw;
	public float barrelPitch;
	public boolean auto;
	/** Radar dish rotation in radians. */
	public float radarAngle;
}
