package com.drones.dronesinminecraft.control;

import com.drones.dronesinminecraft.entity.DroneEntity;
import com.drones.dronesinminecraft.network.ControlStatePayload;
import com.drones.dronesinminecraft.network.DroneInputPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side bookkeeping of "which player controls which drone".
 * The drone itself stores the controller UUID (and syncs a "controlled" flag to clients);
 * this class owns the player -> drone map, validates the link every tick and talks to the client.
 */
public final class DroneControlManager {
	/** Hard upper limit of the control range in blocks. */
	public static final int MAX_RANGE = 256;

	private static final Map<UUID, DroneEntity> CONTROLLED = new HashMap<>();

	private DroneControlManager() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(DroneControlManager::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			DroneEntity drone = CONTROLLED.remove(handler.getPlayer().getUuid());
			if (drone != null) {
				drone.clearController();
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> CONTROLLED.clear());
	}

	/**
	 * The drone must stay inside chunks that are loaded, ticking and sent to the controlling client,
	 * so the range is limited by the server view/simulation distance as well as by {@link #MAX_RANGE}.
	 */
	public static double getMaxRange(MinecraftServer server) {
		PlayerManager playerManager = server.getPlayerManager();
		int chunks = Math.min(playerManager.getViewDistance(), playerManager.getSimulationDistance()) - 1;
		return Math.max(32, Math.min(MAX_RANGE, chunks * 16));
	}

	@Nullable
	public static DroneEntity getControlledDrone(UUID playerUuid) {
		return CONTROLLED.get(playerUuid);
	}

	public static boolean isControlling(ServerPlayerEntity player) {
		return CONTROLLED.containsKey(player.getUuid());
	}

	/** Starts controlling {@code drone}. Returns false if someone else is already flying it. */
	public static boolean startControl(ServerPlayerEntity player, DroneEntity drone) {
		UUID current = drone.getControllerUuid();
		if (current != null && !current.equals(player.getUuid())) {
			player.sendMessage(Text.translatable("message.dronesinminecraft.drone_busy"), true);
			return false;
		}

		DroneEntity previous = CONTROLLED.get(player.getUuid());
		if (previous != null && previous != drone) {
			previous.clearController();
		}

		drone.setController(player);
		CONTROLLED.put(player.getUuid(), drone);
		ServerPlayNetworking.send(player, new ControlStatePayload(drone.getId(), true));
		player.sendMessage(Text.translatable("message.dronesinminecraft.control_start",
			Text.keybind("key.dronesinminecraft.exit_drone")), true);
		return true;
	}

	/** Stops whatever drone the player controls and tells their client to return the camera. */
	public static void stopControl(ServerPlayerEntity player, @Nullable Text reason, boolean silent) {
		DroneEntity drone = CONTROLLED.remove(player.getUuid());
		if (drone != null) {
			drone.clearController();
		}
		if (!silent) {
			ServerPlayNetworking.send(player, new ControlStatePayload(drone != null ? drone.getId() : -1, false));
			if (reason != null) {
				player.sendMessage(reason, true);
			}
		}
	}

	/** Called by the drone when it is removed/destroyed or loses its controller. */
	public static void release(DroneEntity drone, @Nullable Text reason) {
		UUID controller = drone.getControllerUuid();
		if (controller == null) {
			return;
		}
		drone.clearController();
		if (CONTROLLED.get(controller) == drone) {
			CONTROLLED.remove(controller);
			if (drone.getEntityWorld() instanceof ServerWorld world) {
				ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(controller);
				if (player != null) {
					ServerPlayNetworking.send(player, new ControlStatePayload(drone.getId(), false));
					if (reason != null) {
						player.sendMessage(reason, true);
					}
				}
			}
		}
	}

	public static void handleInput(ServerPlayerEntity player, DroneInputPayload payload) {
		DroneEntity drone = CONTROLLED.get(player.getUuid());
		if (drone != null && !drone.isRemoved() && player.getUuid().equals(drone.getControllerUuid())) {
			drone.applyInput(payload);
		}
	}

	/** Validates every control link once per server tick. */
	private static void tick(MinecraftServer server) {
		if (CONTROLLED.isEmpty()) {
			return;
		}
		double range = getMaxRange(server);
		for (Map.Entry<UUID, DroneEntity> entry : List.copyOf(CONTROLLED.entrySet())) {
			DroneEntity drone = entry.getValue();
			ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
			if (player == null) {
				CONTROLLED.remove(entry.getKey());
				drone.clearController();
			} else if (drone.isRemoved()) {
				stopControl(player, Text.translatable("message.dronesinminecraft.control_end"), false);
			} else if (!player.isAlive() || player.isSpectator() || player.getEntityWorld() != drone.getEntityWorld()) {
				stopControl(player, Text.translatable("message.dronesinminecraft.control_end"), false);
			} else if (player.squaredDistanceTo(drone) > range * range) {
				stopControl(player, Text.translatable("message.dronesinminecraft.signal_lost"), false);
			}
		}
	}
}
