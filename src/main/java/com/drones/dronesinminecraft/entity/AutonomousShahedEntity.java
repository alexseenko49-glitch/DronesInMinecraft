package com.drones.dronesinminecraft.entity;

import com.drones.dronesinminecraft.registry.ModItems;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MovementType;
import net.minecraft.item.Item;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Autonomous Shahed: same airframe and warhead as the {@link ShahedEntity}, but nobody flies it.
 *
 * <ul>
 *   <li>Placed with its item it waits {@link #LAUNCH_DELAY} ticks, then takes off on its own (the 3 second
 *       explosion protection starts at take-off).</li>
 *   <li>It homes in on the nearest known air-defence turret ({@link PvoRegistry}, loaded or not) within
 *       {@link #SEARCH_RANGE} blocks: cruising at {@link #CRUISE_ALTITUDE} blocks above the terrain with a
 *       limited turn rate, then diving onto the turret once within {@link #DIVE_DISTANCE} blocks.</li>
 *   <li>Without a turret it flies straight on (keeping its altitude) and self-destructs after
 *       {@link #NO_TARGET_TICKS} ticks; with one it gives up after {@link #MAX_FLIGHT_TICKS}.</li>
 *   <li>It keeps its own chunks loaded while flying (the {@code REMOTE_CRAFT} ticket, via
 *       {@link RemoteControlledEntity#selfLoadTicks}) and explodes on any collision.</li>
 * </ul>
 * The Drone Remote cannot link to it. Air defence treats it like any Shahed.
 */
public class AutonomousShahedEntity extends ShahedEntity {
	public static final int LAUNCH_DELAY = 20;
	public static final double SEARCH_RANGE = 1000.0;
	public static final double SPEED = 1.0;
	public static final double CRUISE_ALTITUDE = 20.0;
	public static final double DIVE_DISTANCE = 40.0;
	/** Turn rate, degrees per tick. */
	public static final float TURN_RATE = 3.0F;
	public static final float DIVE_TURN_RATE = 5.0F;
	public static final int NO_TARGET_TICKS = 1200;
	public static final int MAX_FLIGHT_TICKS = 6000;
	private static final int RESCAN_INTERVAL = 20;
	private static final float TAKEOFF_PITCH = -15.0F;
	private static final int TAKEOFF_TICKS = 25;

	// --- server state ---
	private int launchDelay = LAUNCH_DELAY;
	private boolean launched;
	private int flightTicks;
	private int noTargetTicks;
	@Nullable
	private UUID targetUuid;
	@Nullable
	private Vec3d targetPos;
	private int rescan;

	public AutonomousShahedEntity(EntityType<? extends AutonomousShahedEntity> type, World world) {
		super(type, world);
	}

	@Override
	protected Item getPickupItem() {
		return ModItems.AUTONOMOUS_SHAHED;
	}

	@Override
	public boolean canBeRemoteControlled() {
		return false;
	}

	@Override
	public void setController(ServerPlayerEntity player) {
		// never piloted
	}

	@Override
	protected boolean canBePickedUp() {
		return !this.launched;
	}

	@Override
	public boolean isFlying() {
		return this.launched;
	}

	public boolean isLaunched() {
		return this.launched;
	}

	@Override
	public boolean isAirThreat() {
		return this.launched || super.isAirThreat();
	}

	@Override
	protected void serverTick(ServerWorld world, boolean controlled) {
		if (!this.launched) {
			Vec3d velocity = this.getVelocity();
			double vy = this.isOnGround() ? 0.0 : Math.max(velocity.y - 0.04, -1.5);
			velocity = new Vec3d(velocity.x * 0.6, vy, velocity.z * 0.6);
			this.setVelocity(velocity);
			this.move(MovementType.SELF, velocity);
			if (--this.launchDelay <= 0) {
				this.launch(world);
			}
			return;
		}

		this.flightTicks++;
		this.selfLoadTicks = 40; // keep our own chunks loaded and ticking (refreshed by the base class)

		if (--this.rescan <= 0) {
			this.rescan = RESCAN_INTERVAL;
			this.updateTarget(world);
		}

		float wantedYaw = this.getYaw();
		float wantedPitch;
		float turnRate = TURN_RATE;
		double terrain = this.terrainHeightAhead(world);

		if (this.targetPos != null) {
			Vec3d delta = this.targetPos.subtract(this.getEntityPos());
			double horizontal = delta.horizontalLength();
			wantedYaw = (float) (MathHelper.atan2(-delta.x, delta.z) * MathHelper.DEGREES_PER_RADIAN);
			if (horizontal <= DIVE_DISTANCE) {
				// terminal dive straight at the turret
				wantedPitch = (float) (-MathHelper.atan2(delta.y, horizontal) * MathHelper.DEGREES_PER_RADIAN);
				turnRate = DIVE_TURN_RATE;
			} else {
				double altitude = Math.max(terrain, this.targetPos.y) + CRUISE_ALTITUDE;
				wantedPitch = this.altitudePitch(altitude);
			}
		} else {
			wantedPitch = this.altitudePitch(terrain + CRUISE_ALTITUDE);
			if (++this.noTargetTicks > NO_TARGET_TICKS) {
				this.explode(world);
				return;
			}
		}
		if (this.flightTicks < TAKEOFF_TICKS) {
			wantedPitch = Math.min(wantedPitch, TAKEOFF_PITCH);
		}
		if (this.flightTicks > MAX_FLIGHT_TICKS) {
			this.explode(world);
			return;
		}

		float yawDiff = MathHelper.wrapDegrees(wantedYaw - this.getYaw());
		this.setYaw(MathHelper.wrapDegrees(this.getYaw() + MathHelper.clamp(yawDiff, -turnRate, turnRate)));
		this.setPitch(MathHelper.clamp(this.getPitch() + MathHelper.clamp(wantedPitch - this.getPitch(), -turnRate, turnRate), -60.0F, 80.0F));

		Vec3d direction = this.getRotationVector(this.getPitch(), this.getYaw());
		double speed = this.flightTicks < TAKEOFF_TICKS ? SPEED * (0.5 + 0.5 * this.flightTicks / TAKEOFF_TICKS) : SPEED;
		Vec3d velocity = this.getVelocity().lerp(direction.multiply(speed), 0.3);
		this.setVelocity(velocity);
		this.move(MovementType.SELF, velocity);
		if (this.isRemoved()) {
			return;
		}

		if (this.age % 2 == 0) {
			Vec3d back = direction.multiply(-1.4);
			world.spawnParticles(ParticleTypes.SMOKE, this.getX() + back.x, this.getBodyY(0.5) + back.y, this.getZ() + back.z,
				1, 0.05, 0.05, 0.05, 0.0);
		}
		if (this.age % 40 == 0) {
			world.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENTITY_BEE_LOOP_AGGRESSIVE, SoundCategory.HOSTILE, 3.0F, 0.5F);
		}

		if (!this.hasExplosionProtection()) {
			boolean crashed = this.horizontalCollision || this.verticalCollision || this.isTouchingWater() || this.isInLava()
				|| this.isTouchingOtherEntity(world);
			if (crashed) {
				this.explode(world);
			}
		}
	}

	private void launch(ServerWorld world) {
		this.launched = true;
		this.flightTicks = 0;
		this.noTargetTicks = 0;
		this.graceTicks = GRACE_TICKS;
		this.rescan = 0;
		this.setPitch(TAKEOFF_PITCH);
		world.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, SoundCategory.HOSTILE, 2.0F, 0.6F);
	}

	/** Pitch that steers towards the given altitude (climbs at up to 40 degrees, dives at up to 25). */
	private float altitudePitch(double altitude) {
		double error = altitude - this.getY();
		return (float) MathHelper.clamp(-error * 2.0, -40.0, 25.0);
	}

	/** Highest terrain under and up to 64 blocks ahead of the craft (only loaded chunks are sampled). */
	private double terrainHeightAhead(ServerWorld world) {
		Vec3d velocity = this.getVelocity();
		double best = world.getBottomY();
		Vec3d horizontal = new Vec3d(velocity.x, 0.0, velocity.z);
		Vec3d step = horizontal.lengthSquared() > 1.0E-4 ? horizontal.normalize().multiply(8.0) : Vec3d.ZERO;
		for (int i = 0; i <= 8; i++) {
			int x = MathHelper.floor(this.getX() + step.x * i);
			int z = MathHelper.floor(this.getZ() + step.z * i);
			if (world.isChunkLoaded(x >> 4, z >> 4)) {
				best = Math.max(best, world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z));
			}
		}
		return best;
	}

	/**
	 * Re-acquires the nearest turret from the {@link PvoRegistry} (last known positions, loaded or not). The
	 * turret entity itself is only resolved when its chunk is loaded (e.g. once we are close, by our own ticket):
	 * then its live position is used. A remembered spot with nothing there is forgotten on arrival.
	 */
	private void updateTarget(ServerWorld world) {
		if (this.targetUuid != null && this.targetPos != null) {
			Entity current = world.getEntity(this.targetUuid);
			if (current instanceof PvoEntity turret && turret.isAlive()) {
				this.targetPos = turret.getBoundingBox().getCenter();
				PvoRegistry.update(world, turret.getUuid(), this.targetPos);
			} else if (this.getEntityPos().squaredDistanceTo(this.targetPos) < 24.0 * 24.0
				&& world.isChunkLoaded(MathHelper.floor(this.targetPos.x) >> 4, MathHelper.floor(this.targetPos.z) >> 4)) {
				// arrived and the turret is gone
				PvoRegistry.remove(world, this.targetUuid);
				this.targetUuid = null;
				this.targetPos = null;
			}
		}
		var nearest = PvoRegistry.findNearest(world, this.getEntityPos(), SEARCH_RANGE);
		if (nearest != null) {
			this.targetUuid = nearest.getKey();
			this.targetPos = nearest.getValue();
			this.noTargetTicks = 0;
		} else {
			this.targetUuid = null;
			this.targetPos = null;
		}
	}

	@Nullable
	public Vec3d getTargetPos() {
		return this.targetPos;
	}

	@Override
	protected void readCustomData(ReadView view) {
		super.readCustomData(view);
		this.launched = view.getBoolean("Launched", false);
		this.launchDelay = view.getInt("LaunchDelay", LAUNCH_DELAY);
		this.flightTicks = view.getInt("FlightTicks", 0);
	}

	@Override
	protected void writeCustomData(WriteView view) {
		super.writeCustomData(view);
		view.putBoolean("Launched", this.launched);
		view.putInt("LaunchDelay", this.launchDelay);
		view.putInt("FlightTicks", this.flightTicks);
	}
}
