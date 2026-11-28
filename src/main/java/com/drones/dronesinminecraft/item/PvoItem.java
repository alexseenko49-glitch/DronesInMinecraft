package com.drones.dronesinminecraft.item;

import com.drones.dronesinminecraft.entity.PvoEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;

/** Right-click a block to set up an air-defence turret on it. */
public class PvoItem extends Item {
	public PvoItem(Settings settings) {
		super(settings);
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
			if (PvoEntity.spawn(serverWorld, spawnPos, yaw) == null) {
				return ActionResult.FAIL;
			}
			serverWorld.emitGameEvent(player, GameEvent.ENTITY_PLACE, spawnPos);
		}
		context.getStack().decrementUnlessCreative(1, player);
		return ActionResult.SUCCESS;
	}
}
