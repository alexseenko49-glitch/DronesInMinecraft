package com.drones.dronesinminecraft.item;

import com.drones.dronesinminecraft.entity.Palyanyk2Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;

/** Right-click a block to park a Palyanyk-2 plane on it, nose where the player looks. */
public class Palyanyk2Item extends Item {
	public Palyanyk2Item(Settings settings) {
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
			if (Palyanyk2Entity.spawn(serverWorld, spawnPos, yaw) == null) {
				if (player != null) {
					player.sendMessage(Text.translatable("message.dronesinminecraft.no_room"), true);
				}
				return ActionResult.FAIL;
			}
			serverWorld.emitGameEvent(player, GameEvent.ENTITY_PLACE, spawnPos);
		}
		context.getStack().decrementUnlessCreative(1, player);
		return ActionResult.SUCCESS;
	}
}
