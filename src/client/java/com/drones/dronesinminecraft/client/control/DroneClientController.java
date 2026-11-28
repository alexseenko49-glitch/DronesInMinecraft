package com.drones.dronesinminecraft.client.control;

import com.drones.dronesinminecraft.DronesInMinecraft;
import com.drones.dronesinminecraft.entity.DroneEntity;
import com.drones.dronesinminecraft.network.ControlStatePayload;
import com.drones.dronesinminecraft.network.DroneInputPayload;
import com.drones.dronesinminecraft.network.StopControlPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Client side of drone piloting: camera switching, key binding and sending input to the server.
 */
public final class DroneClientController {
	public static final KeyBinding.Category CATEGORY = KeyBinding.Category.create(Identifier.of(DronesInMinecraft.MOD_ID, "drones"));
	public static KeyBinding exitKey;

	/** How long to wait for the drone entity to arrive on the client after the server started control. */
	private static final int SPAWN_WAIT_TICKS = 60;

	private static int controlledId = -1;
	@Nullable
	private static DroneEntity drone;
	private static int waitTicks;
	private static boolean detonateRequested;

	private DroneClientController() {
	}

	public static void init() {
		exitKey = KeyBindingHelper.registerKeyBinding(
			new KeyBinding("key.dronesinminecraft.exit_drone", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY));

		ClientPlayNetworking.registerGlobalReceiver(ControlStatePayload.ID, (payload, context) -> {
			if (payload.active()) {
				start(payload.entityId());
			} else {
				stopLocal();
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(DroneClientController::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
	}

	/** True while the local player is piloting a drone (also while waiting for the drone entity). */
	public static boolean isControlling() {
		return controlledId != -1;
	}

	@Nullable
	public static DroneEntity getDrone() {
		return drone;
	}

	/** Called from the attack-key mixin: left click while flying detonates the drone. */
	public static void requestDetonate() {
		detonateRequested = true;
	}

	private static void start(int entityId) {
		if (drone != null) {
			drone.clientLocalControl = false;
		}
		controlledId = entityId;
		drone = null;
		waitTicks = 0;
		detonateRequested = false;
	}

	/** Leaves the drone camera on this client (the server is told separately when needed). */
	public static void stopLocal() {
		MinecraftClient client = MinecraftClient.getInstance();
		if (drone != null) {
			drone.clientLocalControl = false;
		}
		if (client.player != null && client.getCameraEntity() != client.player) {
			client.setCameraEntity(client.player);
		}
		reset();
	}

	private static void reset() {
		controlledId = -1;
		drone = null;
		waitTicks = 0;
		detonateRequested = false;
	}

	private static void tick(MinecraftClient client) {
		if (!isControlling()) {
			// swallow presses made while not flying
			while (exitKey.wasPressed()) {
			}
			return;
		}
		if (client.player == null || client.world == null) {
			reset();
			return;
		}

		if (drone == null) {
			Entity entity = client.world.getEntityById(controlledId);
			if (entity instanceof DroneEntity found) {
				drone = found;
				drone.clientLocalControl = true;
				client.setCameraEntity(drone);
			} else if (++waitTicks > SPAWN_WAIT_TICKS) {
				ClientPlayNetworking.send(StopControlPayload.INSTANCE);
				stopLocal();
				return;
			} else {
				return;
			}
		}

		if (drone.isRemoved()) {
			// destroyed or unloaded; the server sends its own stop message, this just restores the camera at once
			ClientPlayNetworking.send(StopControlPayload.INSTANCE);
			stopLocal();
			return;
		}

		if (exitKey.wasPressed()) {
			while (exitKey.wasPressed()) {
			}
			ClientPlayNetworking.send(StopControlPayload.INSTANCE);
			stopLocal();
			return;
		}

		if (client.getCameraEntity() != drone) {
			client.setCameraEntity(drone);
		}

		float forward = 0.0F;
		float strafe = 0.0F;
		boolean up = false;
		boolean down = false;
		boolean boost = false;
		if (client.currentScreen == null) {
			GameOptions options = client.options;
			forward = axis(options.forwardKey.isPressed(), options.backKey.isPressed());
			strafe = axis(options.leftKey.isPressed(), options.rightKey.isPressed());
			up = options.jumpKey.isPressed();
			down = options.sneakKey.isPressed();
			boost = options.sprintKey.isPressed();
		}

		ClientPlayNetworking.send(new DroneInputPayload(forward, strafe, up, down, boost, detonateRequested,
			drone.getYaw(), drone.getPitch()));
		detonateRequested = false;
	}

	private static float axis(boolean positive, boolean negative) {
		return positive == negative ? 0.0F : (positive ? 1.0F : -1.0F);
	}
}
