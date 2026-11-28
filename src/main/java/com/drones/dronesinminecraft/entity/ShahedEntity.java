package com.drones.dronesinminecraft.entity;

import com.drones.dronesinminecraft.registry.ModItems;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MovementType;
import net.minecraft.item.Item;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Fixed-wing loitering munition ("Shahed").
 *
 * <ul>
 *   <li>Always flies forward along its look direction; W speeds up, S slows down, it can never hover.</li>
 *   <li>Steered by mouse (with heavy, rate-limited turning on the client), Space / Shift pitch up / down.</li>
 *   <li>Controllable up to {@link #MAX_RANGE} blocks. When the pilot leaves (or the signal is lost) it keeps
 *       gliding straight on and explodes on impact or when it runs out of fuel.</li>
 *   <li>Explodes like five TNT ({@link #EXPLOSION_POWER}) and additionally destroys each obsidian / crying
 *       obsidian block within {@link #OBSIDIAN_RADIUS} with a {@link #OBSIDIAN_BREAK_CHANCE} chance.</li>
 * </ul>
 */
public class ShahedEntity extends RemoteControlledEntity {
	public static final double MAX_RANGE = 1000.0;
	public static final float EXPLOSION_POWER = 8.0F;
	/** Shot down by air defence: the warhead only partially detonates. */
	public static final float SHOT_DOWN_EXPLOSION_POWER = 4.0F;
	public static final int OBSIDIAN_RADIUS = 4;
	public static final float OBSIDIAN_BREAK_CHANCE = 0.2F;

	public static final double CRUISE_SPEED = 1.0;
	public static final double MAX_SPEED = 1.6;
	public static final double MIN_SPEED = 0.6;
	private static final double SPEED_CHANGE = 0.03;
	/** How fast the velocity follows the nose: lower = more inertia. */
	private static final double STEERING = 0.3;
	/** While taking off from the ground the nose is held at least this much up. */
	private static final float TAKEOFF_PITCH = -15.0F;
	private static final int TAKEOFF_TICKS = 25;
	/** Unpowered glide after the pilot left: fuel for this many ticks, then it detonates in the air. */
	private static final int COAST_TICKS = 200;

	// --- server state ---
	private double speed;
	private int takeoffTicks;
	private boolean coasting;
	private int coastTicks;

	public ShahedEntity(EntityType<? extends ShahedEntity> type, World world) {
		super(type, world);
	}

	@Override
	public double getMaxControlRange() {
		return MAX_RANGE;
	}

	@Override
	protected Item getPickupItem() {
		return ModItems.SHAHED;
	}

	@Override
	protected float getExplosionPower() {
		return EXPLOSION_POWER;
	}

	@Override
	protected float getShotDownExplosionPower() {
		return SHOT_DOWN_EXPLOSION_POWER;
	}

	@Override
	public String getControlStartMessageKey() {
		return "message.dronesinminecraft.control_start_shahed";
	}

	@Override
	public float getMinPitch() {
		return -60.0F;
	}

	@Override
	public float getMaxPitch() {
		return 70.0F;
	}

	/** Speeds in blocks per tick (overridden by the faster Palianytsia). */
	public double getCruiseSpeed() {
		return CRUISE_SPEED;
	}

	public double getMaxSpeed() {
		return MAX_SPEED;
	}

	public double getMinSpeed() {
		return MIN_SPEED;
	}

	@Override
	public int getAirTargetPriority() {
		return PRIORITY_SHAHED;
	}

	@Override
	protected boolean canBePickedUp() {
		return !this.coasting;
	}

	@Override
	protected void onControlStart() {
		this.coasting = false;
		this.coastTicks = 0;
		if (this.isOnGround() || this.getVelocity().lengthSquared() < 0.25) {
			// launch: start slow, nose up, and accelerate to cruise speed
			this.takeoffTicks = TAKEOFF_TICKS;
			this.speed = this.getMinSpeed() * 0.8;
			if (this.getPitch() > TAKEOFF_PITCH) {
				this.setPitch(TAKEOFF_PITCH);
			}
		} else {
			this.speed = Math.max(this.getMinSpeed(), this.getVelocity().length());
		}
	}

	@Override
	protected void onControlEnd() {
		if (!this.isOnGround()) {
			this.coasting = true;
			this.coastTicks = 0;
			this.selfLoadTicks = COAST_TICKS + 40;
		}
	}

	/** True while the engine is running (piloted or gliding on after the pilot left). */
	public boolean isFlying() {
		return this.isControlled() || this.coasting;
	}

	@Override
	protected void serverTick(ServerWorld world, boolean controlled) {
		Vec3d velocity = this.getVelocity();

		if (controlled) {
			double target = this.getCruiseSpeed();
			if (this.inputForward > 0.0F) {
				target = this.getMaxSpeed();
			} else if (this.inputForward < 0.0F) {
				target = this.getMinSpeed();
			}
			this.speed += MathHelper.clamp(target - this.speed, -SPEED_CHANGE, SPEED_CHANGE);

			float pitch = this.getPitch();
			if (this.takeoffTicks > 0) {
				this.takeoffTicks--;
				pitch = Math.min(pitch, TAKEOFF_PITCH);
			}
			Vec3d direction = this.getRotationVector(pitch, this.getYaw());
			velocity = velocity.lerp(direction.multiply(this.speed), STEERING);
		} else if (this.coasting) {
			// Engine still running, nobody steering: straight on, slowly sinking.
			velocity = velocity.multiply(0.995).add(0.0, -0.02, 0.0);
			this.alignWithVelocity(velocity);
			if (++this.coastTicks > COAST_TICKS) {
				this.explode(world);
				return;
			}
		} else {
			// Parked: falls and rests on the ground.
			double vy = this.isOnGround() ? 0.0 : Math.max(velocity.y - 0.04, -1.5);
			double drag = this.isOnGround() ? 0.6 : 0.98;
			velocity = new Vec3d(velocity.x * drag, vy, velocity.z * drag);
			if (velocity.horizontalLengthSquared() < 1.0E-6) {
				velocity = new Vec3d(0.0, velocity.y, 0.0);
			}
			this.selfLoadTicks = 0;
		}

		this.setVelocity(velocity);
		this.move(MovementType.SELF, velocity);

		if (this.isRemoved()) {
			return;
		}

		boolean flying = controlled || this.coasting;
		if (flying && this.age % 2 == 0) {
			Vec3d back = this.getRotationVector(this.getPitch(), this.getYaw()).multiply(-1.4);
			world.spawnParticles(ParticleTypes.SMOKE, this.getX() + back.x, this.getBodyY(0.5) + back.y, this.getZ() + back.z,
				1, 0.05, 0.05, 0.05, 0.0);
		}

		if (this.hasExplosionProtection()) {
			if (this.coasting && this.isOnGround()) {
				// came down softly during the protection window: just park
				this.coasting = false;
			}
			return;
		}

		if (flying) {
			boolean crashed = this.horizontalCollision || this.verticalCollision || this.isTouchingWater() || this.isInLava()
				|| this.isTouchingOtherEntity(world);
			if (crashed) {
				this.explode(world);
			}
		}
	}

	protected void alignWithVelocity(Vec3d velocity) {
		if (velocity.lengthSquared() < 1.0E-4) {
			return;
		}
		double horizontal = velocity.horizontalLength();
		this.setYaw((float) (MathHelper.atan2(-velocity.x, velocity.z) * MathHelper.DEGREES_PER_RADIAN));
		this.setPitch((float) (-MathHelper.atan2(velocity.y, horizontal) * MathHelper.DEGREES_PER_RADIAN));
	}

	@Override
	protected void afterExplosion(ServerWorld world, Vec3d center, boolean shotDown) {
		if (!shotDown) {
			breakObsidian(world, center);
		}
	}

	/** Each obsidian / crying obsidian block inside the radius is destroyed with a 20% chance. */
	private void breakObsidian(ServerWorld world, Vec3d center) {
		BlockPos origin = BlockPos.ofFloored(center);
		double radiusSq = (OBSIDIAN_RADIUS + 0.5) * (OBSIDIAN_RADIUS + 0.5);
		BlockPos.Mutable pos = new BlockPos.Mutable();
		for (int dx = -OBSIDIAN_RADIUS; dx <= OBSIDIAN_RADIUS; dx++) {
			for (int dy = -OBSIDIAN_RADIUS; dy <= OBSIDIAN_RADIUS; dy++) {
				for (int dz = -OBSIDIAN_RADIUS; dz <= OBSIDIAN_RADIUS; dz++) {
					if (dx * dx + dy * dy + dz * dz > radiusSq) {
						continue;
					}
					pos.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
					BlockState state = world.getBlockState(pos);
					if ((state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.CRYING_OBSIDIAN))
						&& world.random.nextFloat() < OBSIDIAN_BREAK_CHANCE) {
						world.breakBlock(pos, false);
					}
				}
			}
		}
	}
}
