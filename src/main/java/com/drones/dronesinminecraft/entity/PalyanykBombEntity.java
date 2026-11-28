package com.drones.dronesinminecraft.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.PositionInterpolator;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Free-fall bomb dropped by the {@link Palyanyk2Entity}: inherits the plane's velocity, falls with gravity,
 * points its nose along the velocity and explodes on impact (block, entity, water) with power
 * {@link #EXPLOSION_POWER}, breaking blocks.
 */
public class PalyanykBombEntity extends Entity {
	public static final float EXPLOSION_POWER = 4.0F;
	private static final double GRAVITY = 0.05;
	private static final int LIFETIME = 600;
	/** The bomb ignores its own plane / pilot for this long after release. */
	private static final int ARM_TICKS = 8;

	private final PositionInterpolator interpolator = new PositionInterpolator(this, 2);
	@Nullable
	private UUID ownerUuid;

	public PalyanykBombEntity(EntityType<? extends PalyanykBombEntity> type, World world) {
		super(type, world);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
	}

	public void setOwner(@Nullable Entity owner) {
		this.ownerUuid = owner != null ? owner.getUuid() : null;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.getEntityWorld().isClient()) {
			this.interpolator.tick();
			return;
		}
		ServerWorld world = (ServerWorld) this.getEntityWorld();
		Vec3d velocity = this.getVelocity().multiply(0.995).add(0.0, -GRAVITY, 0.0);
		this.setVelocity(velocity);
		this.move(MovementType.SELF, velocity);
		this.alignWithVelocity();
		if (this.isRemoved()) {
			return;
		}
		boolean hit = this.horizontalCollision || this.verticalCollision || this.isOnGround() || this.isTouchingWater() || this.isInLava()
			|| this.age > LIFETIME;
		if (!hit && this.age > ARM_TICKS) {
			hit = !world.getOtherEntities(this, this.getBoundingBox().expand(0.2), this::canHitEntity).isEmpty();
		}
		if (hit) {
			this.detonate(world);
		} else if (this.age % 2 == 0) {
			world.spawnParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.2, this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
		}
	}

	private boolean canHitEntity(Entity entity) {
		if (!entity.isAlive() || entity.isSpectator() || entity instanceof ItemEntity || entity instanceof PalyanykBombEntity) {
			return false;
		}
		if (this.ownerUuid != null && (entity.getUuid().equals(this.ownerUuid)
			|| entity.getPassengerList().stream().anyMatch(p -> p.getUuid().equals(this.ownerUuid)))) {
			return this.age > 40;
		}
		return entity.canHit();
	}

	private void detonate(ServerWorld world) {
		if (this.isRemoved()) {
			return;
		}
		Vec3d pos = this.getEntityPos();
		this.discard();
		world.createExplosion(this, pos.x, pos.y + 0.1, pos.z, EXPLOSION_POWER, World.ExplosionSourceType.TNT);
	}

	/** Nose (model -Z) along the velocity; positive pitch = nose down, like the crafts. */
	public void alignWithVelocity() {
		Vec3d velocity = this.getVelocity();
		if (velocity.lengthSquared() < 1.0E-6) {
			return;
		}
		this.setYaw((float) (MathHelper.atan2(-velocity.x, velocity.z) * MathHelper.DEGREES_PER_RADIAN));
		this.setPitch((float) (-MathHelper.atan2(velocity.y, velocity.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
	}

	@Override
	public boolean canHit() {
		return !this.isRemoved();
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
		this.detonate(world);
		return true;
	}

	@Override
	public PositionInterpolator getInterpolator() {
		return this.interpolator;
	}

	@Override
	public boolean shouldRender(double distance) {
		return distance < 128.0 * 128.0;
	}

	@Override
	protected void readCustomData(ReadView view) {
		this.ownerUuid = view.read("Owner", Uuids.INT_STREAM_CODEC).orElse(null);
	}

	@Override
	protected void writeCustomData(WriteView view) {
		view.putNullable("Owner", Uuids.INT_STREAM_CODEC, this.ownerUuid);
	}
}
