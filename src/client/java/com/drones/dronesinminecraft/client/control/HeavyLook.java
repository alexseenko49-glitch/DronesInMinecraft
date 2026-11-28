package com.drones.dronesinminecraft.client.control;

import net.minecraft.util.math.MathHelper;

/**
 * "Heavy" mouse look: the mouse input is scaled down and stored as a backlog that is worked off with a
 * maximum turn rate, so fast flicks are impossible and turning has a bit of inertia. Applied per frame
 * (rates are in degrees per second) so the camera stays smooth.
 */
public final class HeavyLook {
	private final float sensitivity;
	private final float maxYawRate;
	private final float maxPitchRate;
	private final float maxBacklogYaw;
	private final float maxBacklogPitch;

	private float pendingYaw;
	private float pendingPitch;

	/** Result of the last {@link #update} call, in degrees. */
	public float yawStep;
	public float pitchStep;

	public HeavyLook(float sensitivity, float maxYawRatePerTick, float maxPitchRatePerTick, float maxBacklogYaw, float maxBacklogPitch) {
		this.sensitivity = sensitivity;
		this.maxYawRate = maxYawRatePerTick * 20.0F;
		this.maxPitchRate = maxPitchRatePerTick * 20.0F;
		this.maxBacklogYaw = maxBacklogYaw;
		this.maxBacklogPitch = maxBacklogPitch;
	}

	/** Adds a turn request in degrees that bypasses the sensitivity (e.g. keyboard pitch control). */
	public void addDirect(float yaw, float pitch) {
		this.pendingYaw = MathHelper.clamp(this.pendingYaw + yaw, -this.maxBacklogYaw, this.maxBacklogYaw);
		this.pendingPitch = MathHelper.clamp(this.pendingPitch + pitch, -this.maxBacklogPitch, this.maxBacklogPitch);
	}

	/**
	 * @param mouseYaw   raw mouse yaw delta in degrees (what vanilla would turn)
	 * @param mousePitch raw mouse pitch delta in degrees
	 * @param seconds    frame time
	 */
	public void update(float mouseYaw, float mousePitch, double seconds) {
		this.addDirect(mouseYaw * this.sensitivity, mousePitch * this.sensitivity);
		float dt = (float) MathHelper.clamp(seconds, 0.0, 0.1);
		this.yawStep = MathHelper.clamp(this.pendingYaw, -this.maxYawRate * dt, this.maxYawRate * dt);
		this.pitchStep = MathHelper.clamp(this.pendingPitch, -this.maxPitchRate * dt, this.maxPitchRate * dt);
		this.pendingYaw -= this.yawStep;
		this.pendingPitch -= this.pitchStep;
	}

	public void reset() {
		this.pendingYaw = 0.0F;
		this.pendingPitch = 0.0F;
		this.yawStep = 0.0F;
		this.pitchStep = 0.0F;
	}
}
