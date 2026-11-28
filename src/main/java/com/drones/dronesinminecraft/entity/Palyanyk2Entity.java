package com.drones.dronesinminecraft.entity;

import com.drones.dronesinminecraft.registry.ModEntities;
import com.drones.dronesinminecraft.registry.ModItems;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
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
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Light bomber "Palyanyk-2": a player-piloted propeller plane (~3 blocks wingspan, ~7 blocks long).
 *
 * <h2>Controls (pilot sitting in the cockpit)</h2>
 * <ul>
 *   <li>W / S: throttle up / down (speed 0..{@link #MAX_SPEED} b/t). Needs {@link #LIFTOFF_SPEED} to fly;
 *       below that it taxis on the ground / sinks in the air.</li>
 *   <li>Mouse: the plane turns towards where the pilot looks (heavy look on the client, rate-limited
 *       here: {@link #YAW_RATE} / {@link #PITCH_RATE} degrees per tick).</li>
 *   <li>Attack: drop a {@code palyanyk_bomb} (consumes one from the inventory unless creative,
 *       {@link #BOMB_COOLDOWN} ticks cooldown).</li>
 *   <li>Exit key (V) or sneak: get out.</li>
 * </ul>
 *
 * <p>Movement is server-authoritative (the plane has no controlling passenger, so vanilla never lets the client
 * move it): the server reads the pilot's normal movement input and look direction, which vanilla already sends
 * every tick, and all clients interpolate the result. The pilot's local renderer uses the pilot's own look as the
 * plane attitude, so steering feels immediate.
 *
 * <p>It does not explode. Crashes (hitting a wall, a hard landing) stop it, bounce it back and cost health;
 * flak shells do {@link #FLAK_DAMAGE}. At 0 health it breaks, the pilot is thrown out and the item drops.
 */
public class Palyanyk2Entity extends Entity implements AirTarget {
	private static final TrackedData<Float> THROTTLE = DataTracker.registerData(Palyanyk2Entity.class, TrackedDataHandlerRegistry.FLOAT);

	public static final float MAX_HEALTH = 60.0F;
	public static final double MAX_SPEED = 1.4;
	public static final double LIFTOFF_SPEED = 0.5;
	public static final float YAW_RATE = 4.0F;
	public static final float PITCH_RATE = 3.0F;
	public static final float MIN_PITCH = -35.0F;
	public static final float MAX_PITCH = 40.0F;
	public static final int BOMB_COOLDOWN = 10;
	public static final float FLAK_DAMAGE = 8.0F;
	private static final float THROTTLE_STEP = 0.02F;
	private static final double GRAVITY = 0.12;
	/** Cockpit position: 1.5 blocks in front of the centre. */
	private static final double COCKPIT_FORWARD = 1.5;
	private static final double COCKPIT_HEIGHT = 0.3;
	private static final double NOSE_DISTANCE = 3.3;

	private final PositionInterpolator interpolator = new PositionInterpolator(this, 3);

	private float health = MAX_HEALTH;
	private double speed;
	private int bombCooldown;
	private int crashCooldown;

	public Palyanyk2Entity(EntityType<? extends Palyanyk2Entity> type, World world) {
		super(type, world);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(THROTTLE, 0.0F);
	}

	public float getThrottle() {
		return this.dataTracker.get(THROTTLE);
	}

	private void setThrottle(float throttle) {
		this.dataTracker.set(THROTTLE, MathHelper.clamp(throttle, 0.0F, 1.0F));
	}

	public float getHealth() {
		return this.health;
	}

	@Nullable
	public PlayerEntity getPilot() {
		return this.getFirstPassenger() instanceof PlayerEntity player ? player : null;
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
		if (this.bombCooldown > 0) {
			this.bombCooldown--;
		}
		if (this.crashCooldown > 0) {
			this.crashCooldown--;
		}

		PlayerEntity pilot = this.getPilot();
		float throttle = this.getThrottle();
		float targetYaw = this.getYaw();
		float targetPitch;
		if (pilot != null) {
			PlayerInput input = pilot instanceof ServerPlayerEntity serverPlayer ? serverPlayer.getPlayerInput() : PlayerInput.DEFAULT;
			if (input.forward() && !input.backward()) {
				throttle += THROTTLE_STEP;
			} else if (input.backward() && !input.forward()) {
				throttle -= THROTTLE_STEP;
			}
			targetYaw = pilot.getYaw();
			targetPitch = MathHelper.clamp(pilot.getPitch(), MIN_PITCH, MAX_PITCH);
			pilot.fallDistance = 0.0;
		} else {
			throttle -= 0.01F;
			targetPitch = this.isOnGround() ? 0.0F : 8.0F; // unmanned: glides down
		}
		this.setThrottle(throttle);
		throttle = this.getThrottle();

		boolean grounded = this.isOnGround();
		float yawRate = grounded ? YAW_RATE * 0.6F : YAW_RATE;
		float yawDiff = MathHelper.wrapDegrees(targetYaw - this.getYaw());
		this.setYaw(MathHelper.wrapDegrees(this.getYaw() + MathHelper.clamp(yawDiff, -yawRate, yawRate)));
		if (grounded) {
			// on the wheels: level, the nose only comes up once fast enough to lift off
			targetPitch = this.speed >= LIFTOFF_SPEED ? Math.min(targetPitch, 0.0F) : 0.0F;
		}
		this.setPitch(this.getPitch() + MathHelper.clamp(targetPitch - this.getPitch(), -PITCH_RATE, PITCH_RATE));

		// speed: engine thrust towards the throttle setting, climbing costs speed and diving gains it
		Vec3d direction = this.getRotationVector(this.getPitch(), this.getYaw());
		double thrustTarget = throttle * MAX_SPEED;
		this.speed += MathHelper.clamp(thrustTarget - this.speed, -0.012, 0.02);
		if (!grounded) {
			this.speed -= direction.y * 0.025;
		} else if (throttle < 0.05F) {
			this.speed *= 0.95; // brakes
		}
		this.speed = MathHelper.clamp(this.speed, 0.0, MAX_SPEED * 1.3);

		double lift = MathHelper.clamp(this.speed / LIFTOFF_SPEED, 0.0, 1.0);
		Vec3d desired = direction.multiply(this.speed);
		Vec3d velocity = this.getVelocity().lerp(desired, 0.25).add(0.0, -GRAVITY * (1.0 - lift), 0.0);
		if (velocity.lengthSquared() < 1.0E-6) {
			velocity = Vec3d.ZERO;
		}

		Vec3d before = velocity;
		this.setVelocity(velocity);
		this.move(MovementType.SELF, velocity);
		if (this.isRemoved()) {
			return;
		}
		this.checkCrash(world, before, direction);
		if (this.isRemoved()) {
			return;
		}

		if (throttle > 0.05F && this.age % 3 == 0) {
			Vec3d nose = this.getEntityPos().add(direction.multiply(NOSE_DISTANCE)).add(0.0, 0.6, 0.0);
			world.spawnParticles(ParticleTypes.SMOKE, nose.x, nose.y, nose.z, 1, 0.1, 0.1, 0.1, 0.0);
		}
		if (throttle > 0.05F && this.age % 20 == 0) {
			world.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENTITY_MINECART_RIDING, SoundCategory.NEUTRAL,
				1.5F, 0.6F + throttle * 0.6F);
		}
		if (this.health < MAX_HEALTH * 0.3F && this.age % 4 == 0) {
			world.spawnParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.8, this.getZ(), 1, 0.3, 0.2, 0.3, 0.01);
		}
		if (pilot instanceof ServerPlayerEntity serverPilot && this.age % 5 == 0) {
			int bombs = serverPilot.getAbilities().creativeMode ? -1 : countBombs(serverPilot);
			serverPilot.sendMessage(Text.translatable("message.dronesinminecraft.plane_hud",
				Math.round(this.speed * 20.0), Math.round(throttle * 100.0F), (int) Math.ceil(this.health),
				bombs < 0 ? "∞" : String.valueOf(bombs)).formatted(Formatting.GRAY), true);
		}
	}

	/** Damage from wall hits, hard landings and nose-first impacts. */
	private void checkCrash(ServerWorld world, Vec3d velocity, Vec3d direction) {
		double horizontal = velocity.horizontalLength();
		float damage = 0.0F;
		boolean stop = false;

		if (this.horizontalCollision && horizontal > 0.25) {
			damage += (float) (horizontal * 20.0);
			stop = true;
		}
		if (this.verticalCollision && velocity.y < -0.35) {
			damage += (float) ((-velocity.y - 0.35) * 40.0);
			if (this.getPitch() > 20.0F && this.speed > 0.6) {
				damage += (float) (this.speed * 15.0); // nose first into the ground
				stop = true;
			}
		}
		if (!stop && this.speed > 0.3) {
			// the hitbox is square and shorter than the plane: check the nose separately
			Vec3d nose = this.getEntityPos().add(direction.multiply(NOSE_DISTANCE)).add(0.0, 0.5, 0.0);
			BlockPos pos = BlockPos.ofFloored(nose);
			if (!world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()) {
				damage += (float) (this.speed * 20.0);
				stop = true;
			}
		}
		if (this.verticalCollision && this.isOnGround() && this.getPitch() > 0.0F) {
			this.setPitch(0.0F);
		}

		if (stop) {
			this.speed = 0.0;
			this.setVelocity(new Vec3d(-velocity.x * 0.2, Math.max(0.0, velocity.y), -velocity.z * 0.2));
		}
		if (damage > 1.0F && this.crashCooldown <= 0) {
			this.crashCooldown = 10;
			world.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENTITY_IRON_GOLEM_DAMAGE, SoundCategory.NEUTRAL, 1.5F, 0.6F);
			world.spawnParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 0.5, this.getZ(), 15, 1.0, 0.4, 1.0, 0.2);
			this.applyDamage(world, damage);
		}
	}

	// ------------------------------------------------------------------ bombs

	/** Server: the pilot pressed attack. */
	public void dropBomb(ServerPlayerEntity pilot) {
		if (this.getPilot() != pilot || this.bombCooldown > 0 || this.isOnGround() || !(this.getEntityWorld() instanceof ServerWorld world)) {
			return;
		}
		boolean creative = pilot.getAbilities().creativeMode;
		if (!creative) {
			ItemStack stack = findBomb(pilot);
			if (stack == null) {
				pilot.sendMessage(Text.translatable("message.dronesinminecraft.no_bombs").formatted(Formatting.RED), true);
				this.bombCooldown = BOMB_COOLDOWN;
				return;
			}
			stack.decrement(1);
		}
		this.bombCooldown = BOMB_COOLDOWN;
		PalyanykBombEntity bomb = new PalyanykBombEntity(ModEntities.PALYANYK_BOMB, world);
		bomb.setOwner(pilot);
		bomb.setPosition(this.getX(), this.getY() - 0.45, this.getZ());
		bomb.setVelocity(this.getVelocity().multiply(0.95).add(0.0, -0.1, 0.0));
		bomb.alignWithVelocity();
		world.spawnEntity(bomb);
		world.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BLOCK_DISPENSER_LAUNCH, SoundCategory.NEUTRAL, 1.0F, 0.6F);
	}

	@Nullable
	private static ItemStack findBomb(PlayerEntity player) {
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.size(); i++) {
			ItemStack stack = inventory.getStack(i);
			if (stack.isOf(ModItems.PALYANYK_BOMB)) {
				return stack;
			}
		}
		return null;
	}

	private static int countBombs(PlayerEntity player) {
		var inventory = player.getInventory();
		int count = 0;
		for (int i = 0; i < inventory.size(); i++) {
			ItemStack stack = inventory.getStack(i);
			if (stack.isOf(ModItems.PALYANYK_BOMB)) {
				count += stack.getCount();
			}
		}
		return count;
	}

	// ------------------------------------------------------------------ riding

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return this.getPassengerList().isEmpty() && passenger instanceof PlayerEntity;
	}

	@Override
	protected Vec3d getPassengerAttachmentPos(Entity passenger, EntityDimensions dimensions, float scaleFactor) {
		Vec3d forward = this.getRotationVector(MathHelper.clamp(this.getPitch(), -30.0F, 30.0F), this.getYaw());
		return forward.multiply(COCKPIT_FORWARD).add(0.0, COCKPIT_HEIGHT, 0.0);
	}

	@Override
	public Vec3d updatePassengerForDismount(LivingEntity passenger) {
		// step out to the left of the cockpit if there is room
		Vec3d forward = this.getRotationVector(0.0F, this.getYaw());
		Vec3d left = new Vec3d(forward.z, 0.0, -forward.x);
		for (double side : new double[]{2.2, -2.2}) {
			Vec3d candidate = this.getEntityPos().add(forward.multiply(COCKPIT_FORWARD)).add(left.multiply(side));
			if (this.getEntityWorld().isSpaceEmpty(passenger, passenger.getDimensions(passenger.getPose()).getBoxAt(candidate))) {
				return candidate;
			}
		}
		return super.updatePassengerForDismount(passenger);
	}

	@Override
	public ActionResult interact(PlayerEntity player, Hand hand) {
		if (player.isSneaking() || this.hasPassengers()) {
			return ActionResult.PASS;
		}
		if (!this.getEntityWorld().isClient() && player.startRiding(this)) {
			player.sendMessage(Text.translatable("message.dronesinminecraft.plane_mounted",
				Text.keybind("key.dronesinminecraft.exit_drone")), true);
		}
		return ActionResult.SUCCESS;
	}

	// ------------------------------------------------------------------ air defence / damage

	@Override
	public boolean isAirThreat() {
		return !this.isOnGround() && (this.hasPassengers() || this.getVelocity().lengthSquared() > 0.09);
	}

	@Override
	public boolean isAirTargetIntact() {
		return this.isAlive() && !this.isRemoved();
	}

	@Override
	public int getAirTargetPriority() {
		return PRIORITY_PLANE;
	}

	@Override
	public void onFlakHit(ServerWorld world, PvoShellEntity shell) {
		world.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENTITY_IRON_GOLEM_HURT, SoundCategory.NEUTRAL, 1.0F, 1.2F);
		this.applyDamage(world, FLAK_DAMAGE);
	}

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
		Entity attacker = source.getAttacker();
		if (attacker != null && this.hasPassenger(attacker)) {
			return false; // the pilot cannot hurt their own plane
		}
		if (attacker instanceof PlayerEntity player && source.isDirect() && !this.hasPassengers()) {
			// punching a parked plane picks it up
			this.breakApart(world, !player.getAbilities().creativeMode);
			return true;
		}
		this.applyDamage(world, amount);
		return true;
	}

	private void applyDamage(ServerWorld world, float amount) {
		this.health -= amount;
		if (this.health <= 0.0F) {
			world.spawnParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY() + 0.5, this.getZ(), 3, 1.0, 0.5, 1.0, 0.0);
			world.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.NEUTRAL, 1.0F, 1.2F);
			this.breakApart(world, true);
		}
	}

	private void breakApart(ServerWorld world, boolean drop) {
		this.removeAllPassengers();
		if (drop) {
			ItemStack stack = new ItemStack(ModItems.PALYANYK_2);
			if (this.hasCustomName()) {
				stack.set(DataComponentTypes.CUSTOM_NAME, this.getCustomName());
			}
			this.dropStack(world, stack);
		}
		world.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENTITY_ITEM_BREAK.value(), SoundCategory.NEUTRAL, 1.0F, 0.7F);
		world.spawnParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.6, this.getZ(), 12, 1.0, 0.4, 1.0, 0.02);
		this.emitGameEvent(GameEvent.ENTITY_DIE);
		this.discard();
	}

	@Override
	public ItemStack getPickBlockStack() {
		return new ItemStack(ModItems.PALYANYK_2);
	}

	@Override
	public PositionInterpolator getInterpolator() {
		return this.interpolator;
	}

	@Override
	public boolean shouldRender(double distance) {
		return distance < 192.0 * 192.0;
	}

	/** Spawns a parked plane at {@code pos} (bottom centre) if there is room. */
	@Nullable
	public static Palyanyk2Entity spawn(ServerWorld world, Vec3d pos, float yaw) {
		Palyanyk2Entity plane = ModEntities.PALYANYK_2.create(world, SpawnReason.SPAWN_ITEM_USE);
		if (plane == null) {
			return null;
		}
		plane.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw, 0.0F);
		if (!world.isSpaceEmpty(plane, plane.getBoundingBox())) {
			return null;
		}
		world.spawnEntity(plane);
		world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.BLOCK_ANVIL_PLACE, SoundCategory.BLOCKS, 0.5F, 1.2F);
		return plane;
	}

	// ------------------------------------------------------------------ persistence

	@Override
	protected void readCustomData(ReadView view) {
		this.health = view.getFloat("Health", MAX_HEALTH);
		this.setThrottle(view.getFloat("Throttle", 0.0F));
		this.speed = view.getDouble("Speed", 0.0);
	}

	@Override
	protected void writeCustomData(WriteView view) {
		view.putFloat("Health", this.health);
		view.putFloat("Throttle", this.getThrottle());
		view.putDouble("Speed", this.speed);
	}
}
