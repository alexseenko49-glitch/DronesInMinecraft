package com.drones.dronesinminecraft.blast;

import com.drones.dronesinminecraft.registry.ModChunkTickets;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.vehicle.VehicleEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Huge custom explosion of the Palianytsia missile (~70 TNT), spread over several server ticks.
 *
 * <ul>
 *   <li>Blocks: everything inside a sphere of {@link #RADIUS} blocks (the last {@link #EDGE_NOISE} blocks of the
 *       radius are noisy) is set to air, one-block shell after shell from the centre
 *       outwards, at most {@link #BLOCKS_PER_TICK} blocks per tick. No drops, block-entity callbacks skipped (containers vanish with their contents), no neighbour
 *       updates inside (only the outer shell notifies neighbours so loose blocks / fluids react).
 *       Unbreakable blocks (hardness &lt; 0: bedrock, barriers, end portal frames, command blocks...) and reinforced
 *       deepslate survive; obsidian / crying obsidian break with a {@link #OBSIDIAN_CHANCE} chance.</li>
 *   <li>Entities: when the job starts every living entity within {@link #DAMAGE_RADIUS} takes up to
 *       {@link #MAX_DAMAGE} damage (linear fall-off) and is pushed away.</li>
 *   <li>Effects: explosion emitters and loud explosion sounds on the growing shell.</li>
 * </ul>
 * The chunks of the blast are kept loaded by a self-expiring {@code REMOTE_CRAFT} ticket while it runs;
 * unloaded chunks are skipped.
 */
public final class MegaBlastManager {
	public static final int RADIUS = 22;
	public static final double EDGE_NOISE = 4.0;
	/** At most this many blocks are removed per server tick (the shells are queued and worked off). */
	public static final int BLOCKS_PER_TICK = 3000;
	public static final double DAMAGE_RADIUS = 30.0;
	public static final float MAX_DAMAGE = 60.0F;
	public static final float OBSIDIAN_CHANCE = 0.5F;
	private static final int INNER_FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS
		| Block.SKIP_BLOCK_ENTITY_REPLACED_CALLBACK | Block.SKIP_BLOCK_ADDED_CALLBACK;
	private static final int EDGE_FLAGS = Block.NOTIFY_ALL | Block.SKIP_DROPS | Block.SKIP_BLOCK_ENTITY_REPLACED_CALLBACK;

	private static final List<Job> JOBS = new ArrayList<>();

	private MegaBlastManager() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(MegaBlastManager::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> JOBS.clear());
	}

	/** Server: starts a blast centred on {@code center}. */
	public static void start(ServerWorld world, Vec3d center, @Nullable Entity source) {
		Job job = new Job(world, center, world.random.nextLong());
		JOBS.add(job);
		damageEntities(world, center, source);
		world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 24.0F, 0.5F);
		world.playSound(null, center.x, center.y, center.z, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.WEATHER, 24.0F, 0.6F);
		world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z, 6, 3.0, 3.0, 3.0, 0.0);
		job.keepLoaded();
	}

	public static boolean isRunning() {
		return !JOBS.isEmpty();
	}

	private static void tick(MinecraftServer server) {
		if (JOBS.isEmpty()) {
			return;
		}
		JOBS.removeIf(job -> job.world.getServer() != server || job.step());
	}

	private static void damageEntities(ServerWorld world, Vec3d center, @Nullable Entity source) {
		DamageSource damage = world.getDamageSources().explosion(source, source);
		Box box = new Box(center, center).expand(DAMAGE_RADIUS);
		for (Entity entity : world.getOtherEntities(source, box, e -> e.isAlive() && !e.isSpectator())) {
			double distance = entity.getEntityPos().distanceTo(center);
			if (distance > DAMAGE_RADIUS) {
				continue;
			}
			double falloff = 1.0 - distance / DAMAGE_RADIUS;
			if (entity instanceof LivingEntity) {
				entity.damage(world, damage, (float) (MAX_DAMAGE * falloff));
			} else if (!(entity instanceof VehicleEntity)) {
				continue; // items, XP orbs, projectiles...: left to the vanilla centre explosion
			}
			Vec3d push = entity.getEntityPos().subtract(center);
			if (push.lengthSquared() > 1.0E-4) {
				entity.addVelocity(push.normalize().multiply(2.5 * falloff).add(0.0, 0.6 * falloff, 0.0));
				entity.knockedBack = true;
			}
		}
	}

	private static final class Job {
		final ServerWorld world;
		final Vec3d center;
		final BlockPos origin;
		final long seed;
		/** Next shell (distance band) to clear: blocks with layer - 1 < distance <= layer. */
		int layer;

		Job(ServerWorld world, Vec3d center, long seed) {
			this.world = world;
			this.center = center;
			this.origin = BlockPos.ofFloored(center);
			this.seed = seed;
		}

		void keepLoaded() {
			ChunkPos chunk = new ChunkPos(this.origin);
			this.world.getChunkManager().addTicket(ModChunkTickets.REMOTE_CRAFT, chunk, ModChunkTickets.CRAFT_TICKET_RADIUS);
		}

		/** Queued blocks of the current shell: packed positions, edge flag in {@link #edge}. */
		final it.unimi.dsi.fastutil.longs.LongArrayList pending = new it.unimi.dsi.fastutil.longs.LongArrayList();
		final it.unimi.dsi.fastutil.booleans.BooleanArrayList edge = new it.unimi.dsi.fastutil.booleans.BooleanArrayList();
		int cursor;

		/** Removes up to {@link #BLOCKS_PER_TICK} blocks, shell by shell. Returns true when finished. */
		boolean step() {
			this.keepLoaded();
			int budget = BLOCKS_PER_TICK;
			BlockPos.Mutable pos = new BlockPos.Mutable();
			while (budget > 0) {
				if (this.cursor >= this.pending.size()) {
					if (this.layer > RADIUS) {
						return true;
					}
					this.queueShell(this.layer);
					this.effects(Random.create(this.seed + this.layer), this.layer);
					this.layer++;
					continue;
				}
				pos.set(BlockPos.fromLong(this.pending.getLong(this.cursor)));
				boolean isEdge = this.edge.getBoolean(this.cursor);
				this.cursor++;
				if (this.destroy(pos, this.world.random, isEdge)) {
					budget--;
				}
			}
			return false;
		}

		/** Queues every block with layer - 1 &lt; distance &lt;= layer (noisy near the edge, loaded chunks only). */
		private void queueShell(int layer) {
			this.pending.clear();
			this.edge.clear();
			this.cursor = 0;
			double inner = layer - 1.0;
			double outer = layer;
			int bottom = this.world.getBottomY();
			int top = this.world.getTopYInclusive();
			for (int dx = -layer; dx <= layer; dx++) {
				for (int dz = -layer; dz <= layer; dz++) {
					int x = this.origin.getX() + dx;
					int z = this.origin.getZ() + dz;
					double horizontalSq = dx * dx + dz * dz;
					if (horizontalSq > outer * outer || !this.world.isChunkLoaded(x >> 4, z >> 4)) {
						continue;
					}
					for (int dy = -layer; dy <= layer; dy++) {
						int y = this.origin.getY() + dy;
						if (y < bottom || y > top) {
							continue;
						}
						double distance = Math.sqrt(horizontalSq + dy * dy);
						if (distance <= inner || distance > outer) {
							continue;
						}
						if (distance > RADIUS - EDGE_NOISE && edgeNoise(x, y, z, this.seed) * EDGE_NOISE < distance - (RADIUS - EDGE_NOISE)) {
							continue;
						}
						this.pending.add(BlockPos.asLong(x, y, z));
						this.edge.add(distance > RADIUS - EDGE_NOISE - 1.0);
					}
				}
			}
		}

		/** Returns true if a block was actually removed (counts against the budget). */
		private boolean destroy(BlockPos.Mutable pos, Random random, boolean edge) {
			BlockState state = this.world.getBlockState(pos);
			if (state.isAir()) {
				return false;
			}
			if (state.getHardness(this.world, pos) < 0.0F || state.isOf(Blocks.REINFORCED_DEEPSLATE)) {
				return false;
			}
			if ((state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.CRYING_OBSIDIAN)) && random.nextFloat() >= OBSIDIAN_CHANCE) {
				return false;
			}
			return this.world.setBlockState(pos, Blocks.AIR.getDefaultState(), edge ? EDGE_FLAGS : INNER_FLAGS);
		}

		private void effects(Random random, int radius) {
			int count = 2 + radius / 6;
			for (int i = 0; i < count; i++) {
				Vec3d dir = new Vec3d(random.nextGaussian(), random.nextGaussian() * 0.6, random.nextGaussian());
				if (dir.lengthSquared() < 1.0E-4) {
					continue;
				}
				Vec3d p = this.center.add(dir.normalize().multiply(radius * (0.6 + random.nextDouble() * 0.4)));
				this.world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
				this.world.spawnParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y, p.z, 12, 2.0, 2.0, 2.0, 0.05);
				if (i == 0) {
					this.world.playSound(null, p.x, p.y, p.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 12.0F,
						0.5F + random.nextFloat() * 0.3F);
				}
			}
		}

		/** Deterministic 0..1 value per block. */
		private static double edgeNoise(int x, int y, int z, long seed) {
			long h = MathHelper.hashCode(x, y, z) ^ seed;
			h = h * 0x9E3779B97F4A7C15L;
			return ((h >>> 11) & 0xFFFFFF) / (double) 0xFFFFFF;
		}
	}
}
