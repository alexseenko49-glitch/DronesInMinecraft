package com.drones.dronesinminecraft.item;

import com.drones.dronesinminecraft.entity.DroneEntity;
import com.drones.dronesinminecraft.registry.ModEntities;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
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

/** Right-click a block to put a drone on it. */
public class DroneItem extends Item {
	public DroneItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult useOnBlock(ItemUsageContext context) {
		World world = context.getWorld();
		BlockPos pos = context.getBlockPos();
		PlayerEntity player = context.getPlayer();

		// On the top face use the exact hit point (works for slabs, carpets...), otherwise the block in front of the face.
		Vec3d spawnPos = context.getSide() == Direction.UP
			? new Vec3d(pos.getX() + 0.5, context.getHitPos().y, pos.getZ() + 0.5)
			: Vec3d.ofBottomCenter(pos.offset(context.getSide()));

		if (world instanceof ServerWorld serverWorld) {
			float yaw = player != null ? player.getYaw() : 0.0F;
			DroneEntity drone = spawnDrone(serverWorld, spawnPos, yaw);
			if (drone == null) {
				return ActionResult.FAIL;
			}
			serverWorld.emitGameEvent(player, GameEvent.ENTITY_PLACE, spawnPos);
		}

		context.getStack().decrementUnlessCreative(1, player);
		return ActionResult.SUCCESS;
	}

	/** Spawns a drone at {@code pos} (bottom centre) if there is room. */
	@Nullable
	public static DroneEntity spawnDrone(ServerWorld world, Vec3d pos, float yaw) {
		DroneEntity drone = ModEntities.DRONE.create(world, net.minecraft.entity.SpawnReason.SPAWN_ITEM_USE);
		if (drone == null) {
			return null;
		}
		drone.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw, 0.0F);
		if (!world.isSpaceEmpty(drone, drone.getBoundingBox())) {
			return null;
		}
		world.spawnEntity(drone);
		world.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ENTITY_ITEM_FRAME_PLACE, SoundCategory.PLAYERS, 0.8F, 1.4F);
		return drone;
	}

	/** Convenience for tooltips/other code. */
	public static boolean isDrone(ItemStack stack) {
		return stack.getItem() instanceof DroneItem;
	}
}
