package com.drones.dronesinminecraft.radar;

import com.drones.dronesinminecraft.registry.ModRadar;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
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
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A radar display on a stand (2.5 x 2.5 blocks). It is linked to a {@link RadarBlock} with a linker tablet and
 * every {@link RadarBlockEntity#SCAN_INTERVAL} ticks sends the radar's contacts to the players tracking it.
 * The screen faces the entity yaw direction (the item sets it so it looks at the player). Punch it to pick it up.
 */
public class RadarScreenEntity extends Entity {
	private static final float MAX_HEALTH = 20.0F;

	@Nullable
	private BlockPos radarPos;
	@Nullable
	private Identifier radarDimension;
	private float health = MAX_HEALTH;

	public RadarScreenEntity(EntityType<? extends RadarScreenEntity> type, World world) {
		super(type, world);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
	}

	public void setLink(BlockPos pos, Identifier dimension) {
		this.radarPos = pos.toImmutable();
		this.radarDimension = dimension;
	}

	// ------------------------------------------------------------------ tick

	@Override
	public void tick() {
		super.tick();
		if (this.getEntityWorld().isClient()) {
			return;
		}
		ServerWorld world = (ServerWorld) this.getEntityWorld();

		// gravity: the stand rests on the ground
		if (!this.isOnGround()) {
			Vec3d velocity = this.getVelocity();
			this.setVelocity(0.0, Math.max(velocity.y - 0.04, -2.0), 0.0);
			this.move(MovementType.SELF, this.getVelocity());
		} else {
			this.setVelocity(Vec3d.ZERO);
		}

		if ((this.age + this.getId()) % RadarBlockEntity.SCAN_INTERVAL == 0) {
			this.sendContacts(world);
		}
	}

	private void sendContacts(ServerWorld world) {
		List<ServerPlayerEntity> viewers = List.copyOf(PlayerLookup.tracking(this));
		if (viewers.isEmpty()) {
			return;
		}
		RadarBlockEntity radar = this.findRadar(world);
		RadarContactsPayload payload = radar != null
			? new RadarContactsPayload(this.getId(), true, radar.getContacts())
			: new RadarContactsPayload(this.getId(), false, List.of());
		for (ServerPlayerEntity player : viewers) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	@Nullable
	private RadarBlockEntity findRadar(ServerWorld world) {
		if (this.radarPos == null || this.radarDimension == null) {
			return null;
		}
		ServerWorld radarWorld = world.getServer().getWorld(RegistryKey.of(RegistryKeys.WORLD, this.radarDimension));
		if (radarWorld == null || !radarWorld.isChunkLoaded(this.radarPos)) {
			return null;
		}
		BlockEntity blockEntity = radarWorld.getBlockEntity(this.radarPos);
		if (blockEntity instanceof RadarBlockEntity radar) {
			radar.scanIfStale(radarWorld);
			return radar;
		}
		return null;
	}

	// ------------------------------------------------------------------ interaction

	@Override
	public ActionResult interact(PlayerEntity player, Hand hand) {
		ItemStack stack = player.getStackInHand(hand);
		if (!stack.isOf(ModRadar.LINKER_TABLET)) {
			return ActionResult.PASS;
		}
		if (this.getEntityWorld().isClient()) {
			return ActionResult.SUCCESS;
		}
		RadarLink link = stack.get(ModRadar.RADAR_LINK);
		Identifier dimension = this.getEntityWorld().getRegistryKey().getValue();
		if (link != null && link.dimension().equals(dimension)) {
			this.setLink(link.pos(), link.dimension());
			player.sendMessage(Text.translatable("message.dronesinminecraft.screen_connected").formatted(Formatting.GREEN), true);
			this.playSound(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 0.8F, 1.4F);
		} else {
			player.sendMessage(Text.translatable("message.dronesinminecraft.tap_radar_first").formatted(Formatting.YELLOW), true);
		}
		return ActionResult.SUCCESS;
	}

	@Override
	public boolean canHit() {
		return !this.isRemoved();
	}

	@Override
	public boolean isCollidable(@Nullable Entity entity) {
		return false;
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
			ItemStack stack = new ItemStack(ModRadar.RADAR_SCREEN_ITEM);
			if (this.hasCustomName()) {
				stack.set(DataComponentTypes.CUSTOM_NAME, this.getCustomName());
			}
			this.dropStack(world, stack);
		}
		world.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENTITY_ITEM_BREAK.value(), SoundCategory.BLOCKS, 0.8F, 0.8F);
		this.emitGameEvent(GameEvent.ENTITY_DIE);
		this.discard();
	}

	@Override
	public ItemStack getPickBlockStack() {
		return new ItemStack(ModRadar.RADAR_SCREEN_ITEM);
	}

	@Override
	public boolean shouldRender(double distance) {
		return distance < 128.0 * 128.0;
	}

	/** Spawns a screen standing at {@code pos} (bottom centre), looking along {@code yaw}, if there is room. */
	@Nullable
	public static RadarScreenEntity spawn(ServerWorld world, Vec3d pos, float yaw) {
		RadarScreenEntity screen = ModRadar.RADAR_SCREEN.create(world, SpawnReason.SPAWN_ITEM_USE);
		if (screen == null) {
			return null;
		}
		screen.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw, 0.0F);
		// The hitbox is wide: only require room for the stand itself.
		if (!world.isSpaceEmpty(screen, net.minecraft.util.math.Box.of(pos.add(0.0, 0.6, 0.0), 0.8, 1.0, 0.8))) {
			return null;
		}
		world.spawnEntity(screen);
		world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.BLOCK_ANVIL_PLACE, SoundCategory.BLOCKS, 0.5F, 1.6F);
		return screen;
	}

	// ------------------------------------------------------------------ persistence

	@Override
	protected void readCustomData(ReadView view) {
		this.health = view.getFloat("Health", MAX_HEALTH);
		this.radarPos = view.read("RadarPos", BlockPos.CODEC).orElse(null);
		this.radarDimension = view.getOptionalString("RadarDim").map(Identifier::tryParse).orElse(null);
		if (this.radarPos == null || this.radarDimension == null) {
			this.radarPos = null;
			this.radarDimension = null;
		}
	}

	@Override
	protected void writeCustomData(WriteView view) {
		view.putFloat("Health", this.health);
		if (this.radarPos != null && this.radarDimension != null) {
			view.put("RadarPos", BlockPos.CODEC, this.radarPos);
			view.putString("RadarDim", this.radarDimension.toString());
		}
	}
}
