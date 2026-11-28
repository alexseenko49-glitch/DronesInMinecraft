package com.drones.dronesinminecraft.item;

import com.drones.dronesinminecraft.entity.ShahedEntity;
import com.drones.dronesinminecraft.registry.ModEntities;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Right-click a block to park a Shahed-type craft on it (facing where the player looks).
 * Used for the Shahed, the Autonomous Shahed (which then takes off by itself) and the Palianytsia.
 */
public class ShahedItem extends Item {
	private final Supplier<EntityType<? extends ShahedEntity>> type;

	public ShahedItem(Settings settings) {
		this(settings, () -> ModEntities.SHAHED);
	}

	public ShahedItem(Settings settings, Supplier<EntityType<? extends ShahedEntity>> type) {
		super(settings);
		this.type = type;
	}

	@Override
	public ActionResult useOnBlock(ItemUsageContext context) {
		World world = context.getWorld();
		BlockPos pos = context.getBlockPos();
		PlayerEntity player = context.getPlayer();
		Vec3d spawnPos = context.getSide() == Direction.UP
			? new Vec3d(pos.getX() + 0.5, context.getHitPos().y, pos.getZ() + 0.5)
			: Vec3d.ofBottomCenter(pos.offset(context.getSide()));

		if (world instanceof ServerWorld serverWorld) {
			float yaw = player != null ? player.getYaw() : 0.0F;
			if (spawn(serverWorld, this.type.get(), spawnPos, yaw) == null) {
				return ActionResult.FAIL;
			}
			serverWorld.emitGameEvent(player, GameEvent.ENTITY_PLACE, spawnPos);
		}
		context.getStack().decrementUnlessCreative(1, player);
		return ActionResult.SUCCESS;
	}

	@Nullable
	public static ShahedEntity spawnShahed(ServerWorld world, Vec3d pos, float yaw) {
		return spawn(world, ModEntities.SHAHED, pos, yaw);
	}

	@Nullable
	public static <T extends ShahedEntity> T spawn(ServerWorld world, EntityType<T> type, Vec3d pos, float yaw) {
		T craft = type.create(world, SpawnReason.SPAWN_ITEM_USE);
		if (craft == null) {
			return null;
		}
		craft.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw, 0.0F);
		if (!world.isSpaceEmpty(craft, craft.getBoundingBox())) {
			return null;
		}
		world.spawnEntity(craft);
		world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ENTITY_ITEM_FRAME_PLACE, SoundCategory.PLAYERS, 1.0F, 0.8F);
		return craft;
	}
}
