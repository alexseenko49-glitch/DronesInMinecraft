package com.drones.dronesinminecraft.item;

import com.drones.dronesinminecraft.control.DroneControlManager;
import com.drones.dronesinminecraft.entity.DroneEntity;
import com.drones.dronesinminecraft.registry.ModComponents;
import com.drones.dronesinminecraft.registry.ModItems;
import net.minecraft.component.type.TooltipDisplayComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Drone remote.
 * <ul>
 *   <li>Right-click a drone: link (handled in {@link DroneEntity#interact}).</li>
 *   <li>Right-click in the air: fly the linked drone, or launch a drone item from the inventory.</li>
 * </ul>
 */
public class DroneRemoteItem extends Item {
	public DroneRemoteItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (!(world instanceof ServerWorld serverWorld) || !(user instanceof ServerPlayerEntity player)) {
			return ActionResult.SUCCESS;
		}

		// Using the remote again while flying returns to the player camera.
		if (DroneControlManager.isControlling(player)) {
			DroneControlManager.stopControl(player, Text.translatable("message.dronesinminecraft.control_end"), false);
			return ActionResult.SUCCESS;
		}

		ItemStack remote = user.getStackInHand(hand);
		double range = DroneControlManager.getMaxRange(serverWorld.getServer());

		// 1) The linked drone, if it exists in loaded chunks of this dimension.
		UUID linked = remote.get(ModComponents.LINKED_DRONE);
		if (linked != null) {
			Entity entity = serverWorld.getEntity(linked);
			if (entity instanceof DroneEntity drone && drone.isAlive()) {
				if (player.squaredDistanceTo(drone) > range * range) {
					player.sendMessage(Text.translatable("message.dronesinminecraft.out_of_range", (int) range), true);
					return ActionResult.FAIL;
				}
				return DroneControlManager.startControl(player, drone) ? ActionResult.SUCCESS : ActionResult.FAIL;
			}
		}

		// 2) Launch a drone carried in the inventory.
		int slot = findDroneSlot(player.getInventory());
		if (slot < 0 && !player.getAbilities().creativeMode) {
			player.sendMessage(Text.translatable("message.dronesinminecraft.no_drone"), true);
			return ActionResult.FAIL;
		}

		Vec3d look = Vec3d.fromPolar(0.0F, player.getYaw());
		Vec3d spawnPos = player.getEyePos().add(look.multiply(1.0)).subtract(0.0, 0.4, 0.0);
		DroneEntity drone = DroneItem.spawnDrone(serverWorld, spawnPos, player.getYaw());
		if (drone == null) {
			player.sendMessage(Text.translatable("message.dronesinminecraft.no_room"), true);
			return ActionResult.FAIL;
		}
		if (slot >= 0 && !player.getAbilities().creativeMode) {
			player.getInventory().getStack(slot).decrement(1);
		}
		remote.set(ModComponents.LINKED_DRONE, drone.getUuid());
		DroneControlManager.startControl(player, drone);
		return ActionResult.SUCCESS;
	}

	private static int findDroneSlot(PlayerInventory inventory) {
		for (int i = 0; i < inventory.size(); i++) {
			if (inventory.getStack(i).isOf(ModItems.DRONE)) {
				return i;
			}
		}
		return -1;
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendTooltip(ItemStack stack, TooltipContext context, TooltipDisplayComponent displayComponent,
							  Consumer<Text> textConsumer, TooltipType type) {
		if (stack.contains(ModComponents.LINKED_DRONE)) {
			textConsumer.accept(Text.translatable("tooltip.dronesinminecraft.linked").formatted(Formatting.GREEN));
		} else {
			textConsumer.accept(Text.translatable("tooltip.dronesinminecraft.not_linked").formatted(Formatting.GRAY));
		}
		textConsumer.accept(Text.translatable("tooltip.dronesinminecraft.remote_hint").formatted(Formatting.DARK_GRAY));
	}
}
