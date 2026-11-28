package com.drones.dronesinminecraft.entity;

import com.drones.dronesinminecraft.registry.ModItems;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MovementType;
import net.minecraft.item.Item;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Remote-controlled kamikaze quadcopter: hovers, flies in any direction relative to its yaw,
 * explodes on impact or on command. All the control plumbing lives in {@link RemoteControlledEntity}.
 */
public class DroneEntity extends RemoteControlledEntity {
	public static final float EXPLOSION_POWER = 3.0F;
	/** Control range in blocks (independent of the render / simulation distance). */
	public static final double MAX_RANGE = 256.0;

	private static final double SPEED = 0.5;
	private static final double BOOST_SPEED = 0.9;
	private static final double VERTICAL_SPEED = 0.35;
	private static final double ACCELERATION = 0.25;
	/** Minimum speed (blocks/tick) along the collision axis that counts as a crash while controlled. */
	private static final double CRASH_SPEED_CONTROLLED = 0.12;
	/** Same for an uncontrolled drone that is still coasting (e.g. after the pilot exited mid-flight). */
	private static final double CRASH_SPEED_UNCONTROLLED = 0.6;
	/** After the pilot leaves mid-air the drone keeps its chunks loaded this long so it can land. */
	private static final int SELF_LOAD_AFTER_RELEASE = 400;

	public DroneEntity(EntityType<? extends DroneEntity> type, World world) {
		super(type, world);
	}

	@Override
	public double getMaxControlRange() {
		return MAX_RANGE;
	}

	@Override
	protected Item getPickupItem() {
		return ModItems.DRONE;
	}

	@Override
	protected float getExplosionPower() {
		return EXPLOSION_POWER;
	}

	@Override
	public String getControlStartMessageKey() {
		return "message.dronesinminecraft.control_start";
	}

	@Override
	protected void onControlEnd() {
		if (!this.isOnGround()) {
			this.selfLoadTicks = SELF_LOAD_AFTER_RELEASE;
		}
	}

	@Override
	protected void serverTick(ServerWorld world, boolean controlled) {
		Vec3d velocity = this.getVelocity();
		if (controlled) {
			velocity = velocity.lerp(this.computeTargetVelocity(), ACCELERATION);
		} else {
			// Unpowered: strong air drag and a slow, safe descent; rests on the ground.
			double vy = this.isOnGround() ? 0.0 : Math.max(velocity.y - 0.01, -0.12);
			double drag = this.isOnGround() ? 0.5 : 0.85;
			velocity = new Vec3d(velocity.x * drag, vy, velocity.z * drag);
			if (velocity.horizontalLengthSquared() < 1.0E-6) {
				velocity = new Vec3d(0.0, velocity.y, 0.0);
			}
			if (this.isOnGround()) {
				this.selfLoadTicks = 0;
			}
		}

		if (this.isTouchingWater()) {
			velocity = velocity.multiply(0.6);
		}

		this.setVelocity(velocity);
		this.move(MovementType.SELF, velocity);

		if (this.isRemoved() || this.hasExplosionProtection()) {
			return;
		}

		// --- crash detection ---
		double threshold = controlled ? CRASH_SPEED_CONTROLLED : CRASH_SPEED_UNCONTROLLED;
		boolean crashed = (this.horizontalCollision && velocity.horizontalLength() > threshold)
			|| (this.verticalCollision && Math.abs(velocity.y) > threshold);

		if (!crashed && controlled) {
			crashed = this.isTouchingOtherEntity(world);
		}

		if (crashed) {
			this.explode(world);
		}
	}

	/** Horizontal movement relative to the drone yaw (same formula as vanilla movement input). */
	private Vec3d computeTargetVelocity() {
		double speed = this.inputBoost ? BOOST_SPEED : SPEED;
		double forward = this.inputForward;
		double strafe = this.inputStrafe;
		double length = Math.sqrt(forward * forward + strafe * strafe);
		if (length > 1.0) {
			forward /= length;
			strafe /= length;
		}
		float yawRad = this.getYaw() * MathHelper.RADIANS_PER_DEGREE;
		double sin = MathHelper.sin(yawRad);
		double cos = MathHelper.cos(yawRad);
		double vx = (strafe * cos - forward * sin) * speed;
		double vz = (forward * cos + strafe * sin) * speed;
		double vy = 0.0;
		if (this.inputUp && !this.inputDown) {
			vy = VERTICAL_SPEED;
		} else if (this.inputDown && !this.inputUp) {
			vy = -VERTICAL_SPEED;
		}
		return new Vec3d(vx, vy, vz);
	}
}
