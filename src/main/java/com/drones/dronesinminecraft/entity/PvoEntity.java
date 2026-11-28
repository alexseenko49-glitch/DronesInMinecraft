package com.drones.dronesinminecraft.entity;

import com.drones.dronesinminecraft.registry.ModEntities;
import com.drones.dronesinminecraft.registry.ModItems;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.PositionInterpolator;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/**
 * Air-defence turret ("PVO").
 *
 * <ul>
 *   <li>Right-click: sit in it. The rider cannot walk; mouse look (heavy, see the client) turns the turret,
 *       attack fires flak shells. Sneak or the exit key gets out.</li>
 *   <li>Sneak + right-click (not mounted): toggles the automatic mode. Unmanned and in automatic mode it
 *       searches for the nearest flying Shahed (then drone) in line of sight, turns towards the lead point with a
 *       limited turn rate and fires when on target.</li>
 *   <li>Punch it (nobody inside) to pick it up.</li>
 * </ul>
 *
 * <p>The entity yaw / pitch are the turret / barrel angles (the base never rotates).
 */
public class PvoEntity extends Entity {
	private static final TrackedData<Boolean> AUTO = DataTracker.registerData(PvoEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

	public static final int FIRE_COOLDOWN = 4;
	public static final double SHELL_SPEED = 4.0;
	/** Shell spread (standard deviation-ish, see {@link PvoShellEntity#setVelocity}). */
	public static final float SPREAD = 0.6F;
	public static final double AUTO_RANGE = 96.0;
	/** Automatic mode turn rate, degrees per tick. */
	public static final float AUTO_TURN_RATE = 4.0F;
	/** Automatic mode fires when the barrels are within this many degrees of the lead point. */
	public static final float AUTO_FIRE_ANGLE = 3.0F;
	public static final float MIN_PITCH = -85.0F;
	public static final float MAX_PITCH = 20.0F;
	/** Height of the barrel pivot above the ground (model y = 15 px). */
	public static final double BARREL_HEIGHT = 9.0 / 16.0;
	/** Distance from the pivot to the muzzle. */
	public static final double BARREL_LENGTH = 14.0 / 16.0;
	private static final float MAX_HEALTH = 30.0F;

	private final PositionInterpolator interpolator = new PositionInterpolator(this, 3);

	private int fireCooldown;
	private boolean leftBarrel;
	private float health = MAX_HEALTH;
	@Nullable
	private Entity target;
	private int scanCooldown;

	public PvoEntity(EntityType<? extends PvoEntity> type, World world) {
		super(type, world);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(AUTO, false);
	}

	public boolean isAutoMode() {
		return this.dataTracker.get(AUTO);
	}

	public void setAutoMode(boolean auto) {
		this.dataTracker.set(AUTO, auto);
		this.target = null;
	}

	// ------------------------------------------------------------------ tick

	@Override
	public void tick() {
		super.tick();
		if (this.getEntityWorld().isClient()) {
			this.interpolator.tick();
			return;
		}
		ServerWorld world = (ServerWorld) this.getEntityWorld();
		if (this.age % 20 == 1) {
			PvoRegistry.update(world, this.getUuid(), this.getBoundingBox().getCenter());
		}

		// gravity: the turret stands on the ground
		Vec3d velocity = this.getVelocity();
		double vy = this.isOnGround() ? 0.0 : Math.max(velocity.y - 0.04, -2.0);
		velocity = new Vec3d(velocity.x * 0.5, vy, velocity.z * 0.5);
		if (velocity.horizontalLengthSquared() < 1.0E-6) {
			velocity = new Vec3d(0.0, velocity.y, 0.0);
		}
		this.setVelocity(velocity);
		if (velocity.lengthSquared() > 0.0 || !this.isOnGround()) {
			this.move(MovementType.SELF, velocity);
		}

		if (this.fireCooldown > 0) {
			this.fireCooldown--;
		}

		if (this.getFirstPassenger() instanceof PlayerEntity rider) {
			this.target = null;
			this.aim(rider.getYaw(), rider.getPitch());
		} else if (this.isAutoMode()) {
			this.tickAutoAim(world);
		}
	}

	private void aim(float yaw, float pitch) {
		this.setYaw(MathHelper.wrapDegrees(yaw));
		this.setPitch(MathHelper.clamp(pitch, MIN_PITCH, MAX_PITCH));
	}

	public Vec3d getBarrelPivot() {
		return new Vec3d(this.getX(), this.getY() + BARREL_HEIGHT, this.getZ());
	}

	// ------------------------------------------------------------------ automatic mode

	private void tickAutoAim(ServerWorld world) {
		if (this.target != null && !this.isValidTarget(this.target)) {
			this.target = null;
		}
		if (--this.scanCooldown <= 0) {
			this.scanCooldown = 5;
			Entity best = this.findTarget(world);
			if (best != null) {
				this.target = best;
			}
		}
		if (this.target == null) {
			// idle: slow search sweep
			this.setYaw(MathHelper.wrapDegrees(this.getYaw() + 1.0F));
			this.setPitch(approach(this.getPitch(), -20.0F, 1.0F));
			return;
		}

		Vec3d pivot = this.getBarrelPivot();
		Vec3d aimPoint = this.leadPoint(pivot, this.target);
		Vec3d delta = aimPoint.subtract(pivot);
		float wantedYaw = (float) (MathHelper.atan2(-delta.x, delta.z) * MathHelper.DEGREES_PER_RADIAN);
		float wantedPitch = (float) (-MathHelper.atan2(delta.y, delta.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN);
		wantedPitch = MathHelper.clamp(wantedPitch, MIN_PITCH, MAX_PITCH);

		float yawDiff = MathHelper.wrapDegrees(wantedYaw - this.getYaw());
		float newYaw = this.getYaw() + MathHelper.clamp(yawDiff, -AUTO_TURN_RATE, AUTO_TURN_RATE);
		float newPitch = approach(this.getPitch(), wantedPitch, AUTO_TURN_RATE);
		this.aim(newYaw, newPitch);

		float error = Math.abs(MathHelper.wrapDegrees(wantedYaw - this.getYaw())) + Math.abs(wantedPitch - this.getPitch());
		if (error <= AUTO_FIRE_ANGLE && this.fireCooldown <= 0) {
			this.fire(world, this, this.getYaw(), this.getPitch());
		}
	}

	private static float approach(float value, float target, float maxStep) {
		return value + MathHelper.clamp(target - value, -maxStep, maxStep);
	}

	/** First-order lead: where the target will be when a shell fired now reaches it. */
	private Vec3d leadPoint(Vec3d pivot, Entity target) {
		Vec3d position = target.getBoundingBox().getCenter();
		Vec3d velocity = target.getVelocity();
		Vec3d aim = position;
		for (int i = 0; i < 3; i++) {
			double time = Math.max(0.0, aim.distanceTo(pivot) - BARREL_LENGTH) / SHELL_SPEED;
			aim = position.add(velocity.multiply(time));
		}
		return aim;
	}

	private boolean isValidTarget(Entity entity) {
		if (!(entity instanceof AirTarget craft) || entity.isRemoved() || !entity.isAlive() || entity.getEntityWorld() != this.getEntityWorld()) {
			return false;
		}
		// Parked crafts are not a threat (see AirTarget#isAirThreat): piloted ones, gliding / autonomous
		// Shaheds, missiles and flying planes are.
		if (!craft.isAirTargetIntact() || !craft.isAirThreat()) {
			return false;
		}
		Vec3d pivot = this.getBarrelPivot();
		Vec3d center = entity.getBoundingBox().getCenter();
		return pivot.squaredDistanceTo(center) <= AUTO_RANGE * AUTO_RANGE && this.hasLineOfSight(pivot, center);
	}

	private boolean hasLineOfSight(Vec3d from, Vec3d to) {
		Vec3d direction = to.subtract(from).normalize();
		Vec3d start = from.add(direction.multiply(BARREL_LENGTH + 0.3));
		HitResult hit = this.getEntityWorld().raycast(new RaycastContext(start, to, RaycastContext.ShapeType.COLLIDER,
			RaycastContext.FluidHandling.NONE, this));
		return hit.getType() == HitResult.Type.MISS;
	}

	@Nullable
	private Entity findTarget(ServerWorld world) {
		Box box = this.getBoundingBox().expand(AUTO_RANGE);
		List<Entity> candidates = world.getOtherEntities(this, box, this::isValidTarget);
		Vec3d pivot = this.getBarrelPivot();
		// Shahed-type (Shahed, Autonomous Shahed, Palianytsia) first, then planes, then drones; nearest within a class.
		return candidates.stream()
			.min(Comparator.<Entity>comparingInt(craft -> ((AirTarget) craft).getAirTargetPriority())
				.thenComparingDouble(craft -> craft.squaredDistanceTo(pivot)))
			.orElse(null);
	}

	// ------------------------------------------------------------------ firing

	/** Server: the rider asked to fire (rate-limited here). */
	public void fireManual(PlayerEntity rider, float yaw, float pitch) {
		if (this.getFirstPassenger() != rider || !(this.getEntityWorld() instanceof ServerWorld world)) {
			return;
		}
		if (Float.isFinite(yaw) && Float.isFinite(pitch)) {
			this.aim(yaw, pitch);
		}
		if (this.fireCooldown <= 0) {
			this.fire(world, rider, this.getYaw(), this.getPitch());
		}
	}

	private void fire(ServerWorld world, Entity owner, float yaw, float pitch) {
		this.fireCooldown = FIRE_COOLDOWN;
		this.leftBarrel = !this.leftBarrel;

		Vec3d direction = this.getRotationVector(pitch, yaw);
		// barrels are 2 px left / right of the centre line
		Vec3d side = new Vec3d(-direction.z, 0.0, direction.x);
		if (side.lengthSquared() < 1.0E-6) {
			side = new Vec3d(1.0, 0.0, 0.0);
		}
		side = side.normalize().multiply(this.leftBarrel ? 0.125 : -0.125);
		Vec3d muzzle = this.getBarrelPivot().add(direction.multiply(BARREL_LENGTH + 0.2)).add(side);

		PvoShellEntity shell = new PvoShellEntity(ModEntities.PVO_SHELL, world);
		shell.setOwner(owner);
		shell.setPosition(muzzle.x, muzzle.y - 0.125, muzzle.z);
		shell.setVelocity(direction.x, direction.y, direction.z, (float) SHELL_SPEED, SPREAD);
		world.spawnEntity(shell);

		world.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 0.6F, 1.9F);
		world.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.ITEM_CROSSBOW_SHOOT, SoundCategory.BLOCKS, 1.0F, 0.6F);
		world.spawnParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 6,
			direction.x * 0.1, direction.y * 0.1, direction.z * 0.1, 0.02);
		world.spawnParticles(ParticleTypes.POOF, muzzle.x, muzzle.y, muzzle.z, 1, 0.0, 0.0, 0.0, 0.0);
		this.emitGameEvent(GameEvent.PROJECTILE_SHOOT, owner);
	}

	// ------------------------------------------------------------------ riding

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return this.getPassengerList().isEmpty() && passenger instanceof PlayerEntity;
	}

	@Override
	public ActionResult interact(PlayerEntity player, Hand hand) {
		if (this.hasPassengers()) {
			return ActionResult.PASS;
		}
		if (player.isSneaking()) {
			if (!this.getEntityWorld().isClient()) {
				boolean auto = !this.isAutoMode();
				this.setAutoMode(auto);
				player.sendMessage(Text.translatable(auto ? "message.dronesinminecraft.pvo_auto_on" : "message.dronesinminecraft.pvo_auto_off")
					.formatted(auto ? Formatting.GREEN : Formatting.YELLOW), true);
				this.playSound(SoundEvents.BLOCK_LEVER_CLICK, 0.8F, auto ? 1.2F : 0.8F);
			}
			return ActionResult.SUCCESS;
		}
		if (!this.getEntityWorld().isClient()) {
			if (player.startRiding(this)) {
				player.sendMessage(Text.translatable("message.dronesinminecraft.pvo_mounted",
					Text.keybind("key.dronesinminecraft.exit_drone")), true);
			}
		}
		return ActionResult.SUCCESS;
	}

	@Override
	public Vec3d updatePassengerForDismount(net.minecraft.entity.LivingEntity passenger) {
		// step out behind the turret if there is room, otherwise on top
		Vec3d back = this.getRotationVector(0.0F, this.getYaw()).multiply(-1.3);
		Vec3d candidate = new Vec3d(this.getX() + back.x, this.getY(), this.getZ() + back.z);
		if (this.getEntityWorld().isSpaceEmpty(passenger, passenger.getDimensions(passenger.getPose()).getBoxAt(candidate))) {
			return candidate;
		}
		return super.updatePassengerForDismount(passenger);
	}

	// ------------------------------------------------------------------ damage

	@Override
	public boolean canHit() {
		return !this.isRemoved();
	}

	@Override
	public boolean isCollidable(@Nullable Entity entity) {
		return true;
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
		if (source.getAttacker() instanceof PlayerEntity player && source.isDirect()) {
			if (this.hasPassengers()) {
				return false;
			}
			this.breakApart(world, !player.getAbilities().creativeMode);
			return true;
		}
		this.health -= amount;
		if (this.health <= 0.0F) {
			this.breakApart(world, true);
		}
		return true;
	}

	private void breakApart(ServerWorld world, boolean drop) {
		if (drop) {
			ItemStack stack = new ItemStack(ModItems.PVO);
			if (this.hasCustomName()) {
				stack.set(DataComponentTypes.CUSTOM_NAME, this.getCustomName());
			}
			this.dropStack(world, stack);
		}
		world.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENTITY_ITEM_BREAK.value(), SoundCategory.BLOCKS, 0.8F, 0.8F);
		world.spawnParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.6, this.getZ(), 8, 0.4, 0.3, 0.4, 0.02);
		this.emitGameEvent(GameEvent.ENTITY_DIE);
		this.discard();
	}

	@Override
	public ItemStack getPickBlockStack() {
		return new ItemStack(ModItems.PVO);
	}

	@Override
	public PositionInterpolator getInterpolator() {
		return this.interpolator;
	}

	@Override
	public boolean shouldRender(double distance) {
		return distance < 128.0 * 128.0;
	}

	/** Spawns a turret standing at {@code pos} (bottom centre) if there is room. */
	@Nullable
	public static PvoEntity spawn(ServerWorld world, Vec3d pos, float yaw) {
		PvoEntity turret = ModEntities.PVO.create(world, SpawnReason.SPAWN_ITEM_USE);
		if (turret == null) {
			return null;
		}
		turret.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw, 0.0F);
		if (!world.isSpaceEmpty(turret, turret.getBoundingBox())) {
			return null;
		}
		world.spawnEntity(turret);
		world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.BLOCK_ANVIL_PLACE, SoundCategory.BLOCKS, 0.5F, 1.4F);
		return turret;
	}

	@Override
	public void remove(RemovalReason reason) {
		if (!this.getEntityWorld().isClient() && reason.shouldDestroy()) {
			// destroyed / picked up / killed; an unloaded turret stays known (see PvoRegistry)
			PvoRegistry.remove(this.getEntityWorld(), this.getUuid());
		}
		super.remove(reason);
	}

	// ------------------------------------------------------------------ persistence

	@Override
	protected void readCustomData(ReadView view) {
		this.dataTracker.set(AUTO, view.getBoolean("AutoMode", false));
		this.health = view.getFloat("Health", MAX_HEALTH);
	}

	@Override
	protected void writeCustomData(WriteView view) {
		view.putBoolean("AutoMode", this.isAutoMode());
		view.putFloat("Health", this.health);
	}
}
