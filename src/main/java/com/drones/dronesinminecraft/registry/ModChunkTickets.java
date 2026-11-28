package com.drones.dronesinminecraft.registry;

import com.drones.dronesinminecraft.DronesInMinecraft;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.util.Identifier;

/**
 * Chunk ticket types used to keep the area around a remote-controlled craft loaded.
 *
 * <p>Both expire on their own (like the vanilla ender pearl ticket) and are refreshed every tick while
 * they are needed, so nothing has to be cleaned up explicitly when control ends or the craft dies.
 */
public final class ModChunkTickets {
	/** Ticks a ticket survives without being refreshed. */
	public static final long EXPIRY_TICKS = 40L;

	/**
	 * Loads (but does not tick) the terrain the pilot's client needs around the craft:
	 * the player's view distance + 2 chunks, so every chunk inside the pilot's chunk filter is
	 * post-processed and can be sent.
	 */
	public static final ChunkTicketType REMOTE_VIEW = register("remote_view",
		new ChunkTicketType(EXPIRY_TICKS, ChunkTicketType.FOR_LOADING));

	/** Loads and simulates (entity + block ticking) the few chunks right around the craft itself. */
	public static final ChunkTicketType REMOTE_CRAFT = register("remote_craft",
		new ChunkTicketType(EXPIRY_TICKS, ChunkTicketType.FOR_LOADING | ChunkTicketType.FOR_SIMULATION | ChunkTicketType.RESETS_IDLE_TIMEOUT));

	/** Ticket "radius" of {@link #REMOTE_CRAFT}: level 33 - 4 = 29, entity ticking within 2 chunks. */
	public static final int CRAFT_TICKET_RADIUS = 4;

	private ModChunkTickets() {
	}

	private static ChunkTicketType register(String name, ChunkTicketType type) {
		return Registry.register(Registries.TICKET_TYPE, Identifier.of(DronesInMinecraft.MOD_ID, name), type);
	}

	public static void init() {
	}
}
