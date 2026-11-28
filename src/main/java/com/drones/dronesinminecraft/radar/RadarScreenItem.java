package com.drones.dronesinminecraft.radar;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;

/** Right-click the top of a block to put up a radar screen facing you. */
public class RadarScreenItem extends Item {
	public RadarScreenItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult useOnBlock(ItemUsageContext context) {
		if (context.getSide() != Direction.UP) {
			return ActionResult.FAIL;
		}
		World world = context.getWorld();
		BlockPos pos = context.getBlockPos();
		PlayerEntity player = context.getPlayer();
		Vec3d spawnPos = new Vec3d(pos.getX() + 0.5, context.getHitPos().y, pos.getZ() + 0.5);

		if (world instanceof ServerWorld serverWorld) {
			// the screen (model front) looks along the entity yaw: turn it back towards the player
			float yaw = MathHelper.wrapDegrees((player != null ? player.getYaw() : 0.0F) + 180.0F);
			if (RadarScreenEntity.spawn(serverWorld, spawnPos, yaw) == null) {
				return ActionResult.FAIL;
			}
			serverWorld.emitGameEvent(player, GameEvent.ENTITY_PLACE, spawnPos);
		}
		context.getStack().decrementUnlessCreative(1, player);
		return ActionResult.SUCCESS;
	}
}
