package com.drones.dronesinminecraft.control;

import com.drones.dronesinminecraft.entity.RemoteControlledEntity;
import com.drones.dronesinminecraft.network.ControlStatePayload;
import com.drones.dronesinminecraft.network.DroneInputPayload;
import com.drones.dronesinminecraft.registry.ModChunkTickets;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side bookkeeping of "which player controls which craft" (drone or Shahed).
 * The craft itself stores the controller UUID (and syncs a "controlled" flag to clients);
 * this class owns the player -> craft map, validates the link every tick, talks to the client
 * and keeps the world around the craft loaded.
 *
 * <h2>Long range (independent of the render distance)</h2>
 * While a player pilots a craft:
 * <ol>
 *   <li>Every tick two self-expiring chunk tickets are refreshed at the craft's chunk:
 *       {@link ModChunkTickets#REMOTE_CRAFT} (loading + simulation, radius 4: the craft and the chunks
 *       around it tick) and {@link ModChunkTickets#REMOTE_VIEW} (loading only, radius = view distance + 2,
 *       so every chunk the pilot's client should see is loaded and post-processed).</li>
 *   <li>Mixins move the pilot's <em>chunk-watch centre</em> ({@code ServerChunkLoadingManager.sendWatchPackets},
 *       which also sends {@code ChunkRenderDistanceCenterS2CPacket}) and the reference point of entity tracking
 *       ({@code EntityTracker.updateTrackedStatus}) from the player's body to the craft, see
 *       {@link #getWatchTarget}. The body stays where it is (its own player tickets still keep it loaded).</li>
 *   <li>Whenever the craft enters another chunk section (and every 20 ticks) the trackers are re-evaluated
 *       for the pilot, and sounds played near the craft are forwarded to the pilot.</li>
 * </ol>
 * When control ends the map entry disappears, so the very next tick the watch centre is the body again and
 * vanilla re-sends the chunks around it; the tickets expire by themselves.
 */
public final class DroneControlManager {
	private static final Map<UUID, Link> CONTROLLED = new HashMap<>();
	/**
	 * Pilots that just stopped controlling: their client may not have the chunks around their body yet,
	 * so for a few seconds the body is kept pinned to where it was (otherwise it could fall into the void).
	 */
	private static final Map<UUID, Settle> SETTLING = new HashMap<>();
	private static final int SETTLE_TICKS = 100;

	private static final class Link {
		final RemoteControlledEntity craft;
		/** Where the pilot's body stood when control started; it is pinned there while flying. */
		final Vec3d anchor;
		long lastSection = Long.MIN_VALUE;

		Link(RemoteControlledEntity craft, Vec3d anchor) {
			this.craft = craft;
			this.anchor = anchor;
		}
	}

	private static final class Settle {
		final Vec3d anchor;
		int ticksLeft = SETTLE_TICKS;

		Settle(Vec3d anchor) {
			this.anchor = anchor;
		}
	}

	private DroneControlManager() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(DroneControlManager::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			Link link = CONTROLLED.remove(handler.getPlayer().getUuid());
			if (link != null) {
				link.craft.clearController();
				// saved on disconnect: make sure the body is stored where it stood, not wherever it drifted
				handler.getPlayer().setPosition(link.anchor);
				handler.getPlayer().fallDistance = 0.0;
			}
			SETTLING.remove(handler.getPlayer().getUuid());
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			CONTROLLED.clear();
			SETTLING.clear();
		});
	}

	@Nullable
	public static RemoteControlledEntity getControlledCraft(UUID playerUuid) {
		Link link = CONTROLLED.get(playerUuid);
		return link != null ? link.craft : null;
	}

	public static boolean isControlling(ServerPlayerEntity player) {
		return CONTROLLED.containsKey(player.getUuid());
	}

	/**
	 * The entity whose position replaces the player's for chunk watching and entity tracking:
	 * the controlled craft if it is alive in the player's world, otherwise null (vanilla behaviour).
	 */
	@Nullable
	public static Entity getWatchTarget(ServerPlayerEntity player) {
		if (CONTROLLED.isEmpty()) {
			return null;
		}
		Link link = CONTROLLED.get(player.getUuid());
		if (link == null || link.craft.isRemoved() || link.craft.getEntityWorld() != player.getEntityWorld()) {
			return null;
		}
		return link.craft;
	}

	/** Starts controlling {@code craft}. Returns false if someone else is already flying it. */
	public static boolean startControl(ServerPlayerEntity player, RemoteControlledEntity craft) {
		UUID current = craft.getControllerUuid();
		if (current != null && !current.equals(player.getUuid())) {
			player.sendMessage(Text.translatable("message.dronesinminecraft.drone_busy"), true);
			return false;
		}
		if (player.hasVehicle()) {
			player.stopRiding();
		}

		Link previous = CONTROLLED.get(player.getUuid());
		if (previous != null && previous.craft != craft) {
			previous.craft.clearController();
		}

		// keep the original anchor when switching crafts mid-flight
		Vec3d anchor = previous != null ? previous.anchor : player.getEntityPos();
		SETTLING.remove(player.getUuid());
		craft.setController(player);
		player.setVelocity(Vec3d.ZERO);
		player.fallDistance = 0.0;
		CONTROLLED.put(player.getUuid(), new Link(craft, anchor));
		refreshTickets(player, craft);
		ServerPlayNetworking.send(player, new ControlStatePayload(craft.getId(), true));
		player.sendMessage(Text.translatable(craft.getControlStartMessageKey(),
			Text.keybind("key.dronesinminecraft.exit_drone")), true);
		return true;
	}

	/** Stops whatever craft the player controls and tells their client to return the camera. */
	public static void stopControl(ServerPlayerEntity player, @Nullable Text reason, boolean silent) {
		Link link = CONTROLLED.remove(player.getUuid());
		if (link != null) {
			link.craft.clearController();
			endFlight(player, link.anchor);
		}
		if (!silent) {
			ServerPlayNetworking.send(player, new ControlStatePayload(link != null ? link.craft.getId() : -1, false));
			if (reason != null) {
				player.sendMessage(reason, true);
			}
		}
	}

	/** Called by the craft when it is removed/destroyed or loses its controller. */
	public static void release(RemoteControlledEntity craft, @Nullable Text reason) {
		UUID controller = craft.getControllerUuid();
		if (controller == null) {
			return;
		}
		craft.clearController();
		Link link = CONTROLLED.get(controller);
		if (link != null && link.craft == craft) {
			CONTROLLED.remove(controller);
			if (craft.getEntityWorld() instanceof ServerWorld world) {
				ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(controller);
				if (player != null) {
					endFlight(player, link.anchor);
					ServerPlayNetworking.send(player, new ControlStatePayload(craft.getId(), false));
					if (reason != null) {
						player.sendMessage(reason, true);
					}
				}
			}
		}
	}

	public static void handleInput(ServerPlayerEntity player, DroneInputPayload payload) {
		Link link = CONTROLLED.get(player.getUuid());
		if (link != null && !link.craft.isRemoved() && player.getUuid().equals(link.craft.getControllerUuid())) {
			link.craft.applyInput(payload);
		}
	}

	/** Validates every control link once per server tick and keeps the craft's surroundings loaded. */
	private static void tick(MinecraftServer server) {
		tickSettling(server);
		if (CONTROLLED.isEmpty()) {
			return;
		}
		for (Map.Entry<UUID, Link> entry : List.copyOf(CONTROLLED.entrySet())) {
			Link link = entry.getValue();
			RemoteControlledEntity craft = link.craft;
			ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
			if (player == null) {
				CONTROLLED.remove(entry.getKey());
				craft.clearController();
			} else if (craft.isRemoved()) {
				stopControl(player, Text.translatable("message.dronesinminecraft.control_end"), false);
			} else if (!player.isAlive() || player.isSpectator() || player.getEntityWorld() != craft.getEntityWorld()) {
				stopControl(player, Text.translatable("message.dronesinminecraft.control_end"), false);
			} else if (player.squaredDistanceTo(craft) > craft.getMaxControlRange() * craft.getMaxControlRange()) {
				stopControl(player, Text.translatable("message.dronesinminecraft.signal_lost"), false);
			} else {
				refreshTickets(player, craft);
				pinBody(player, link.anchor);
				// The body does not move, so the server never sends it movement packets that would reset this.
				player.networkHandler.resetFloatingTicks();
				long section = ChunkSectionPos.from(craft).asLong();
				if (section != link.lastSection || craft.age % 20 == 0) {
					link.lastSection = section;
					refreshPlayerTracking(player);
				}
			}
		}
	}

	/** Control ended: restore normal chunk watching and protect the body while its chunks reload. */
	private static void endFlight(ServerPlayerEntity player, Vec3d anchor) {
		refreshPlayerTracking(player);
		pinBody(player, anchor);
		if (player.isAlive() && !player.isSpectator()) {
			SETTLING.put(player.getUuid(), new Settle(anchor));
		}
	}

	private static void tickSettling(MinecraftServer server) {
		if (SETTLING.isEmpty()) {
			return;
		}
		SETTLING.entrySet().removeIf(entry -> {
			ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
			Settle settle = entry.getValue();
			if (player == null || !player.isAlive() || player.isSpectator() || CONTROLLED.containsKey(entry.getKey())) {
				return true;
			}
			// The client may still fall for a moment while its body chunk is missing: put it back.
			if (player.getY() < settle.anchor.y - 1.0 || player.getEntityPos().squaredDistanceTo(settle.anchor) > 4.0 * 4.0) {
				pinBody(player, settle.anchor);
			}
			player.fallDistance = 0.0;
			player.networkHandler.resetFloatingTicks();
			return --settle.ticksLeft <= 0;
		});
	}

	/** Keeps the pilot's body where it stood: zero velocity, no fall damage, teleported back if it drifted. */
	private static void pinBody(ServerPlayerEntity player, Vec3d anchor) {
		if (!player.isAlive() || player.hasVehicle()) {
			return;
		}
		player.fallDistance = 0.0;
		if (player.getEntityPos().squaredDistanceTo(anchor) > 0.25 * 0.25) {
			player.setVelocity(Vec3d.ZERO);
			player.requestTeleport(anchor.x, anchor.y, anchor.z);
		}
	}

	private static void refreshTickets(ServerPlayerEntity player, RemoteControlledEntity craft) {
		if (!(craft.getEntityWorld() instanceof ServerWorld world)) {
			return;
		}
		int viewDistance = MathHelper.clamp(player.getViewDistance(), 2, world.getServer().getPlayerManager().getViewDistance());
		var chunkManager = world.getChunkManager();
		chunkManager.addTicket(ModChunkTickets.REMOTE_CRAFT, craft.getChunkPos(), ModChunkTickets.CRAFT_TICKET_RADIUS);
		chunkManager.addTicket(ModChunkTickets.REMOTE_VIEW, craft.getChunkPos(), Math.min(viewDistance + 2, 32));
	}

	/** Re-runs the entity tracking checks of every entity for this player (uses the watch target). */
	private static void refreshPlayerTracking(ServerPlayerEntity player) {
		player.getEntityWorld().getChunkManager().updatePosition(player);
	}

	/**
	 * Called after {@code PlayerManager.sendToAround}: pilots whose <em>craft</em> is within range of the sound /
	 * effect, but whose body is not, receive the packet too.
	 */
	public static void forwardToPilots(MinecraftServer server, @Nullable PlayerEntity except, double x, double y, double z,
									   double distance, RegistryKey<World> worldKey, Packet<?> packet) {
		if (CONTROLLED.isEmpty()) {
			return;
		}
		double distanceSq = distance * distance;
		for (Map.Entry<UUID, Link> entry : CONTROLLED.entrySet()) {
			RemoteControlledEntity craft = entry.getValue().craft;
			if (craft.isRemoved() || craft.getEntityWorld().getRegistryKey() != worldKey) {
				continue;
			}
			ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
			if (player == null || player == except || player.getEntityWorld().getRegistryKey() != worldKey) {
				continue;
			}
			if (player.squaredDistanceTo(x, y, z) < distanceSq) {
				continue; // already sent by vanilla
			}
			if (craft.squaredDistanceTo(x, y, z) < distanceSq) {
				player.networkHandler.sendPacket(packet);
			}
		}
	}
}
