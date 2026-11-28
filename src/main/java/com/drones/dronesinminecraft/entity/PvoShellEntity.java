package com.drones.dronesinminecraft.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Flak shell fired by the {@link PvoEntity}. Flies straight (no gravity) at ~4 blocks/tick, so it has a
 * noticeable travel time and can be dodged. A drone or Shahed passing within {@link #PROXIMITY_FUSE} of its
 * path is shot down (ignoring the take-off protection). Blocks only stop it (small puff, no damage).
 */
public class PvoShellEntity extends ProjectileEntity {
	public static final int LIFETIME = 100;
	/** Proximity fuse radius around the shell path for crafts. */
	public static final double PROXIMITY_FUSE = 0.8;
	/** Damage dealt to other entities hit directly. */
	public static final float DAMAGE = 4.0F;

	public PvoShellEntity(EntityType<? extends PvoShellEntity> type, World world) {
		super(type, world);
		this.setNoGravity(true);
	}

	@Override
	protected void initDataTracker(net.minecraft.entity.data.DataTracker.Builder builder) {
	}

	@Override
	public void tick() {
		super.tick();
		World world = this.getEntityWorld();
		Vec3d position = this.getEntityPos();
		Vec3d velocity = this.getVelocity();

		if (world instanceof ServerWorld serverWorld) {
			if (this.age > LIFETIME) {
				this.puff(serverWorld, position);
				this.discard();
				return;
			}
			HitResult hit = ProjectileUtil.getCollision(this, this::canHit, RaycastContext.ShapeType.COLLIDER);
			Vec3d end = hit.getType() == HitResult.Type.MISS ? position.add(velocity) : hit.getPos();

			Entity craft = this.findCraftNear(serverWorld, position, end);
			if (craft != null) {
				this.setPosition(end);
				((AirTarget) craft).onFlakHit(serverWorld, this);
				this.puff(serverWorld, this.getEntityPos());
				this.discard();
				return;
			}
			if (hit.getType() != HitResult.Type.MISS) {
				this.setPosition(end);
				this.hitOrDeflect(hit);
				if (!this.isRemoved()) {
					this.discard();
				}
				return;
			}
		} else if (this.age % 2 == 0) {
			world.addParticleClient(ParticleTypes.SMOKE, position.x, position.y, position.z, 0.0, 0.0, 0.0);
		}

		this.setPosition(position.add(velocity));
		this.alignWithVelocity(velocity);
	}

	private void alignWithVelocity(Vec3d velocity) {
		if (velocity.lengthSquared() < 1.0E-6) {
			return;
		}
		// projectile convention (like arrows): pitch > 0 = up
		this.setYaw((float) (MathHelper.atan2(velocity.x, velocity.z) * MathHelper.DEGREES_PER_RADIAN));
		this.setPitch((float) (MathHelper.atan2(velocity.y, velocity.horizontalLength()) * MathHelper.DEGREES_PER_RADIAN));
	}

	@Override
	public void setVelocity(double x, double y, double z, float power, float uncertainty) {
		super.setVelocity(x, y, z, power, uncertainty);
		this.alignWithVelocity(this.getVelocity());
		this.lastYaw = this.getYaw();
		this.lastPitch = this.getPitch();
	}

	@Nullable
	private Entity findCraftNear(ServerWorld world, Vec3d start, Vec3d end) {
		Box search = new Box(start, end).expand(PROXIMITY_FUSE + 3.0);
		List<Entity> crafts = world.getOtherEntities(this, search,
			entity -> entity instanceof AirTarget target && target.isAirTargetIntact() && !this.isOwnerOrMount(entity));
		Entity best = null;
		double bestDistance = Double.MAX_VALUE;
		for (Entity craft : crafts) {
			Box box = craft.getBoundingBox().expand(PROXIMITY_FUSE);
			if (box.contains(start)) {
				return craft;
			}
			var hit = box.raycast(start, end);
			if (hit.isPresent()) {
				double distance = start.squaredDistanceTo(hit.get());
				if (distance < bestDistance) {
					bestDistance = distance;
					best = craft;
				}
			}
		}
		return best;
	}

	private boolean isOwnerOrMount(Entity entity) {
		Entity owner = this.getOwner();
		return owner != null && (entity == owner || owner.isConnectedThroughVehicle(entity));
	}

	@Override
	protected boolean canHit(Entity entity) {
		if (entity instanceof PvoEntity || entity instanceof PvoShellEntity) {
			return false;
		}
		Entity owner = this.getOwner();
		if (owner != null && (entity == owner || owner.isConnectedThroughVehicle(entity))) {
			return false;
		}
		return super.canHit(entity);
	}

	@Override
	protected void onEntityHit(EntityHitResult hit) {
		if (!(this.getEntityWorld() instanceof ServerWorld world)) {
			return;
		}
		Entity entity = hit.getEntity();
		if (entity instanceof AirTarget craft) {
			craft.onFlakHit(world, this);
		} else {
			Entity owner = this.getOwner();
			entity.damage(world, this.getDamageSources().thrown(this, owner), DAMAGE);
		}
		this.puff(world, hit.getPos());
	}

	@Override
	protected void onBlockHit(BlockHitResult hit) {
		super.onBlockHit(hit);
		if (this.getEntityWorld() instanceof ServerWorld world) {
			this.puff(world, hit.getPos());
		}
	}

	private void puff(ServerWorld world, Vec3d pos) {
		world.spawnParticles(ParticleTypes.SMOKE, pos.x, pos.y, pos.z, 6, 0.15, 0.15, 0.15, 0.02);
		world.spawnParticles(ParticleTypes.POOF, pos.x, pos.y, pos.z, 2, 0.1, 0.1, 0.1, 0.01);
		world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, SoundCategory.NEUTRAL, 0.6F, 1.4F);
	}

	@Override
	public boolean shouldRender(double distance) {
		return distance < 128.0 * 128.0;
	}
}
