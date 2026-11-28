package com.drones.dronesinminecraft.item;

import com.drones.dronesinminecraft.control.DroneControlManager;
import com.drones.dronesinminecraft.entity.RemoteControlledEntity;
import com.drones.dronesinminecraft.entity.ShahedEntity;
import com.drones.dronesinminecraft.registry.ModComponents;
import com.drones.dronesinminecraft.registry.ModEntities;
import com.drones.dronesinminecraft.registry.ModItems;
import net.minecraft.component.type.TooltipDisplayComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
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
 *   <li>Right-click a drone / Shahed: link (handled in {@link RemoteControlledEntity#interact}).</li>
 *   <li>Right-click in the air: fly the linked craft, or launch one from the inventory
 *       (the craft item in the other hand, else a drone, else a Shahed, else a Palianytsia).</li>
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

		// 1) The linked craft (drone or Shahed), if it exists in loaded chunks of this dimension.
		UUID linked = remote.get(ModComponents.LINKED_DRONE);
		if (linked != null) {
			Entity entity = serverWorld.getEntity(linked);
			if (entity instanceof RemoteControlledEntity craft && craft.isAlive() && craft.canBeRemoteControlled()) {
				double range = craft.getMaxControlRange();
				if (player.squaredDistanceTo(craft) > range * range) {
					player.sendMessage(Text.translatable("message.dronesinminecraft.out_of_range", (int) range), true);
					return ActionResult.FAIL;
				}
				return DroneControlManager.startControl(player, craft) ? ActionResult.SUCCESS : ActionResult.FAIL;
			}
		}

		// 2) Launch a craft carried in the inventory. Priority: the craft item in the other hand
		//    (drone, Shahed or Palianytsia), otherwise the first found of drone > Shahed > Palianytsia.
		//    Creative mode without any: a drone. (Autonomous Shaheds are never launched by the remote.)
		PlayerInventory inventory = player.getInventory();
		boolean creative = player.getAbilities().creativeMode;
		ItemStack other = player.getStackInHand(hand == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND);
		ItemStack source = null;
		Item kind = ModItems.DRONE;
		if (other.isOf(ModItems.DRONE) || other.isOf(ModItems.SHAHED) || other.isOf(ModItems.PALIANYTSIA)) {
			source = other;
			kind = other.getItem();
		} else {
			for (Item candidate : new Item[]{ModItems.DRONE, ModItems.SHAHED, ModItems.PALIANYTSIA}) {
				int slot = findSlot(inventory, candidate);
				if (slot >= 0) {
					source = inventory.getStack(slot);
					kind = candidate;
					break;
				}
			}
		}
		if (source == null && !creative) {
			player.sendMessage(Text.translatable("message.dronesinminecraft.no_drone"), true);
			return ActionResult.FAIL;
		}

		RemoteControlledEntity craft;
		if (kind == ModItems.SHAHED) {
			craft = launchShahed(serverWorld, player, ModEntities.SHAHED);
		} else if (kind == ModItems.PALIANYTSIA) {
			craft = launchShahed(serverWorld, player, ModEntities.PALIANYTSIA);
		} else {
			craft = launchDrone(serverWorld, player);
		}
		if (craft == null) {
			player.sendMessage(Text.translatable("message.dronesinminecraft.no_room"), true);
			return ActionResult.FAIL;
		}
		if (source != null && !creative) {
			source.decrement(1);
		}
		remote.set(ModComponents.LINKED_DRONE, craft.getUuid());
		DroneControlManager.startControl(player, craft);
		return ActionResult.SUCCESS;
	}

	private static RemoteControlledEntity launchDrone(ServerWorld world, ServerPlayerEntity player) {
		Vec3d look = Vec3d.fromPolar(0.0F, player.getYaw());
		Vec3d spawnPos = player.getEyePos().add(look.multiply(1.0)).subtract(0.0, 0.4, 0.0);
		return DroneItem.spawnDrone(world, spawnPos, player.getYaw());
	}

	/** The Shahed is big: try a few spots in front of the player, from far/high to near/low. */
	private static RemoteControlledEntity launchShahed(ServerWorld world, ServerPlayerEntity player, EntityType<? extends ShahedEntity> type) {
		Vec3d look = Vec3d.fromPolar(0.0F, player.getYaw());
		double[][] offsets = {{2.5, 0.0}, {2.5, -0.8}, {2.0, 0.6}, {3.5, -1.2}};
		for (double[] offset : offsets) {
			Vec3d pos = player.getEyePos().add(look.multiply(offset[0])).add(0.0, offset[1] - 0.4, 0.0);
			ShahedEntity shahed = ShahedItem.spawn(world, type, pos, player.getYaw());
			if (shahed != null) {
				return shahed;
			}
		}
		return null;
	}

	private static int findSlot(PlayerInventory inventory, Item item) {
		for (int i = 0; i < inventory.size(); i++) {
			if (inventory.getStack(i).isOf(item)) {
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
