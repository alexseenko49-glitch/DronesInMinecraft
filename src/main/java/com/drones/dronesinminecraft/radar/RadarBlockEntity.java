package com.drones.dronesinminecraft.radar;

import com.drones.dronesinminecraft.DronesInMinecraft;
import com.drones.dronesinminecraft.registry.ModRadar;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Scans for flying machines of this mod within {@link #RANGE} blocks (horizontal distance, any height) every
 * {@link #SCAN_INTERVAL} ticks and caches the result for the radar screens linked to it.
 */
public class RadarBlockEntity extends BlockEntity {
	public static final double RANGE = 100.0;
	public static final int SCAN_INTERVAL = 10;
	private static final int MAX_CONTACTS = 96;

	private List<RadarContact> contacts = List.of();
	private long lastScan = Long.MIN_VALUE;

	public RadarBlockEntity(BlockPos pos, BlockState state) {
		super(ModRadar.RADAR_BLOCK_ENTITY, pos, state);
	}

	public static void tick(World world, BlockPos pos, BlockState state, RadarBlockEntity radar) {
		if (world instanceof ServerWorld serverWorld) {
			radar.scanIfStale(serverWorld);
		}
	}

	public List<RadarContact> getContacts() {
		return this.contacts;
	}

	/** Rescans unless the cached result is younger than {@link #SCAN_INTERVAL} ticks. */
	public void scanIfStale(ServerWorld world) {
		long time = world.getTime();
		if (this.lastScan == Long.MIN_VALUE || time - this.lastScan >= SCAN_INTERVAL || time < this.lastScan) {
			this.lastScan = time;
			this.scan(world);
		}
	}

	private void scan(ServerWorld world) {
		double cx = this.pos.getX() + 0.5;
		double cy = this.pos.getY() + 0.5;
		double cz = this.pos.getZ() + 0.5;
		Box box = new Box(cx - RANGE, world.getBottomY(), cz - RANGE, cx + RANGE, world.getTopYInclusive() + 1, cz + RANGE);
		List<Entity> found = world.getOtherEntities(null, box,
			entity -> !entity.isRemoved() && contactType(entity) != RadarContact.UNKNOWN);
		List<RadarContact> result = new ArrayList<>(found.size());
		for (Entity entity : found) {
			double dx = entity.getX() - cx;
			double dz = entity.getZ() - cz;
			if (dx * dx + dz * dz > RANGE * RANGE) {
				continue;
			}
			result.add(new RadarContact((float) dx, (float) (entity.getY() - cy), (float) dz, contactType(entity)));
		}
		if (result.size() > MAX_CONTACTS) {
			result.sort(Comparator.comparingDouble(c -> c.dx() * c.dx() + c.dz() * c.dz()));
			result = new ArrayList<>(result.subList(0, MAX_CONTACTS));
		}
		this.contacts = List.copyOf(result);
	}

	private static byte contactType(Entity entity) {
		Identifier id = Registries.ENTITY_TYPE.getId(entity.getType());
		return DronesInMinecraft.MOD_ID.equals(id.getNamespace()) ? RadarContact.typeOfPath(id.getPath()) : RadarContact.UNKNOWN;
	}
}
