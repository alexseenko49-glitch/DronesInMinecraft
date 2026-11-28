package com.drones.dronesinminecraft.client.render;

import net.minecraft.client.render.entity.state.EntityRenderState;

public class ShahedEntityRenderState extends EntityRenderState {
	public float yaw;
	public float pitch;
	public boolean flying;
	/** Pusher propeller rotation in radians. */
	public float propellerAngle;
}
