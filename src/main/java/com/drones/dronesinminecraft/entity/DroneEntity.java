package com.drones.dronesinminecraft.entity;

import com.drones.dronesinminecraft.control.DroneControlManager;
import com.drones.dronesinminecraft.network.DroneInputPayload;
import com.drones.dronesinminecraft.registry.ModComponents;
import com.drones.dronesinminecraft.registry.ModItems;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.PositionInterpolator;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;
import net.minecraft.world.explosion.Explosion;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Remote-controlled kamikaze drone.
 *
 * <p>Movement is server-authoritative: the controlling client sends its input every tick
 * ({@link DroneInputPayload}) and the server moves the drone; other clients (and the controller)
 * receive the position through the normal entity tracker and interpolate it.
 * Only the rotation is predicted on the controlling client so mouse look feels instant.
 */
public class DroneEntity extends Entity {
	private static final TrackedData<Boolean> CONTROLLED = DataTracker.registerData(DroneEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

	/** Explosion protection after spawning / taking off: 3 seconds. */
	public static final int GRACE_TICKS = 60;
	public static final float EXPLOSION_POWER = 3.0F;

	private static final double SPEED = 0.5;
	private static final double BOOST_SPEED = 0.9;
	private static final double VERTICAL_SPEED = 0.35;
	private static final double ACCELERATION = 0.25;
	/** Minimum speed (blocks/tick) along the collision axis that counts as a crash while controlled. */
	private static final double CRASH_SPEED_CONTROLLED = 0.12;
	/** Same for an uncontrolled drone that is still coasting (e.g. after the pilot exited mid-flight). */
	private static final double CRASH_SPEED_UNCONTROLLED = 0.6;
	/** Input older than this many ticks is treated as "no keys pressed" (lag / stalled client). */
	private static final int INPUT_TIMEOUT = 10;

	private final PositionInterpolator interpolator = new PositionInterpolator(this, 2);

	// --- server state ---
	private int graceTicks = GRACE_TICKS;
	@Nullable
	private UUID controllerUuid;
	private float inputForward;
	private float inputStrafe;
	private boolean inputUp;
	private boolean inputDown;
	private boolean inputBoost;
	private int ticksSinceInput;
	private boolean exploded;

	/**
	 * Client only: true on the client of the player who is flying this drone.
	 * Rotation then comes from the local mouse instead of the (lagging) server.
	 */
	public boolean clientLocalControl;

	public DroneEntity(EntityType<? extends DroneEntity> type, World world) {
		super(type, world);
		this.setNoGravity(true); // gravity is handled manually in tick()
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(CONTROLLED, false);
	}

	// ------------------------------------------------------------------ control

	public boolean isControlled() {
		return this.dataTracker.get(CONTROLLED);
	}

	@Nullable
	public UUID getControllerUuid() {
		return this.controllerUuid;
	}

	/** Server: assigns a pilot. Resets the take-off grace period. */
	public void setController(ServerPlayerEntity player) {
		this.controllerUuid = player.getUuid();
		this.dataTracker.set(CONTROLLED, true);
		this.graceTicks = GRACE_TICKS;
		this.resetInput();
	}

	/** Server: forget the pilot (does not notify anyone, see {@link DroneControlManager#release}). */
	public void clearController() {
		this.controllerUuid = null;
		this.dataTracker.set(CONTROLLED, false);
		this.resetInput();
	}

	private void resetInput() {
		this.inputForward = 0.0F;
		this.inputStrafe = 0.0F;
		this.inputUp = false;
		this.inputDown = false;
		this.inputBoost = false;
		this.ticksSinceInput = 0;
	}

	public boolean hasExplosionProtection() {
		return this.graceTicks > 0;
	}

	/** Server: input from the controlling client. Values are sanitised here. */
	public void applyInput(DroneInputPayload input) {
		this.inputForward = sanitize(input.forward(), -1.0F, 1.0F);
		this.inputStrafe = sanitize(input.strafe(), -1.0F, 1.0F);
		this.inputUp = input.up();
		this.inputDown = input.down();
		this.inputBoost = input.boost();
		this.ticksSinceInput = 0;
		if (Float.isFinite(input.yaw())) {
			this.setYaw(MathHelper.wrapDegrees(input.yaw()));
		}
		this.setPitch(sanitize(input.pitch(), -90.0F, 90.0F));
		if (input.detonate() && this.getEntityWorld() instanceof ServerWorld world) {
			this.explode(world);
		}
	}

	private static float sanitize(float value, float min, float max) {
		return Float.isFinite(value) ? MathHelper.clamp(value, min, max) : 0.0F;
	}

	// ------------------------------------------------------------------ tick / physics

	@Override
	public void tick() {
		super.tick();
		World world = this.getEntityWorld();

		if (world.isClient()) {
			float yaw = this.getYaw();
			float pitch = this.getPitch();
			this.interpolator.tick();
			if (this.clientLocalControl) {
				// keep the locally predicted look direction
				this.setYaw(yaw);
				this.setPitch(pitch);
			}
			return;
		}

		ServerWorld serverWorld = (ServerWorld) world;
		if (this.graceTicks > 0) {
			this.graceTicks--;
		}

		// Safety net: a controller the manager does not know about is stale.
		if (this.controllerUuid != null && DroneControlManager.getControlledDrone(this.controllerUuid) != this) {
			this.clearController();
		}
		boolean controlled = this.controllerUuid != null;

		Vec3d velocity = this.getVelocity();
		if (controlled) {
			if (++this.ticksSinceInput > INPUT_TIMEOUT) {
				this.resetInput();
			}
			velocity = velocity.lerp(this.computeTargetVelocity(), ACCELERATION);
		} else {
			// Unpowered: strong air drag and a slow, safe descent; rests on the ground.
			double vy = this.isOnGround() ? 0.0 : Math.max(velocity.y - 0.01, -0.12);
			double drag = this.isOnGround() ? 0.5 : 0.85;
			velocity = new Vec3d(velocity.x * drag, vy, velocity.z * drag);
			if (velocity.horizontalLengthSquared() < 1.0E-6) {
				velocity = new Vec3d(0.0, velocity.y, 0.0);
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
			crashed = this.isTouchingOtherEntity(serverWorld);
		}

		if (crashed) {
			this.explode(serverWorld);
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

	private boolean isTouchingOtherEntity(ServerWorld world) {
		List<Entity> entities = world.getOtherEntities(this, this.getBoundingBox().expand(0.05),
			entity -> entity.isAlive() && !entity.isSpectator() && !(entity instanceof ItemEntity)
				&& (entity.canHit() || entity.isPushable() || entity instanceof PlayerEntity));
		return !entities.isEmpty();
	}

	/** Server: blow up and disappear. The pilot (if any) gets their camera back first. */
	public void explode(ServerWorld world) {
		if (this.exploded || this.isRemoved()) {
			return;
		}
		this.exploded = true;
		DroneControlManager.release(this, Text.translatable("message.dronesinminecraft.drone_destroyed"));
		this.discard();
		world.createExplosion(this, this.getX(), this.getBodyY(0.5), this.getZ(), EXPLOSION_POWER, World.ExplosionSourceType.TNT);
	}

	@Override
	public void remove(RemovalReason reason) {
		if (!this.getEntityWorld().isClient() && this.controllerUuid != null) {
			DroneControlManager.release(this, Text.translatable("message.dronesinminecraft.control_end"));
		}
		super.remove(reason);
	}

	// ------------------------------------------------------------------ damage / interaction

	@Override
	public boolean isImmuneToExplosion(Explosion explosion) {
		return this.hasExplosionProtection() || super.isImmuneToExplosion(explosion);
	}

	@Override
	public boolean clientDamage(DamageSource source) {
		return true;
	}

	@Override
	public boolean damage(ServerWorld world, DamageSource source, float amount) {
		if (this.isRemoved() || this.isAlwaysInvulnerableTo(source)) {
			return false;
		}

		if (source.getAttacker() instanceof PlayerEntity player && source.isDirect() && !this.isControlled()) {
			// Punching an idle drone picks it up.
			this.pickUp(world, player);
			return true;
		}

		if (this.hasExplosionProtection()) {
			return false;
		}

		// Anything else (explosions, arrows, fire, a hit while flying...) sets it off.
		this.explode(world);
		return true;
	}

	@Override
	public ActionResult interact(PlayerEntity player, Hand hand) {
		ItemStack stack = player.getStackInHand(hand);

		if (stack.isOf(ModItems.DRONE_REMOTE)) {
			if (!this.getEntityWorld().isClient()) {
				stack.set(ModComponents.LINKED_DRONE, this.getUuid());
				player.sendMessage(Text.translatable("message.dronesinminecraft.linked"), true);
				this.playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 0.5F, 1.8F);
			}
			return ActionResult.SUCCESS;
		}

		if (player.isSneaking() && stack.isEmpty() && !this.isControlled()) {
			if (this.getEntityWorld() instanceof ServerWorld world) {
				this.pickUp(world, player);
			}
			return ActionResult.SUCCESS;
		}

		return ActionResult.PASS;
	}

	private void pickUp(ServerWorld world, PlayerEntity player) {
		ItemStack item = new ItemStack(ModItems.DRONE);
		if (this.hasCustomName()) {
			item.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, this.getCustomName());
		}
		if (!player.getAbilities().creativeMode || !player.getInventory().contains(item)) {
			player.getInventory().offerOrDrop(item);
		}
		world.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENTITY_ITEM_PICKUP, SoundCategory.PLAYERS, 0.4F, 1.2F);
		this.emitGameEvent(GameEvent.ENTITY_INTERACT, player);
		this.discard();
	}

	@Override
	public boolean canHit() {
		return !this.isRemoved();
	}

	@Override
	public ItemStack getPickBlockStack() {
		return new ItemStack(ModItems.DRONE);
	}

	@Override
	public PositionInterpolator getInterpolator() {
		return this.interpolator;
	}

	// ------------------------------------------------------------------ persistence

	@Override
	protected void readCustomData(ReadView view) {
		// The pilot link is intentionally not saved: after a reload the drone is idle.
	}

	@Override
	protected void writeCustomData(WriteView view) {
	}
}
