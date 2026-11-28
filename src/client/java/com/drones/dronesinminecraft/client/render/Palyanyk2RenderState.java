package com.drones.dronesinminecraft.client.render;

import net.minecraft.client.render.entity.state.EntityRenderState;

public class Palyanyk2RenderState extends EntityRenderState {
	public float yaw;
	public float pitch;
	/** Bank angle in degrees (from the turn rate), applied around the local +Z axis (negative = right wing down). */
	public float roll;
	/** Propeller rotation in radians. */
	public float propellerAngle;
}
