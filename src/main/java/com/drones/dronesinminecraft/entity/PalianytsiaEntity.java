package com.drones.dronesinminecraft.entity;

import com.drones.dronesinminecraft.blast.MegaBlastManager;
import com.drones.dronesinminecraft.registry.ModItems;
import net.minecraft.entity.EntityType;
import net.minecraft.item.Item;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Cruise missile "Palianytsia": flown with the Drone Remote exactly like the {@link ShahedEntity} (it is one,
 * so it shares the link / launch / long-range control / heavy look code), but faster
 * ({@link #CRUISE} b/t, never below {@link #MIN}).
 *
 * <p>Warhead: about 70 TNT. Instead of a vanilla explosion of power 280 (which would lag the server and break
 * blocks hundreds of blocks away) it uses a vanilla explosion of power {@link #CENTER_POWER} that does not break
 * blocks (damage, knockback, sound) plus a {@link MegaBlastManager custom blast}: a noisy sphere of radius
 * {@link MegaBlastManager#RADIUS} destroyed over several ticks without drops. Shot down by air defence only a
 * vanilla explosion of power {@link #SHOT_DOWN_POWER} goes off.
 */
public class PalianytsiaEntity extends ShahedEntity {
	public static final double CRUISE = 2.0;
	public static final double MAX = 2.5;
	public static final double MIN = 1.2;
	public static final float CENTER_POWER = 12.0F;
	public static final float SHOT_DOWN_POWER = 6.0F;

	public PalianytsiaEntity(EntityType<? extends PalianytsiaEntity> type, World world) {
		super(type, world);
	}

	@Override
	public double getCruiseSpeed() {
		return CRUISE;
	}

	@Override
	public double getMaxSpeed() {
		return MAX;
	}

	@Override
	public double getMinSpeed() {
		return MIN;
	}

	@Override
	protected Item getPickupItem() {
		return ModItems.PALIANYTSIA;
	}

	@Override
	protected float getExplosionPower() {
		return CENTER_POWER;
	}

	@Override
	protected float getShotDownExplosionPower() {
		return SHOT_DOWN_POWER;
	}

	@Override
	protected World.ExplosionSourceType getExplosionSourceType(boolean shotDown) {
		// The full warhead: the vanilla part only hurts / pushes, the mega blast removes the blocks.
		return shotDown ? World.ExplosionSourceType.TNT : World.ExplosionSourceType.NONE;
	}

	@Override
	public String getControlStartMessageKey() {
		return "message.dronesinminecraft.control_start_palianytsia";
	}

	@Override
	protected void afterExplosion(ServerWorld world, Vec3d center, boolean shotDown) {
		if (!shotDown) {
			MegaBlastManager.start(world, center, this);
		}
	}
}
