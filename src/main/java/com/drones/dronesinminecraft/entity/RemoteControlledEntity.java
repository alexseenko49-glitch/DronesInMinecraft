package com.drones.dronesinminecraft.entity;

import com.drones.dronesinminecraft.control.DroneControlManager;
import com.drones.dronesinminecraft.network.DroneInputPayload;
import com.drones.dronesinminecraft.registry.ModChunkTickets;
import com.drones.dronesinminecraft.registry.ModComponents;
import com.drones.dronesinminecraft.registry.ModItems;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.PositionInterpolator;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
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
 * Shared base of every craft that can be flown with the Drone Remote (the quadcopter {@link DroneEntity}
 * and the fixed-wing {@link ShahedEntity}).
 *
 * <p>Handles the pilot link, the input coming from the pilot's client, the take-off explosion protection,
 * linking/pick-up interaction, being shot down and the explosion itself. Subclasses only implement the
 * flight model ({@link #serverTick}) and their numbers.
 *
 * <p>Movement is server-authoritative: the controlling client sends its input every tick
 * ({@link DroneInputPayload}) and the server moves the craft; all clients (the pilot included) receive the
 * position through the normal entity tracker and interpolate it. Only the rotation is predicted on the
 * pilot's client so mouse look feels instant.
 */
public abstract class RemoteControlledEntity extends Entity implements AirTarget {
	private static final TrackedData<Boolean> CONTROLLED = DataTracker.registerData(RemoteControlledEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

	/** Explosion protection after spawning / taking off: 3 seconds. */
	public static final int GRACE_TICKS = 60;
	/** Input older than this many ticks is treated as "no keys pressed" (lag / stalled client). */
	protected static final int INPUT_TIMEOUT = 10;
	/** Crafts are small but must be visible from far away (to be shot at): render up to 160 blocks. */
	private static final double RENDER_DISTANCE_SQ = 160.0 * 160.0;

	private final PositionInterpolator interpolator = new PositionInterpolator(this, 2);

	// --- server state ---
	protected int graceTicks = GRACE_TICKS;
	@Nullable
	protected UUID controllerUuid;
	protected float inputForward;
	protected float inputStrafe;
	protected boolean inputUp;
	protected boolean inputDown;
	protected boolean inputBoost;
	protected int ticksSinceInput;
	private boolean exploded;
	/** While > 0 the craft keeps its own chunks loaded and ticking (uncontrolled flight far from players). */
	protected int selfLoadTicks;

	/**
	 * Client only: true on the client of the player who is flying this craft.
	 * Rotation then comes from the local mouse instead of the (lagging) server.
	 */
	public boolean clientLocalControl;

	protected RemoteControlledEntity(EntityType<? extends RemoteControlledEntity> type, World world) {
		super(type, world);
		this.setNoGravity(true); // gravity is handled manually by the flight models
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(CONTROLLED, false);
	}

	// ------------------------------------------------------------------ per-type numbers

	/** Maximum distance (blocks) between the pilot and the craft before the signal is lost. */
	public abstract double getMaxControlRange();

	/** The item this craft turns back into when picked up. */
	protected abstract Item getPickupItem();

	protected abstract float getExplosionPower();

	/** Explosion power when destroyed by air defence. */
	protected float getShotDownExplosionPower() {
		return this.getExplosionPower();
	}

	/** Source type of the vanilla explosion (TNT = breaks blocks). */
	protected World.ExplosionSourceType getExplosionSourceType(boolean shotDown) {
		return World.ExplosionSourceType.TNT;
	}

	/** Whether the Drone Remote may link to / fly this craft (false for autonomous munitions). */
	public boolean canBeRemoteControlled() {
		return true;
	}

	/** Translation key of the action-bar message shown when control starts (gets the exit key as %s). */
	public abstract String getControlStartMessageKey();

	/** Server: the flight model. Called every tick after the common bookkeeping. */
	protected abstract void serverTick(ServerWorld world, boolean controlled);

	/** Server: called once when a pilot takes over. */
	protected void onControlStart() {
	}

	/** Server: called once when the pilot leaves (exit, signal lost, disconnect...) while the craft survives. */
	protected void onControlEnd() {
	}

	/** Server: called right after the explosion at {@code center}. */
	protected void afterExplosion(ServerWorld world, Vec3d center, boolean shotDown) {
	}

	/** Client: called every tick after the interpolation. */
	protected void clientTick() {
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
		this.onControlStart();
	}

	/** Server: forget the pilot (does not notify anyone, see {@link DroneControlManager#release}). */
	public void clearController() {
		boolean had = this.controllerUuid != null;
		this.controllerUuid = null;
		this.dataTracker.set(CONTROLLED, false);
		this.resetInput();
		if (had && !this.exploded && !this.isRemoved()) {
			this.onControlEnd();
		}
	}

	protected void resetInput() {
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
		this.setPitch(sanitize(input.pitch(), this.getMinPitch(), this.getMaxPitch()));
		if (input.detonate() && this.getEntityWorld() instanceof ServerWorld world) {
			this.explode(world);
		}
	}

	/** Pitch limits of the camera / flight direction (negative = up). */
	public float getMinPitch() {
		return -90.0F;
	}

	public float getMaxPitch() {
		return 90.0F;
	}

	/**
	 * Client: rotates the locally predicted look direction by the given degrees (mouse look),
	 * keeping the interpolation start in step so the camera does not stutter.
	 */
	public void rotateLocally(float deltaYaw, float deltaPitch) {
		float oldPitch = this.getPitch();
		float newPitch = MathHelper.clamp(oldPitch + deltaPitch, this.getMinPitch(), this.getMaxPitch());
		float appliedPitch = newPitch - oldPitch;
		this.setPitch(newPitch);
		this.setYaw(this.getYaw() + deltaYaw);
		this.lastPitch = MathHelper.clamp(this.lastPitch + appliedPitch, this.getMinPitch(), this.getMaxPitch());
		this.lastYaw += deltaYaw;
	}

	protected static float sanitize(float value, float min, float max) {
		return Float.isFinite(value) ? MathHelper.clamp(value, min, max) : 0.0F;
	}

	// ------------------------------------------------------------------ tick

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
			this.clientTick();
			return;
		}

		ServerWorld serverWorld = (ServerWorld) world;
		if (this.graceTicks > 0) {
			this.graceTicks--;
		}

		// Safety net: a controller the manager does not know about is stale.
		if (this.controllerUuid != null && DroneControlManager.getControlledCraft(this.controllerUuid) != this) {
			this.clearController();
		}
		boolean controlled = this.controllerUuid != null;
		if (controlled && ++this.ticksSinceInput > INPUT_TIMEOUT) {
			this.resetInput();
		}

		this.serverTick(serverWorld, controlled);

		if (!this.isRemoved() && !controlled && this.selfLoadTicks > 0) {
			// Keep flying (and crashing) even when no player is around, like an ender pearl does.
			this.selfLoadTicks--;
			serverWorld.getChunkManager().addTicket(ModChunkTickets.REMOTE_CRAFT, this.getChunkPos(), ModChunkTickets.CRAFT_TICKET_RADIUS);
		}
	}

	protected boolean isTouchingOtherEntity(ServerWorld world) {
		List<Entity> entities = world.getOtherEntities(this, this.getBoundingBox().expand(0.05),
			entity -> entity.isAlive() && !entity.isSpectator() && !(entity instanceof ItemEntity)
				&& !(entity instanceof PvoShellEntity)
				&& (entity.canHit() || entity.isPushable() || entity instanceof PlayerEntity));
		return !entities.isEmpty();
	}

	// ------------------------------------------------------------------ explosion

	/** Server: blow up and disappear. The pilot (if any) gets their camera back first. */
	public void explode(ServerWorld world) {
		this.detonate(world, false);
	}

	/**
	 * Server: hit by an air-defence shell. Ignores the take-off protection on purpose.
	 */
	public void shootDown(ServerWorld world) {
		this.detonate(world, true);
	}

	private void detonate(ServerWorld world, boolean shotDown) {
		if (this.exploded || this.isRemoved()) {
			return;
		}
		this.exploded = true;
		DroneControlManager.release(this, Text.translatable(shotDown
			? "message.dronesinminecraft.shot_down" : "message.dronesinminecraft.drone_destroyed"));
		Vec3d center = new Vec3d(this.getX(), this.getBodyY(0.5), this.getZ());
		this.discard();
		world.createExplosion(this, center.x, center.y, center.z,
			shotDown ? this.getShotDownExplosionPower() : this.getExplosionPower(), this.getExplosionSourceType(shotDown));
		this.afterExplosion(world, center, shotDown);
	}

	public boolean hasExploded() {
		return this.exploded;
	}

	// ------------------------------------------------------------------ air defence

	@Override
	public boolean isAirThreat() {
		// Parked or slowly settling crafts are not a threat: only piloted ones, or
		// ones still flying fast without a pilot (a gliding / autonomous Shahed...).
		return this.isControlled() || (!this.isOnGround() && this.getVelocity().lengthSquared() >= 0.25);
	}

	@Override
	public boolean isAirTargetIntact() {
		return this.isAlive() && !this.exploded;
	}

	@Override
	public int getAirTargetPriority() {
		return PRIORITY_DRONE;
	}

	@Override
	public void onFlakHit(ServerWorld world, PvoShellEntity shell) {
		this.shootDown(world);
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

		if (source.getAttacker() instanceof PlayerEntity player && source.isDirect() && !this.isControlled() && this.canBePickedUp()) {
			// Punching an idle craft picks it up.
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

	/** Whether a punch / sneak-click turns the craft back into an item right now. */
	protected boolean canBePickedUp() {
		return true;
	}

	@Override
	public ActionResult interact(PlayerEntity player, Hand hand) {
		ItemStack stack = player.getStackInHand(hand);

		if (stack.isOf(ModItems.DRONE_REMOTE) && this.canBeRemoteControlled()) {
			if (!this.getEntityWorld().isClient()) {
				stack.set(ModComponents.LINKED_DRONE, this.getUuid());
				player.sendMessage(Text.translatable("message.dronesinminecraft.linked", this.getDisplayName()), true);
				this.playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 0.5F, 1.8F);
			}
			return ActionResult.SUCCESS;
		}

		if (player.isSneaking() && stack.isEmpty() && !this.isControlled() && this.canBePickedUp()) {
			if (this.getEntityWorld() instanceof ServerWorld world) {
				this.pickUp(world, player);
			}
			return ActionResult.SUCCESS;
		}

		return ActionResult.PASS;
	}

	protected void pickUp(ServerWorld world, PlayerEntity player) {
		ItemStack item = new ItemStack(this.getPickupItem());
		if (this.hasCustomName()) {
			item.set(DataComponentTypes.CUSTOM_NAME, this.getCustomName());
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
		return new ItemStack(this.getPickupItem());
	}

	@Override
	public PositionInterpolator getInterpolator() {
		return this.interpolator;
	}

	@Override
	public boolean shouldRender(double distance) {
		return distance < RENDER_DISTANCE_SQ;
	}

	// ------------------------------------------------------------------ persistence

	@Override
	protected void readCustomData(ReadView view) {
		// The pilot link is intentionally not saved: after a reload the craft is idle.
	}

	@Override
	protected void writeCustomData(WriteView view) {
	}
}
