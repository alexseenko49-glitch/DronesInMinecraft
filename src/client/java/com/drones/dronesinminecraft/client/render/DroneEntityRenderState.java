package com.drones.dronesinminecraft.client.render;

import net.minecraft.client.render.entity.state.EntityRenderState;

public class DroneEntityRenderState extends EntityRenderState {
	public float yaw;
	public float pitch;
	/** Someone is flying the drone (synced through the drone's tracked data). */
	public boolean controlled;
	public boolean onGround;
	/** Propeller rotation in radians. */
	public float propellerAngle;
}
