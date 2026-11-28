package com.drones.dronesinminecraft.client.control;

import com.drones.dronesinminecraft.DronesInMinecraft;
import com.drones.dronesinminecraft.entity.Palyanyk2Entity;
import com.drones.dronesinminecraft.entity.PvoEntity;
import com.drones.dronesinminecraft.entity.RemoteControlledEntity;
import com.drones.dronesinminecraft.entity.ShahedEntity;
import com.drones.dronesinminecraft.network.ControlStatePayload;
import com.drones.dronesinminecraft.network.DroneInputPayload;
import com.drones.dronesinminecraft.network.PlaneActionPayload;
import com.drones.dronesinminecraft.network.PvoActionPayload;
import com.drones.dronesinminecraft.network.StopControlPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkStatus;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Client side of piloting a drone / Shahed (camera switching, key binding, sending input to the server)
 * and of sitting in an air-defence turret (fire / exit requests, heavy mouse look).
 */
public final class DroneClientController {
	public static final KeyBinding.Category CATEGORY = KeyBinding.Category.create(Identifier.of(DronesInMinecraft.MOD_ID, "drones"));
	public static KeyBinding exitKey;

	/** How long to wait for the drone entity to arrive on the client after the server started control. */
	private static final int SPAWN_WAIT_TICKS = 60;

	/** Shahed: 0.35x mouse sensitivity, at most 3.5 deg yaw / 2.5 deg pitch per tick. */
	public static final HeavyLook SHAHED_LOOK = new HeavyLook(0.35F, 3.5F, 2.5F, 30.0F, 20.0F);
	/** Turret: 0.4x mouse sensitivity, at most 4.5 deg yaw / 3 deg pitch per tick. */
	public static final HeavyLook PVO_LOOK = new HeavyLook(0.4F, 4.5F, 3.0F, 30.0F, 20.0F);
	/** Palyanyk-2 plane: a bit lighter than the Shahed. */
	public static final HeavyLook PLANE_LOOK = new HeavyLook(0.5F, 5.0F, 3.5F, 30.0F, 20.0F);
	/** Keyboard pitch control of the Shahed (Space / Shift), degrees per tick. */
	private static final float SHAHED_KEY_PITCH = 2.0F;

	private static int controlledId = -1;
	@Nullable
	private static RemoteControlledEntity drone;
	private static int waitTicks;
	private static boolean detonateRequested;
	/**
	 * After leaving the craft camera the chunk under the body may not have been re-sent yet. Without
	 * blocks under it the client player would fall through the void, so it stays frozen until its chunk
	 * arrives (at most this many ticks).
	 */
	private static final int SETTLE_MAX_TICKS = 200;
	private static int settleTicks;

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
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			reset();
			settleTicks = 0;
		});
	}

	/** True while the local player is piloting a drone (also while waiting for the drone entity). */
	public static boolean isControlling() {
		return controlledId != -1;
	}

	/** The piloted craft once it has arrived on the client (drone or Shahed). */
	@Nullable
	public static RemoteControlledEntity getDrone() {
		return drone;
	}

	/** True while the local player sits in an air-defence turret (and is not piloting). */
	public static boolean isOnTurret() {
		MinecraftClient client = MinecraftClient.getInstance();
		return !isControlling() && client.player != null && client.player.getVehicle() instanceof PvoEntity;
	}

	/** True while the local player pilots a Palyanyk-2 plane (and is not flying a craft by remote). */
	public static boolean isInPlane() {
		MinecraftClient client = MinecraftClient.getInstance();
		return !isControlling() && client.player != null && client.player.getVehicle() instanceof Palyanyk2Entity;
	}

	/** Called from the attack-key mixin while in the plane. */
	public static void requestBomb() {
		ClientPlayNetworking.send(new PlaneActionPayload(PlaneActionPayload.BOMB));
	}

	/**
	 * Called at the start of every local player tick: true means the body must not move this tick
	 * (it is frozen while piloting, and after piloting until the chunk under it is loaded again).
	 */
	public static boolean shouldFreezeBody(ClientPlayerEntity player) {
		if (isControlling()) {
			return true;
		}
		if (settleTicks <= 0) {
			return false;
		}
		if (MinecraftClient.getInstance().world == null) {
			return false;
		}
		ChunkPos pos = player.getChunkPos();
		boolean loaded = MinecraftClient.getInstance().world.getChunkManager().getChunk(pos.x, pos.z, ChunkStatus.FULL, false) != null;
		if (loaded || player.hasVehicle()) {
			settleTicks = 0;
			return false;
		}
		settleTicks--;
		return true;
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
		SHAHED_LOOK.reset();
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
		boolean wasControlling = isControlling();
		reset();
		if (wasControlling && client.player != null) {
			client.player.setVelocity(Vec3d.ZERO);
			client.player.fallDistance = 0.0;
			settleTicks = SETTLE_MAX_TICKS;
		}
	}

	private static void reset() {
		controlledId = -1;
		drone = null;
		waitTicks = 0;
		detonateRequested = false;
	}

	private static void tick(MinecraftClient client) {
		if (!isControlling() && client.player != null && client.player.getVehicle() instanceof PvoEntity) {
			tickTurret(client);
			return;
		}
		PVO_LOOK.reset();
		if (!isControlling() && client.player != null && client.player.getVehicle() instanceof Palyanyk2Entity) {
			if (exitKey.wasPressed()) {
				while (exitKey.wasPressed()) {
				}
				ClientPlayNetworking.send(new PlaneActionPayload(PlaneActionPayload.EXIT));
			}
			return;
		}
		PLANE_LOOK.reset();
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
			if (entity instanceof RemoteControlledEntity found) {
				drone = found;
				drone.clientLocalControl = true;
				SHAHED_LOOK.reset();
				if (found instanceof ShahedEntity && found.isOnGround()) {
					found.setPitch(-15.0F); // take-off attitude, the server enforces it as well
					found.lastPitch = -15.0F;
				}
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
		if (drone instanceof ShahedEntity) {
			// fixed wing: Space / Shift pitch the nose up / down through the heavy look
			if (up != down) {
				SHAHED_LOOK.addDirect(0.0F, up ? -SHAHED_KEY_PITCH : SHAHED_KEY_PITCH);
			}
		}

		ClientPlayNetworking.send(new DroneInputPayload(forward, strafe, up, down, boost, detonateRequested,
			drone.getYaw(), drone.getPitch()));
		detonateRequested = false;
	}

	private static void tickTurret(MinecraftClient client) {
		if (drone != null || controlledId != -1) {
			reset();
		}
		if (exitKey.wasPressed()) {
			while (exitKey.wasPressed()) {
			}
			ClientPlayNetworking.send(new PvoActionPayload(PvoActionPayload.EXIT, client.player.getYaw(), client.player.getPitch()));
			return;
		}
		if (client.currentScreen == null && client.options.attackKey.isPressed()) {
			ClientPlayNetworking.send(new PvoActionPayload(PvoActionPayload.FIRE, client.player.getYaw(), client.player.getPitch()));
		}
	}

	private static float axis(boolean positive, boolean negative) {
		return positive == negative ? 0.0F : (positive ? 1.0F : -1.0F);
	}
}
