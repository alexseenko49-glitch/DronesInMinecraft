package com.drones.dronesinminecraft.client.render;

import net.minecraft.client.render.entity.state.EntityRenderState;

public class PvoShellRenderState extends EntityRenderState {
	/** Projectile convention: yaw = atan2(vx, vz), pitch > 0 = up. */
	public float yaw;
	public float pitch;
}
